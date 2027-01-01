package com.manemade.service;

import com.manemade.model.SellerApplication;
import com.manemade.model.SellerApplicationStatus;
import com.manemade.repository.ProductRepository;
import com.manemade.repository.SellerApplicationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerApplicationServiceTest {

    @Mock
    private SellerApplicationRepository applicationRepository;

    @Mock
    private ProductRepository productRepository;

    private SellerApplicationService applicationService;

    @BeforeEach
    void setUp() {
        applicationService = new SellerApplicationService(applicationRepository, productRepository);
    }

    @Test
    void submitsPendingApplicationAndStoresOnlyBcryptPasswordHash() {
        when(applicationRepository.findByEmailIgnoreCase("seller@example.com")).thenReturn(Optional.empty());
        when(applicationRepository.save(any(SellerApplication.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SellerApplication application = applicationService.submitApplication(validRequest());

        assertEquals(SellerApplicationStatus.PENDING, application.getStatus());
        assertFalse(application.isActive());
        assertEquals("seller@example.com", application.getEmail());
        assertNotNull(application.getSubmittedAt());
        assertNotEquals("correct horse battery staple", application.getPasswordHash());
        assertTrue(new BCryptPasswordEncoder().matches(
                "correct horse battery staple", application.getPasswordHash()
        ));
        verify(applicationRepository).save(application);
    }

    @Test
    void authenticatesOnlyCorrectPasswordForApprovedActiveSeller() {
        SellerApplication seller = approvedApplication();
        seller.setPasswordHash(new BCryptPasswordEncoder().encode("correct horse battery staple"));
        when(applicationRepository.findByEmailIgnoreCase("seller@example.com")).thenReturn(Optional.of(seller));

        SellerApplicationService.SellerLoginResult validLogin =
                applicationService.authenticateSeller("seller@example.com", "correct horse battery staple");
        SellerApplicationService.SellerLoginResult invalidLogin =
                applicationService.authenticateSeller("seller@example.com", "wrong password");

        assertEquals(SellerApplicationService.SellerLoginStatus.SUCCESS, validLogin.status());
        assertEquals(8L, validLogin.sellerId());
        assertEquals(SellerApplicationService.SellerLoginStatus.INVALID_CREDENTIALS, invalidLogin.status());
    }

    @Test
    void blocksPendingRejectedAndInactiveSellerAccounts() {
        SellerApplication seller = pendingApplication();
        when(applicationRepository.findByEmailIgnoreCase("seller@example.com")).thenReturn(Optional.of(seller));
        assertEquals(
                SellerApplicationService.SellerLoginStatus.PENDING_APPROVAL,
                applicationService.authenticateSeller("seller@example.com", "correct horse battery staple").status()
        );

        seller.setStatus(SellerApplicationStatus.REJECTED);
        assertEquals(
                SellerApplicationService.SellerLoginStatus.REJECTED,
                applicationService.authenticateSeller("seller@example.com", "correct horse battery staple").status()
        );

        seller.setStatus(SellerApplicationStatus.APPROVED);
        seller.setActive(false);
        assertEquals(
                SellerApplicationService.SellerLoginStatus.INACTIVE,
                applicationService.authenticateSeller("seller@example.com", "correct horse battery staple").status()
        );
    }

    @Test
    void onlyAdminApprovalActivatesApplication() {
        SellerApplication application = pendingApplication();
        when(applicationRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(application));
        when(applicationRepository.save(any(SellerApplication.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SellerApplication reviewed = applicationService.approveApplication(8L);

        assertEquals(SellerApplicationStatus.APPROVED, reviewed.getStatus());
        assertTrue(reviewed.isActive());
        assertNotNull(reviewed.getReviewedAt());
    }

    @Test
    void listsOnlyApplicationsInApprovedActiveSellerStatus() {
        List<SellerApplication> sellers = List.of(approvedApplication());
        when(applicationRepository.findByStatusAndActiveTrueOrderBySubmittedAtAsc(SellerApplicationStatus.APPROVED))
                .thenReturn(sellers);

        assertEquals(sellers, applicationService.getApprovedActiveSellers());
        verify(applicationRepository)
                .findByStatusAndActiveTrueOrderBySubmittedAtAsc(SellerApplicationStatus.APPROVED);
    }

    @Test
    void removesApprovedSellerAndDeactivatesTheirProducts() {
        SellerApplication seller = approvedApplication();
        when(applicationRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(seller));
        when(applicationRepository.save(any(SellerApplication.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        applicationService.removeApprovedSeller(8L);

        assertFalse(seller.isActive());
        verify(applicationRepository).save(seller);
        verify(productRepository).deactivateBySellerId(8L);
    }

    @Test
    void refusesToRemoveNonApprovedSeller() {
        when(applicationRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(pendingApplication()));

        assertThrows(
                SellerApplicationService.ApplicationConflictException.class,
                () -> applicationService.removeApprovedSeller(8L)
        );
        verify(applicationRepository, never()).save(any(SellerApplication.class));
        verifyNoInteractions(productRepository);
    }

    @Test
    void rejectsApprovalForLegacyApplicationWithoutPassword() {
        SellerApplication application = pendingApplication();
        application.setPasswordHash(null);
        when(applicationRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(application));

        assertThrows(
                SellerApplicationService.ApplicationConflictException.class,
                () -> applicationService.approveApplication(8L)
        );
        verify(applicationRepository, never()).save(any(SellerApplication.class));
    }

    @Test
    void adminCanInitializePasswordForApprovedLegacySeller() {
        SellerApplication application = approvedApplication();
        application.setPasswordHash(null);
        application.setActive(false);
        when(applicationRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(application));
        when(applicationRepository.save(any(SellerApplication.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SellerApplication updated = applicationService.initializeApprovedSellerPassword(
                8L, "new secure password", "new secure password"
        );

        assertTrue(updated.isActive());
        assertTrue(new BCryptPasswordEncoder().matches("new secure password", updated.getPasswordHash()));
        assertNotEquals("new secure password", updated.getPasswordHash());
        verify(applicationRepository).save(application);
    }

    @Test
    void refusesPasswordInitializationForPendingOrAlreadyConfiguredSeller() {
        SellerApplication pending = pendingApplication();
        when(applicationRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(pending));
        assertThrows(
                SellerApplicationService.ApplicationConflictException.class,
                () -> applicationService.initializeApprovedSellerPassword(
                        8L, "new secure password", "new secure password"
                )
        );

        SellerApplication approved = approvedApplication();
        when(applicationRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(approved));
        assertThrows(
                SellerApplicationService.ApplicationConflictException.class,
                () -> applicationService.initializeApprovedSellerPassword(
                        9L, "new secure password", "new secure password"
                )
        );
        verify(applicationRepository, never()).save(any(SellerApplication.class));
    }

    @Test
    void validatesEmailAndMatchingPasswordsBeforeSaving() {
        SellerApplicationService.SellerApplicationRequest invalidRequest =
                new SellerApplicationService.SellerApplicationRequest(
                        "Seller", "Shop", "invalid-email", "1234567890", "Address", "Produce",
                        "correct horse battery staple", "correct horse battery staple"
                );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> applicationService.submitApplication(invalidRequest)
        );

        assertEquals("Enter a valid email address.", exception.getMessage());
        verifyNoInteractions(applicationRepository);
    }

    @Test
    void rejectsPasswordConfirmationMismatchBeforeSaving() {
        SellerApplicationService.SellerApplicationRequest invalidRequest =
                new SellerApplicationService.SellerApplicationRequest(
                        "Seller", "Shop", "seller@example.com", "1234567890", "Address", "Produce",
                        "correct horse battery staple", "mismatched password"
                );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> applicationService.submitApplication(invalidRequest)
        );

        assertEquals("Password and confirmation do not match.", exception.getMessage());
        verifyNoInteractions(applicationRepository);
    }

    private SellerApplicationService.SellerApplicationRequest validRequest() {
        return new SellerApplicationService.SellerApplicationRequest(
                " Seller ", " Shop ", " SELLER@example.com ", "+1 555 123 4567", " Shop address ", "Produce",
                "correct horse battery staple", "correct horse battery staple"
        );
    }

    private SellerApplication pendingApplication() {
        SellerApplication application = new SellerApplication();
        application.setId(8L);
        application.setSellerName("Seller");
        application.setShopName("Shop");
        application.setEmail("seller@example.com");
        application.setMobileNumber("1234567890");
        application.setShopAddress("Address");
        application.setShopCategory("Produce");
        application.setPasswordHash(new BCryptPasswordEncoder().encode("correct horse battery staple"));
        application.setStatus(SellerApplicationStatus.PENDING);
        application.setActive(false);
        return application;
    }

    private SellerApplication approvedApplication() {
        SellerApplication application = pendingApplication();
        application.setStatus(SellerApplicationStatus.APPROVED);
        application.setActive(true);
        return application;
    }
}
