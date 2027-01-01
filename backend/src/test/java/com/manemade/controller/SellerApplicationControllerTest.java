package com.manemade.controller;

import com.manemade.service.AdminSessionService;
import com.manemade.service.SellerApplicationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SellerApplicationController.class)
class SellerApplicationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SellerApplicationService sellerApplicationService;

    @MockBean
    private AdminSessionService adminSessionService;

    @Test
    void rejectsSellerApplicationListRequestsWithoutAdminSession() throws Exception {
        when(adminSessionService.isAuthenticated(any())).thenReturn(false);

        mockMvc.perform(get("/api/admin/seller-applications"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Admin authentication is required."));

        verifyNoInteractions(sellerApplicationService);
    }

    @Test
    void acceptsPublicSellerRegistrationAndReturnsPendingStatus() throws Exception {
        when(sellerApplicationService.submitApplication(any())).thenAnswer(invocation -> {
            com.manemade.model.SellerApplication application = new com.manemade.model.SellerApplication();
            application.setId(12L);
            application.setStatus(com.manemade.model.SellerApplicationStatus.PENDING);
            application.setPasswordHash("$2a$10$fakePasswordHashNotReturned");
            return application;
        });

        mockMvc.perform(post("/api/seller-applications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sellerName": "Seller",
                                  "shopName": "Shop",
                                  "email": "seller@example.com",
                                  "mobileNumber": "1234567890",
                                  "shopAddress": "Shop address",
                                  "shopCategory": "Produce",
                                  "password": "secure-password",
                                  "confirmPassword": "secure-password"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(12))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void adminApplicationResponseNeverExposesSellerPasswordHash() throws Exception {
        when(adminSessionService.isAuthenticated(any())).thenReturn(true);
        com.manemade.model.SellerApplication application = new com.manemade.model.SellerApplication();
        application.setId(12L);
        application.setEmail("seller@example.com");
        application.setPasswordHash("$2a$10$fakePasswordHashNotReturned");
        when(sellerApplicationService.getPendingApplications()).thenReturn(java.util.List.of(application));

        mockMvc.perform(get("/api/admin/seller-applications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("seller@example.com"))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
    }

    @Test
    void refusesLegacyPasswordSetupWithoutAdminSession() throws Exception {
        when(adminSessionService.isAuthenticated(any())).thenReturn(false);

        mockMvc.perform(get("/api/admin/sellers"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Admin authentication is required."));
        mockMvc.perform(get("/api/admin/seller-applications/password-setup"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Admin authentication is required."));
        mockMvc.perform(post("/api/admin/seller-applications/12/initialize-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"secure-password\",\"confirmPassword\":\"secure-password\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Admin authentication is required."));

        verifyNoInteractions(sellerApplicationService);
    }

    @Test
    void returnsApprovedSellerDetailsOnlyToAdmin() throws Exception {
        when(adminSessionService.isAuthenticated(any())).thenReturn(true);
        com.manemade.model.SellerApplication seller = new com.manemade.model.SellerApplication();
        seller.setId(18L);
        seller.setSellerName("Seller");
        seller.setShopName("Shop");
        seller.setEmail("seller@example.com");
        seller.setMobileNumber("1234567890");
        seller.setShopAddress("Shop address");
        seller.setShopCategory("Produce");
        seller.setStatus(com.manemade.model.SellerApplicationStatus.APPROVED);
        seller.setActive(true);
        seller.setPasswordHash("$2a$10$hiddenHash");
        when(sellerApplicationService.getApprovedActiveSellers()).thenReturn(java.util.List.of(seller));

        mockMvc.perform(get("/api/admin/sellers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sellerName").value("Seller"))
                .andExpect(jsonPath("$[0].shopName").value("Shop"))
                .andExpect(jsonPath("$[0].email").value("seller@example.com"))
                .andExpect(jsonPath("$[0].mobileNumber").value("1234567890"))
                .andExpect(jsonPath("$[0].shopAddress").value("Shop address"))
                .andExpect(jsonPath("$[0].shopCategory").value("Produce"))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
    }

    @Test
    void requiresAdminSessionToRemoveSeller() throws Exception {
        when(adminSessionService.isAuthenticated(any())).thenReturn(false);

        mockMvc.perform(delete("/api/admin/sellers/18"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Admin authentication is required."));

        verifyNoInteractions(sellerApplicationService);
    }

    @Test
    void allowsAdminToRemoveSeller() throws Exception {
        when(adminSessionService.isAuthenticated(any())).thenReturn(true);

        mockMvc.perform(delete("/api/admin/sellers/18"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Seller account removed."));

        verify(sellerApplicationService).removeApprovedSeller(18L);
    }

    @Test
    void allowsAdminToInitializePasswordForApprovedLegacySeller() throws Exception {
        when(adminSessionService.isAuthenticated(any())).thenReturn(true);
        com.manemade.model.SellerApplication application = new com.manemade.model.SellerApplication();
        application.setId(12L);
        application.setStatus(com.manemade.model.SellerApplicationStatus.APPROVED);
        application.setActive(true);
        when(sellerApplicationService.initializeApprovedSellerPassword(
                12L, "secure-password", "secure-password"
        )).thenReturn(application);

        mockMvc.perform(post("/api/admin/seller-applications/12/initialize-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"secure-password\",\"confirmPassword\":\"secure-password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }
}
