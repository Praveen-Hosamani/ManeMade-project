package com.manemade.controller;

import com.manemade.service.AdminSessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminAuthController {

    private final AdminSessionService adminSessionService;

    public AdminAuthController(AdminSessionService adminSessionService) {
        this.adminSessionService = adminSessionService;
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(
            @RequestBody Map<String, String> request,
            HttpServletRequest httpRequest) {
        if (!adminSessionService.isConfigured()) {
            return ResponseEntity.status(503).body(Map.of(
                    "success", false,
                    "message", "Admin login is not configured on the backend."
            ));
        }

        String password = request == null ? null : request.get("password");
        if (!adminSessionService.passwordMatches(password)) {
            return ResponseEntity.status(401).body(Map.of(
                    "success", false,
                    "message", "Invalid admin password. Access denied."
            ));
        }

        httpRequest.getSession(true);
        httpRequest.changeSessionId();
        adminSessionService.authenticate(httpRequest);
        return ResponseEntity.ok(Map.of("success", true));
    }

    @GetMapping("/session")
    public ResponseEntity<Map<String, Object>> getSession(HttpServletRequest request) {
        if (!adminSessionService.isAuthenticated(request)) {
            return ResponseEntity.status(401).body(Map.of("authenticated", false));
        }
        return ResponseEntity.ok(Map.of("authenticated", true));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ResponseEntity.noContent().build();
    }
}
