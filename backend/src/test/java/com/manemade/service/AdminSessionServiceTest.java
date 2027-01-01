package com.manemade.service;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.*;

class AdminSessionServiceTest {

    @Test
    void failsClosedWhenApprovalPasswordIsNotConfigured() {
        AdminSessionService service = new AdminSessionService("");

        assertFalse(service.isConfigured());
        assertFalse(service.passwordMatches("any-password"));
    }

    @Test
    void authenticatesRequestsOnlyAfterServerSideSessionAuthentication() {
        AdminSessionService service = new AdminSessionService("secret");
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertTrue(service.passwordMatches("secret"));
        assertFalse(service.passwordMatches("incorrect"));
        assertFalse(service.isAuthenticated(request));

        service.authenticate(request);

        assertTrue(service.isAuthenticated(request));
    }
}
