package com.manemade.controller;

import com.manemade.model.Product;
import com.manemade.model.SellerApplication;
import com.manemade.service.AdminSessionService;
import com.manemade.service.ProductService;
import com.manemade.service.SellerSessionService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class ProductAccessControllerTest {

    @Test
    void sellerProductApiRequiresAnApprovedSellerSession() {
        ProductService productService = mock(ProductService.class);
        SellerSessionService sessions = mock(SellerSessionService.class);
        SellerProductController controller = new SellerProductController(productService, sessions);
        MockHttpServletRequest request = new MockHttpServletRequest();
        when(sessions.getAuthenticatedSeller(request)).thenReturn(Optional.empty());

        var response = controller.getProducts(request);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        verifyNoInteractions(productService);
    }

    @Test
    void sellerProductListIsScopedToAuthenticatedSellerId() {
        ProductService productService = mock(ProductService.class);
        SellerSessionService sessions = mock(SellerSessionService.class);
        SellerProductController controller = new SellerProductController(productService, sessions);
        MockHttpServletRequest request = new MockHttpServletRequest();
        SellerApplication seller = new SellerApplication();
        seller.setId(73L);
        when(sessions.getAuthenticatedSeller(request)).thenReturn(Optional.of(seller));
        when(productService.getSellerProducts(73L)).thenReturn(List.of(new Product()));

        var response = controller.getProducts(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(productService).getSellerProducts(73L);
    }

    @Test
    void adminInventoryApiRequiresAdminSession() {
        ProductService productService = mock(ProductService.class);
        AdminSessionService sessions = mock(AdminSessionService.class);
        AdminProductController controller = new AdminProductController(productService, sessions);
        MockHttpServletRequest request = new MockHttpServletRequest();
        when(sessions.isAuthenticated(request)).thenReturn(false);

        var response = controller.getProducts(request);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        verifyNoInteractions(productService);
    }
}
