package com.manemade.controller;

import com.manemade.model.SellerApplication;
import com.manemade.service.AdminSessionService;
import com.manemade.service.SellerApplicationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class SellerApplicationController {

    private final SellerApplicationService sellerApplicationService;
    private final AdminSessionService adminSessionService;

    public SellerApplicationController(
            SellerApplicationService sellerApplicationService,
            AdminSessionService adminSessionService) {
        this.sellerApplicationService = sellerApplicationService;
        this.adminSessionService = adminSessionService;
    }

    @PostMapping("/api/seller-applications")
    public ResponseEntity<?> submitApplication(
            @RequestBody SellerApplicationService.SellerApplicationRequest applicationRequest) {
        try {
            SellerApplication application = sellerApplicationService.submitApplication(applicationRequest);
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "success", true,
                    "id", application.getId(),
                    "status", application.getStatus(),
                    "message", "Your seller application was submitted and is pending approval."
            ));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", exception.getMessage()
            ));
        } catch (SellerApplicationService.ApplicationConflictException exception) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "success", false,
                    "message", exception.getMessage()
            ));
        }
    }

    @GetMapping("/api/admin/seller-applications")
    public ResponseEntity<?> getPendingApplications(HttpServletRequest request) {
        if (!adminSessionService.isAuthenticated(request)) {
            return unauthorizedAdmin();
        }
        List<SellerApplication> applications = sellerApplicationService.getPendingApplications();
        return ResponseEntity.ok(applications);
    }

    @GetMapping("/api/admin/sellers")
    public ResponseEntity<?> getApprovedSellers(HttpServletRequest request) {
        if (!adminSessionService.isAuthenticated(request)) {
            return unauthorizedAdmin();
        }
        return ResponseEntity.ok(sellerApplicationService.getApprovedActiveSellers());
    }

    @DeleteMapping("/api/admin/sellers/{id}")
    public ResponseEntity<?> removeApprovedSeller(@PathVariable Long id, HttpServletRequest request) {
        if (!adminSessionService.isAuthenticated(request)) {
            return unauthorizedAdmin();
        }
        try {
            sellerApplicationService.removeApprovedSeller(id);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Seller account removed."
            ));
        } catch (SellerApplicationService.ApplicationNotFoundException exception) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                    "success", false,
                    "message", exception.getMessage()
            ));
        } catch (SellerApplicationService.ApplicationConflictException exception) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "success", false,
                    "message", exception.getMessage()
            ));
        }
    }

    @GetMapping("/api/admin/seller-applications/password-setup")
    public ResponseEntity<?> getApprovedSellersNeedingPasswordSetup(HttpServletRequest request) {
        if (!adminSessionService.isAuthenticated(request)) {
            return unauthorizedAdmin();
        }
        return ResponseEntity.ok(sellerApplicationService.getApprovedSellersNeedingPasswordSetup());
    }

    @PostMapping("/api/admin/seller-applications/{id}/initialize-password")
    public ResponseEntity<?> initializeApprovedSellerPassword(
            @PathVariable Long id,
            @RequestBody SellerPasswordSetupRequest passwordSetupRequest,
            HttpServletRequest request) {
        if (!adminSessionService.isAuthenticated(request)) {
            return unauthorizedAdmin();
        }
        if (passwordSetupRequest == null) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Password and confirmation are required."
            ));
        }
        try {
            sellerApplicationService.initializeApprovedSellerPassword(
                    id,
                    passwordSetupRequest.password(),
                    passwordSetupRequest.confirmPassword()
            );
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Seller password login is ready."
            ));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", exception.getMessage()
            ));
        } catch (SellerApplicationService.ApplicationNotFoundException exception) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                    "success", false,
                    "message", exception.getMessage()
            ));
        } catch (SellerApplicationService.ApplicationConflictException exception) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "success", false,
                    "message", exception.getMessage()
            ));
        }
    }

    @PostMapping("/api/admin/seller-applications/{id}/approve")
    public ResponseEntity<?> approveApplication(@PathVariable Long id, HttpServletRequest request) {
        if (!adminSessionService.isAuthenticated(request)) {
            return unauthorizedAdmin();
        }
        try {
            SellerApplication application = sellerApplicationService.approveApplication(id);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "status", application.getStatus(),
                    "message", "Seller application approved."
            ));
        } catch (SellerApplicationService.ApplicationNotFoundException exception) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                    "success", false,
                    "message", exception.getMessage()
            ));
        } catch (SellerApplicationService.ApplicationConflictException exception) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "success", false,
                    "message", exception.getMessage()
            ));
        }
    }

    @PostMapping("/api/admin/seller-applications/{id}/reject")
    public ResponseEntity<?> rejectApplication(@PathVariable Long id, HttpServletRequest request) {
        if (!adminSessionService.isAuthenticated(request)) {
            return unauthorizedAdmin();
        }
        try {
            SellerApplication application = sellerApplicationService.rejectApplication(id);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "status", application.getStatus(),
                    "message", "Seller application rejected."
            ));
        } catch (SellerApplicationService.ApplicationNotFoundException exception) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                    "success", false,
                    "message", exception.getMessage()
            ));
        } catch (SellerApplicationService.ApplicationConflictException exception) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "success", false,
                    "message", exception.getMessage()
            ));
        }
    }

    private ResponseEntity<Map<String, Object>> unauthorizedAdmin() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                "success", false,
                "message", "Admin authentication is required."
        ));
    }

    public record SellerPasswordSetupRequest(String password, String confirmPassword) {}
}
