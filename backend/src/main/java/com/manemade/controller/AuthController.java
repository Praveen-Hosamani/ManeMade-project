package com.manemade.controller;

import com.manemade.model.SellerApplication;
import com.manemade.model.User;
import com.manemade.service.AuthService;
import com.manemade.service.SellerApplicationService;
import com.manemade.service.SellerSessionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private AuthService authService;

    @Autowired
    private SellerApplicationService sellerApplicationService;

    @PostMapping("/generate-otp")
    public ResponseEntity<?> generateOtp(@RequestBody Map<String, String> request) {
        String email = request.get("email");
        if (email == null || email.isEmpty()) {
            return ResponseEntity.badRequest().body("Email is required");
        }
        Optional<String> otp = authService.generateCustomerOtp(email);
        if (otp.isEmpty()) {
            return ResponseEntity.status(403).body(Map.of(
                    "success", false,
                    "message", "Seller accounts must use Seller Login."
            ));
        }
        return ResponseEntity.ok(Map.of(
            "success", true, 
            "message", "OTP generated successfully",
            "otp", otp.get()
        ));
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<?> verifyOtp(@RequestBody Map<String, String> request) {
        String email = request.get("email");
        String otp = request.get("otp");
        if (email == null || otp == null) {
            return ResponseEntity.badRequest().body("Email and OTP are required");
        }

        if (authService.verifyOtp(email, otp)) {
            User user = authService.getUserByEmail(email);
            boolean isNewUser = authService.isNewUser(email);
            return ResponseEntity.ok(Map.of(
                "success", true,
                "isNewUser", isNewUser,
                "user", user,
                "message", "Login successful"
            ));
        } else {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Invalid or expired OTP"));
        }
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Map<String, String> request) {
        String email = request.get("email");
        String firstName = request.get("firstName");
        String lastName = request.get("lastName");

        if (email == null || firstName == null || lastName == null) {
            return ResponseEntity.badRequest().body("Email, First Name, and Last Name are required");
        }

        User user = authService.completeProfile(email, firstName, lastName);
        if (user != null) {
            return ResponseEntity.ok(Map.of("success", true, "user", user));
        } else {
            return ResponseEntity.status(404).body("User not found");
        }
    }

    @PostMapping("/seller/login")
    public ResponseEntity<Map<String, Object>> loginSeller(
            @RequestBody Map<String, String> request,
            HttpServletRequest httpRequest) {
        String email = request.get("email");
        String password = request.get("password");
        if (email == null || email.isBlank() || password == null || password.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Email and password are required."
            ));
        }

        SellerApplicationService.SellerLoginResult loginResult =
                sellerApplicationService.authenticateSeller(email, password);
        if (loginResult.status() != SellerApplicationService.SellerLoginStatus.SUCCESS) {
            int status = switch (loginResult.status()) {
                case PENDING_APPROVAL, REJECTED, INACTIVE, PASSWORD_NOT_SET -> 403;
                default -> 401;
            };
            String message = switch (loginResult.status()) {
                case PENDING_APPROVAL -> "Your seller application is pending Admin approval.";
                case REJECTED -> "Your seller application was rejected. Please contact ManeMade support.";
                case INACTIVE -> "Your seller account is inactive. Please contact ManeMade support.";
                case PASSWORD_NOT_SET -> "Seller password login is not set up for this account. Please contact ManeMade support.";
                default -> "Invalid email or password.";
            };
            return ResponseEntity.status(status).body(Map.of(
                    "success", false,
                    "message", message
            ));
        }

        HttpSession session = httpRequest.getSession(true);
        httpRequest.changeSessionId();
        session.setAttribute(SellerSessionService.SESSION_ATTRIBUTE, loginResult.sellerId());

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Seller login successful."
        ));
    }

    @GetMapping("/seller/session")
    public ResponseEntity<?> getSellerSession(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null
                || !(session.getAttribute(SellerSessionService.SESSION_ATTRIBUTE) instanceof Long sellerId)) {
            return ResponseEntity.status(401).body(Map.of(
                    "success", false,
                    "message", "Seller authentication is required."
            ));
        }

        Optional<SellerApplication> seller = sellerApplicationService.getAuthorizedSellerById(sellerId);
        if (seller.isEmpty()) {
            session.removeAttribute(SellerSessionService.SESSION_ATTRIBUTE);
            return ResponseEntity.status(401).body(Map.of(
                    "success", false,
                    "message", "Seller authentication is no longer valid."
            ));
        }

        return ResponseEntity.ok(new SellerSessionResponse(
                seller.get().getId(),
                seller.get().getEmail(),
                seller.get().getSellerName(),
                seller.get().getShopName(),
                seller.get().getMobileNumber(),
                seller.get().getShopAddress(),
                seller.get().getShopCategory()
        ));
    }

    @PostMapping("/seller/logout")
    public ResponseEntity<Void> logoutSeller(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.removeAttribute(SellerSessionService.SESSION_ATTRIBUTE);
        }
        return ResponseEntity.noContent().build();
    }

    public record SellerSessionResponse(
            Long id,
            String email,
            String sellerName,
            String shopName,
            String mobileNumber,
            String shopAddress,
            String shopCategory
    ) {}
}
