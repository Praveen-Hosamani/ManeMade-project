package com.manemade.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Service
public class AdminSessionService {

    private static final String ADMIN_SESSION_AUTHENTICATED = "adminAuthenticated";
    private final String approvalPassword;

    public AdminSessionService(@Value("${admin.approval-password:}") String approvalPassword) {
        this.approvalPassword = approvalPassword == null ? "" : approvalPassword;
    }

    public boolean isConfigured() {
        return !approvalPassword.isBlank();
    }

    public boolean passwordMatches(String submittedPassword) {
        if (!isConfigured() || submittedPassword == null) {
            return false;
        }
        return MessageDigest.isEqual(
                approvalPassword.getBytes(StandardCharsets.UTF_8),
                submittedPassword.getBytes(StandardCharsets.UTF_8)
        );
    }

    public boolean isAuthenticated(HttpServletRequest request) {
        var session = request.getSession(false);
        return session != null && Boolean.TRUE.equals(session.getAttribute(ADMIN_SESSION_AUTHENTICATED));
    }

    public void authenticate(HttpServletRequest request) {
        request.getSession(true).setAttribute(ADMIN_SESSION_AUTHENTICATED, true);
    }
}
