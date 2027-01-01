package com.manemade.controller;

import com.manemade.model.Order;
import com.manemade.model.OrderItem;
import com.manemade.model.Product;
import com.manemade.model.ProductApprovalStatus;
import com.manemade.repository.OrderRepository;
import com.manemade.repository.ProductRepository;
import com.manemade.service.AdminSessionService;
import com.manemade.service.SellerSessionService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OrderControllerSellerCommerceTest {

    private final OrderRepository orderRepository = mock(OrderRepository.class);
    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final AdminSessionService adminSessionService = mock(AdminSessionService.class);
    private final SellerSessionService sellerSessionService = mock(SellerSessionService.class);
    private final OrderController orderController = new OrderController(
            orderRepository,
            productRepository,
            adminSessionService,
            sellerSessionService
    );

    @Test
    void orderUsesDatabasePriceInsteadOfClientPriceOrTotal() {
        Product product = availableProduct();
        when(productRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(product));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(123L);
            return order;
        });

        Map<String, Object> request = Map.of(
                "fullName", "Customer",
                "email", "customer@example.test",
                "phone", "1234567890",
                "address", "10 Main Street",
                "city", "Bengaluru",
                "pincode", "560001",
                "paymentMethod", "COD",
                "totalAmount", 1,
                "items", List.of(Map.of("id", 8, "quantity", 2, "price", 1))
        );

        orderController.createOrder(request);

        var orderCaptor = org.mockito.ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(orderCaptor.capture());
        Order saved = orderCaptor.getValue();
        assertEquals(50.0, saved.getTotalAmount());
        OrderItem line = saved.getItems().get(0);
        assertEquals(25.0, line.getPrice());
        assertEquals("Processing", line.getSellerStatus());
    }

    @Test
    void refusesPendingSellerProductsAtCheckout() {
        Product product = availableProduct();
        product.setApprovalStatus(ProductApprovalStatus.PENDING);
        when(productRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(product));

        Map<String, Object> request = Map.of(
                "fullName", "Customer",
                "email", "customer@example.test",
                "phone", "1234567890",
                "address", "10 Main Street",
                "city", "Bengaluru",
                "pincode", "560001",
                "paymentMethod", "COD",
                "items", List.of(Map.of("id", 8, "quantity", 1, "price", 25))
        );

        assertThrows(IllegalArgumentException.class, () -> orderController.createOrder(request));
        verifyNoInteractions(orderRepository);
    }

    private Product availableProduct() {
        Product product = new Product();
        product.setId(8L);
        product.setName("Product");
        product.setPrice(25.0);
        product.setStockStatus("In Stock");
        product.setApprovalStatus(ProductApprovalStatus.APPROVED);
        product.setActive(true);
        return product;
    }
}
