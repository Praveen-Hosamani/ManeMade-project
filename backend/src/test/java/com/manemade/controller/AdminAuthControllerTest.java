package com.manemade.controller;

import com.manemade.service.AdminSessionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AdminAuthController.class)
class AdminAuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AdminSessionService adminSessionService;

    @Test
    void refusesAdminLoginWhenBackendPasswordIsNotConfigured() throws Exception {
        when(adminSessionService.isConfigured()).thenReturn(false);

        mockMvc.perform(post("/api/admin/login")
                        .contentType("application/json")
                        .content("{\"password\":\"anything\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Admin login is not configured on the backend."));

        verify(adminSessionService, never()).passwordMatches(any());
    }

    @Test
    void startsServerAuthenticatedAdminSessionOnValidPassword() throws Exception {
        when(adminSessionService.isConfigured()).thenReturn(true);
        when(adminSessionService.passwordMatches("configured-password")).thenReturn(true);

        mockMvc.perform(post("/api/admin/login")
                        .contentType("application/json")
                        .content("{\"password\":\"configured-password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(adminSessionService).authenticate(any());
    }

    @Test
    void refusesAdminSessionWithoutServerAuthentication() throws Exception {
        when(adminSessionService.isAuthenticated(any())).thenReturn(false);

        mockMvc.perform(get("/api/admin/session"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.authenticated").value(false));
    }
}
