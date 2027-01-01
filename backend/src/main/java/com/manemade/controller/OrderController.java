package com.manemade.controller;

import com.manemade.model.Order;
import com.manemade.model.OrderItem;
import com.manemade.model.Product;
import com.manemade.model.ProductApprovalStatus;
import com.manemade.repository.OrderRepository;
import com.manemade.repository.ProductRepository;
import com.manemade.service.AdminSessionService;
import com.manemade.service.SellerSessionService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/orders")
@CrossOrigin(origins = "http://localhost:5173", allowCredentials = "true")
public class OrderController {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final AdminSessionService adminSessionService;
    private final SellerSessionService sellerSessionService;

    public OrderController(
            OrderRepository orderRepository,
            ProductRepository productRepository,
            AdminSessionService adminSessionService,
            SellerSessionService sellerSessionService) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.adminSessionService = adminSessionService;
        this.sellerSessionService = sellerSessionService;
    }

    @GetMapping
    public ResponseEntity<?> getAllOrders(HttpServletRequest request) {
        if (!adminSessionService.isAuthenticated(request)) {
            return adminUnauthorized();
        }
        return ResponseEntity.ok(orderRepository.findAll());
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> createOrder(@RequestBody Map<String, Object> request) {
        if (request == null
                || !hasText(request.get("fullName"))
                || !hasText(request.get("email"))
                || !hasText(request.get("phone"))
                || !hasText(request.get("address"))
                || !hasText(request.get("city"))
                || !hasText(request.get("pincode"))
                || !hasText(request.get("paymentMethod"))) {
            throw new IllegalArgumentException("Complete all required order fields.");
        }
        if (!(request.get("items") instanceof List<?> itemsData) || itemsData.isEmpty()) {
            throw new IllegalArgumentException("An order must contain at least one product.");
        }

        Order order = new Order();
        order.setFullName(String.valueOf(request.get("fullName")).trim());
        order.setEmail(String.valueOf(request.get("email")).trim());
        order.setPhone(String.valueOf(request.get("phone")).trim());
        order.setAddress(String.valueOf(request.get("address")).trim());
        order.setCity(String.valueOf(request.get("city")).trim());
        order.setPincode(String.valueOf(request.get("pincode")).trim());
        order.setPaymentMethod(String.valueOf(request.get("paymentMethod")).trim());
        order.setStatus("Processing");
        order.setCreatedAt(LocalDateTime.now());

        List<OrderItem> items = new ArrayList<>();
        double totalAmount = 0;
        for (Object itemValue : itemsData) {
            if (!(itemValue instanceof Map<?, ?> itemData)) {
                throw new IllegalArgumentException("Invalid order product details.");
            }
            long productId = parsePositiveLong(itemData.get("id"), "Product");
            int quantity = parsePositiveInt(itemData.get("quantity"));
            Product product = productRepository.findByIdForUpdate(productId)
                    .orElseThrow(() -> new IllegalArgumentException("Product not found."));
            if (product.isDeleted()
                    || !product.isActive()
                    || product.getApprovalStatus() != ProductApprovalStatus.APPROVED
                    || "Out of Stock".equalsIgnoreCase(product.getStockStatus())) {
                throw new IllegalArgumentException("This product is not currently available.");
            }
            if (product.getSeller() != null) {
                int availableQuantity = product.getStockQuantity() == null ? 0 : product.getStockQuantity();
                if (quantity > availableQuantity) {
                    throw new IllegalArgumentException("Requested quantity is not available in stock.");
                }
                int remaining = availableQuantity - quantity;
                product.setStockQuantity(remaining);
                product.setStockStatus(remaining == 0 ? "Out of Stock" : remaining <= 5 ? "Low Stock" : "In Stock");
            }

            OrderItem item = new OrderItem();
            item.setOrder(order);
            item.setProduct(product);
            item.setQuantity(quantity);
            item.setPrice(product.getPrice());
            item.setSellerStatus("Processing");
            items.add(item);
            totalAmount += product.getPrice() * quantity;
        }

        order.setTotalAmount(totalAmount);
        order.setItems(items);
        Order savedOrder = orderRepository.save(order);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "orderId", savedOrder.getId(),
                "message", "Order placed successfully"
        ));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleOrderValidation(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", exception.getMessage()
        ));
    }

    private boolean hasText(Object value) {
        return value instanceof String text && !text.isBlank();
    }

    private long parsePositiveLong(Object value, String label) {
        try {
            long parsed = Long.parseLong(String.valueOf(value));
            if (parsed <= 0) {
                throw new NumberFormatException();
            }
            return parsed;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(label + " identifier is invalid.");
        }
    }

    private int parsePositiveInt(Object value) {
        try {
            int parsed = Integer.parseInt(String.valueOf(value));
            if (parsed <= 0) {
                throw new NumberFormatException();
            }
            return parsed;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Product quantity must be a positive whole number.");
        }
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<?> updateStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> request,
            HttpServletRequest httpRequest) {
        if (!adminSessionService.isAuthenticated(httpRequest)) {
            return adminUnauthorized();
        }
        try {
            String newStatus = request.get("status");
            return orderRepository.findById(id).map(order -> {
                order.setStatus(newStatus);
                orderRepository.save(order);
                return ResponseEntity.ok(Map.of("success", true, "message", "Status updated"));
            }).orElse(ResponseEntity.notFound().build());
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteOrder(@PathVariable Long id, HttpServletRequest request) {
        if (!adminSessionService.isAuthenticated(request)
                && sellerSessionService.getAuthenticatedSeller(request).isPresent()) {
            return ResponseEntity.status(403).body(Map.of(
                    "success", false,
                    "message", "Seller accounts cannot delete customer orders."
            ));
        }
        try {
            if (orderRepository.existsById(id)) {
                orderRepository.deleteById(id);
                return ResponseEntity.ok(Map.of("success", true, "message", "Order deleted"));
            } else {
                return ResponseEntity.notFound().build();
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/user/{email}")
    public ResponseEntity<?> getOrdersByUserEmail(@PathVariable String email, HttpServletRequest request) {
        if (sellerSessionService.getAuthenticatedSeller(request).isPresent()) {
            return ResponseEntity.status(403).body(Map.of(
                    "success", false,
                    "message", "Seller accounts cannot access customer order history."
            ));
        }
        try {
            List<Order> orders = orderRepository.findByEmail(email);
            return ResponseEntity.ok(orders);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    private ResponseEntity<Map<String, Object>> adminUnauthorized() {
        return ResponseEntity.status(401).body(Map.of(
                "success", false,
                "message", "Admin authentication is required."
        ));
    }
}
