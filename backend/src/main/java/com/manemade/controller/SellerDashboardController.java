package com.manemade.controller;

import com.manemade.model.OrderItem;
import com.manemade.model.SellerApplication;
import com.manemade.repository.OrderItemRepository;
import com.manemade.repository.ProductRepository;
import com.manemade.service.SellerApplicationService;
import com.manemade.service.SellerSessionService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/seller")
public class SellerDashboardController {

    private final SellerSessionService sellerSessionService;
    private final SellerApplicationService sellerApplicationService;
    private final ProductRepository productRepository;
    private final OrderItemRepository orderItemRepository;

    public SellerDashboardController(
            SellerSessionService sellerSessionService,
            SellerApplicationService sellerApplicationService,
            ProductRepository productRepository,
            OrderItemRepository orderItemRepository) {
        this.sellerSessionService = sellerSessionService;
        this.sellerApplicationService = sellerApplicationService;
        this.productRepository = productRepository;
        this.orderItemRepository = orderItemRepository;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<?> getDashboard(HttpServletRequest request) {
        var seller = sellerSessionService.getAuthenticatedSeller(request);
        if (seller.isEmpty()) {
            return unauthorized();
        }
        Long sellerId = seller.get().getId();
        return ResponseEntity.ok(new DashboardStats(
                productRepository.countBySeller_IdAndDeletedFalse(sellerId),
                orderItemRepository.countSellerOrders(sellerId),
                orderItemRepository.countPendingSellerOrders(sellerId),
                orderItemRepository.sumDeliveredSellerSales(sellerId)
        ));
    }

    @GetMapping("/profile")
    public ResponseEntity<?> getProfile(HttpServletRequest request) {
        var seller = sellerSessionService.getAuthenticatedSeller(request);
        return seller.<ResponseEntity<?>>map(value -> ResponseEntity.ok(SellerProfile.from(value)))
                .orElseGet(this::unauthorized);
    }

    @PutMapping("/profile")
    public ResponseEntity<?> updateProfile(
            @RequestBody SellerApplicationService.SellerProfileRequest profile,
            HttpServletRequest request) {
        var seller = sellerSessionService.getAuthenticatedSeller(request);
        if (seller.isEmpty()) {
            return unauthorized();
        }
        try {
            return ResponseEntity.ok(SellerProfile.from(
                    sellerApplicationService.updateSellerProfile(seller.get().getId(), profile)
            ));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
        } catch (SellerApplicationService.ApplicationNotFoundException exception) {
            return unauthorized();
        }
    }

    @GetMapping("/orders")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getOrders(HttpServletRequest request) {
        var seller = sellerSessionService.getAuthenticatedSeller(request);
        if (seller.isEmpty()) {
            return unauthorized();
        }
        return ResponseEntity.ok(orderItemRepository.findSellerOrderItems(seller.get().getId())
                .stream()
                .map(this::toSellerOrderLine)
                .toList());
    }

    @PutMapping("/orders/{itemId}/status")
    @Transactional
    public ResponseEntity<?> updateOrderStatus(
            @PathVariable Long itemId,
            @RequestBody OrderStatusRequest statusRequest,
            HttpServletRequest request) {
        var seller = sellerSessionService.getAuthenticatedSeller(request);
        if (seller.isEmpty()) {
            return unauthorized();
        }
        if (statusRequest == null || statusRequest.status() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Order status is required."));
        }

        var itemOptional = orderItemRepository.findByIdAndProduct_Seller_Id(itemId, seller.get().getId());
        if (itemOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        OrderItem item = itemOptional.get();
        if ("Cancelled".equalsIgnoreCase(item.getOrder().getStatus())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Cancelled orders cannot be updated."));
        }

        String current = item.getSellerStatus();
        String requested = statusRequest.status().trim();
        boolean allowed = ("Processing".equals(current) && "Shipped".equals(requested))
                || ("Shipped".equals(current) && "Delivered".equals(requested));
        if (!allowed) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "Order status can only move from Processing to Shipped and Shipped to Delivered."
            ));
        }

        item.setSellerStatus(requested);
        orderItemRepository.save(item);
        return ResponseEntity.ok(toSellerOrderLine(item));
    }

    @GetMapping("/earnings")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getEarnings(HttpServletRequest request) {
        var seller = sellerSessionService.getAuthenticatedSeller(request);
        if (seller.isEmpty()) {
            return unauthorized();
        }
        Long sellerId = seller.get().getId();
        List<SellerOrderLine> deliveredOrders = orderItemRepository.findDeliveredSellerOrderItems(sellerId)
                .stream()
                .map(this::toSellerOrderLine)
                .toList();
        Double amount = orderItemRepository.sumDeliveredSellerSales(sellerId);
        return ResponseEntity.ok(new EarningsSummary(amount == null ? 0 : amount, deliveredOrders));
    }

    private SellerOrderLine toSellerOrderLine(OrderItem item) {
        var order = item.getOrder();
        var product = item.getProduct();
        String status = "Cancelled".equalsIgnoreCase(order.getStatus())
                ? "Cancelled"
                : item.getSellerStatus();
        return new SellerOrderLine(
                item.getId(),
                order.getId(),
                order.getCreatedAt(),
                order.getFullName(),
                order.getEmail(),
                order.getPhone(),
                order.getAddress() + ", " + order.getCity() + " " + order.getPincode(),
                product.getId(),
                product.getName(),
                item.getQuantity(),
                item.getPrice() * item.getQuantity(),
                status
        );
    }

    private ResponseEntity<Map<String, Object>> unauthorized() {
        return ResponseEntity.status(401).body(Map.of(
                "success", false,
                "message", "Seller authentication is required."
        ));
    }

    public record DashboardStats(long totalProducts, long totalOrders, long pendingOrders, Double totalSales) {}
    public record SellerProfile(
            Long id,
            String sellerName,
            String shopName,
            String email,
            String mobileNumber,
            String shopAddress,
            String shopCategory
    ) {
        private static SellerProfile from(SellerApplication seller) {
            return new SellerProfile(
                    seller.getId(),
                    seller.getSellerName(),
                    seller.getShopName(),
                    seller.getEmail(),
                    seller.getMobileNumber(),
                    seller.getShopAddress(),
                    seller.getShopCategory()
            );
        }
    }
    public record OrderStatusRequest(String status) {}
    public record SellerOrderLine(
            Long itemId,
            Long orderId,
            java.time.LocalDateTime createdAt,
            String customerName,
            String customerEmail,
            String customerPhone,
            String deliveryAddress,
            Long productId,
            String productName,
            Integer quantity,
            Double amount,
            String status
    ) {}
    public record EarningsSummary(Double totalEarnings, List<SellerOrderLine> transactions) {}
}
