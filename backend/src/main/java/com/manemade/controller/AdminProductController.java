package com.manemade.controller;

import com.manemade.model.Product;
import com.manemade.model.ProductApprovalStatus;
import com.manemade.service.AdminSessionService;
import com.manemade.service.ProductService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/products")
public class AdminProductController {

    private final ProductService productService;
    private final AdminSessionService adminSessionService;

    public AdminProductController(ProductService productService, AdminSessionService adminSessionService) {
        this.productService = productService;
        this.adminSessionService = adminSessionService;
    }

    @GetMapping
    public ResponseEntity<?> getProducts(HttpServletRequest request) {
        if (!adminSessionService.isAuthenticated(request)) {
            return unauthorized();
        }
        return ResponseEntity.ok(productService.getAdminProducts());
    }

    @PostMapping
    public ResponseEntity<?> createProduct(
            @RequestBody ProductService.ProductFormRequest product,
            HttpServletRequest request) {
        if (!adminSessionService.isAuthenticated(request)) {
            return unauthorized();
        }
        try {
            return ResponseEntity.ok(productService.createAdminProduct(product));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateProduct(
            @PathVariable Long id,
            @RequestBody ProductService.ProductFormRequest product,
            HttpServletRequest request) {
        if (!adminSessionService.isAuthenticated(request)) {
            return unauthorized();
        }
        try {
            return ResponseEntity.ok(productService.updateAdminProduct(id, product));
        } catch (ProductService.ProductNotFoundException exception) {
            return ResponseEntity.notFound().build();
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteProduct(@PathVariable Long id, HttpServletRequest request) {
        if (!adminSessionService.isAuthenticated(request)) {
            return unauthorized();
        }
        try {
            productService.deleteProduct(id);
            return ResponseEntity.noContent().build();
        } catch (ProductService.ProductNotFoundException exception) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/{id}/review")
    public ResponseEntity<?> reviewSellerProduct(
            @PathVariable Long id,
            @RequestBody ProductReviewRequest review,
            HttpServletRequest request) {
        if (!adminSessionService.isAuthenticated(request)) {
            return unauthorized();
        }
        try {
            if (review == null || review.status() == null || review.status().isBlank()) {
                throw new IllegalArgumentException("Product review status is required.");
            }
            ProductApprovalStatus status = ProductApprovalStatus.valueOf(
                    review.status().trim().toUpperCase(Locale.ROOT)
            );
            return ResponseEntity.ok(productService.reviewSellerProduct(id, status, review.rejectionReason()));
        } catch (ProductService.ProductNotFoundException exception) {
            return ResponseEntity.notFound().build();
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
        }
    }

    @PutMapping("/{id}/availability")
    public ResponseEntity<?> updateAvailability(
            @PathVariable Long id,
            @RequestBody AvailabilityRequest availability,
            HttpServletRequest request) {
        if (!adminSessionService.isAuthenticated(request)) {
            return unauthorized();
        }
        try {
            return ResponseEntity.ok(productService.setProductAvailability(id, availability.active()));
        } catch (ProductService.ProductNotFoundException exception) {
            return ResponseEntity.notFound().build();
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
        }
    }

    private ResponseEntity<Map<String, Object>> unauthorized() {
        return ResponseEntity.status(401).body(Map.of(
                "success", false,
                "message", "Admin authentication is required."
        ));
    }

    public record ProductReviewRequest(String status, String rejectionReason) {}
    public record AvailabilityRequest(Boolean active) {
        public AvailabilityRequest {
            if (active == null) {
                throw new IllegalArgumentException("Active status is required.");
            }
        }
    }
}
