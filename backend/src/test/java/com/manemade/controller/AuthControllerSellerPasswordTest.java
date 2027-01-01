package com.manemade.controller;

import com.manemade.model.SellerApplication;
import com.manemade.model.SellerApplicationStatus;
import com.manemade.model.User;
import com.manemade.service.AuthService;
import com.manemade.service.SellerApplicationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
class AuthControllerSellerPasswordTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthService authService;

    @MockBean
    private SellerApplicationService sellerApplicationService;

    @Test
    void logsInApprovedSellerAndCreatesProtectedSellerSession() throws Exception {
        when(sellerApplicationService.authenticateSeller("seller@example.com", "secure-password"))
                .thenReturn(new SellerApplicationService.SellerLoginResult(
                        SellerApplicationService.SellerLoginStatus.SUCCESS, 42L
                ));
        when(sellerApplicationService.getAuthorizedSellerById(42L))
                .thenReturn(Optional.of(approvedSeller()));

        MvcResult login = mockMvc.perform(post("/api/auth/seller/login")
                        .contentType(APPLICATION_JSON)
                        .content("{\"email\":\"seller@example.com\",\"password\":\"secure-password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();

        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        mockMvc.perform(get("/api/auth/seller/session").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("seller@example.com"))
                .andExpect(jsonPath("$.sellerName").value("Seller"));
    }

    @Test
    void rejectsIncorrectSellerPassword() throws Exception {
        when(sellerApplicationService.authenticateSeller("seller@example.com", "wrong-password"))
                .thenReturn(new SellerApplicationService.SellerLoginResult(
                        SellerApplicationService.SellerLoginStatus.INVALID_CREDENTIALS, null
                ));

        mockMvc.perform(post("/api/auth/seller/login")
                        .contentType(APPLICATION_JSON)
                        .content("{\"email\":\"seller@example.com\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password."));
    }

    @Test
    void reportsPendingSellerApplicationsWithoutCreatingASession() throws Exception {
        when(sellerApplicationService.authenticateSeller("seller@example.com", "secure-password"))
                .thenReturn(new SellerApplicationService.SellerLoginResult(
                        SellerApplicationService.SellerLoginStatus.PENDING_APPROVAL, null
                ));

        mockMvc.perform(post("/api/auth/seller/login")
                        .contentType(APPLICATION_JSON)
                        .content("{\"email\":\"seller@example.com\",\"password\":\"secure-password\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(
                        "Your seller application is pending Admin approval."
                ));
    }

    @Test
    void reportsRejectedAndInactiveSellerAccounts() throws Exception {
        when(sellerApplicationService.authenticateSeller("seller@example.com", "secure-password"))
                .thenReturn(new SellerApplicationService.SellerLoginResult(
                        SellerApplicationService.SellerLoginStatus.REJECTED, null
                ))
                .thenReturn(new SellerApplicationService.SellerLoginResult(
                        SellerApplicationService.SellerLoginStatus.INACTIVE, null
                ));

        mockMvc.perform(post("/api/auth/seller/login")
                        .contentType(APPLICATION_JSON)
                        .content("{\"email\":\"seller@example.com\",\"password\":\"secure-password\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(
                        "Your seller application was rejected. Please contact ManeMade support."
                ));
        mockMvc.perform(post("/api/auth/seller/login")
                        .contentType(APPLICATION_JSON)
                        .content("{\"email\":\"seller@example.com\",\"password\":\"secure-password\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(
                        "Your seller account is inactive. Please contact ManeMade support."
                ));
    }

    @Test
    void sellerLogoutDoesNotInvalidateOtherSessionAuthentication() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("adminAuthenticated", true);
        session.setAttribute("sellerApplicationId", 42L);

        mockMvc.perform(post("/api/auth/seller/logout").session(session))
                .andExpect(status().isNoContent());

        org.junit.jupiter.api.Assertions.assertEquals(Boolean.TRUE, session.getAttribute("adminAuthenticated"));
        org.junit.jupiter.api.Assertions.assertNull(session.getAttribute("sellerApplicationId"));
    }

    @Test
    void customerOtpRoutesRemainAvailableAndUnchanged() throws Exception {
        when(authService.generateCustomerOtp("customer@example.com")).thenReturn(Optional.of("654321"));
        User customer = new User("customer@example.com");
        when(authService.verifyOtp("customer@example.com", "654321")).thenReturn(true);
        when(authService.getUserByEmail("customer@example.com")).thenReturn(customer);
        when(authService.isNewUser("customer@example.com")).thenReturn(false);

        mockMvc.perform(post("/api/auth/generate-otp")
                        .contentType(APPLICATION_JSON)
                        .content("{\"email\":\"customer@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.otp").value("654321"));

        mockMvc.perform(post("/api/auth/verify-otp")
                        .contentType(APPLICATION_JSON)
                        .content("{\"email\":\"customer@example.com\",\"otp\":\"654321\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(authService).generateCustomerOtp("customer@example.com");
        verify(authService).verifyOtp("customer@example.com", "654321");
    }

    @Test
    void sellerOtpEndpointsAreRemoved() throws Exception {
        mockMvc.perform(post("/api/auth/seller/generate-otp")
                        .contentType(APPLICATION_JSON)
                        .content("{\"email\":\"seller@example.com\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/auth/seller/verify-otp")
                        .contentType(APPLICATION_JSON)
                        .content("{\"email\":\"seller@example.com\",\"otp\":\"123456\"}"))
                .andExpect(status().isNotFound());
    }

    private SellerApplication approvedSeller() {
        SellerApplication seller = new SellerApplication();
        seller.setId(42L);
        seller.setSellerName("Seller");
        seller.setEmail("seller@example.com");
        seller.setStatus(SellerApplicationStatus.APPROVED);
        seller.setActive(true);
        return seller;
    }
}
