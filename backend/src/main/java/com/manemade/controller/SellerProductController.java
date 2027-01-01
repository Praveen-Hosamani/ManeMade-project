package com.manemade.controller;

import com.manemade.model.Product;
import com.manemade.model.SellerApplication;
import com.manemade.service.ProductService;
import com.manemade.service.SellerSessionService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/seller/products")
public class SellerProductController {

    private final ProductService productService;
    private final SellerSessionService sellerSessionService;

    public SellerProductController(ProductService productService, SellerSessionService sellerSessionService) {
        this.productService = productService;
        this.sellerSessionService = sellerSessionService;
    }

    @GetMapping
    public ResponseEntity<?> getProducts(HttpServletRequest request) {
        var seller = sellerSessionService.getAuthenticatedSeller(request);
        if (seller.isEmpty()) {
            return unauthorized();
        }
        return ResponseEntity.ok(productService.getSellerProducts(seller.get().getId()));
    }

    @PostMapping
    public ResponseEntity<?> createProduct(
            @RequestBody ProductService.ProductFormRequest product,
            HttpServletRequest request) {
        var seller = sellerSessionService.getAuthenticatedSeller(request);
        if (seller.isEmpty()) {
            return unauthorized();
        }
        try {
            return ResponseEntity.ok(productService.createSellerProduct(seller.get().getId(), product));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateProduct(
            @PathVariable Long id,
            @RequestBody ProductService.ProductFormRequest product,
            HttpServletRequest request) {
        var seller = sellerSessionService.getAuthenticatedSeller(request);
        if (seller.isEmpty()) {
            return unauthorized();
        }
        try {
            return ResponseEntity.ok(productService.updateSellerProduct(seller.get().getId(), id, product));
        } catch (ProductService.ProductNotFoundException exception) {
            return ResponseEntity.notFound().build();
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteProduct(@PathVariable Long id, HttpServletRequest request) {
        var seller = sellerSessionService.getAuthenticatedSeller(request);
        if (seller.isEmpty()) {
            return unauthorized();
        }
        try {
            productService.deleteSellerProduct(seller.get().getId(), id);
            return ResponseEntity.noContent().build();
        } catch (ProductService.ProductNotFoundException exception) {
            return ResponseEntity.notFound().build();
        }
    }

    private ResponseEntity<Map<String, Object>> unauthorized() {
        return ResponseEntity.status(401).body(Map.of(
                "success", false,
                "message", "Seller authentication is required."
        ));
    }
}
