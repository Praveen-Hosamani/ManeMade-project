package com.manemade.service;

import com.manemade.model.Product;
import com.manemade.model.ProductApprovalStatus;
import com.manemade.model.SellerApplication;
import com.manemade.repository.ProductRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ProductServiceTest {

    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final SellerApplicationService sellerApplicationService = mock(SellerApplicationService.class);
    private final ProductService productService = new ProductService(productRepository, sellerApplicationService);

    @Test
    void createsSellerProductAsPendingAndInactive() {
        SellerApplication seller = seller(12L);
        when(sellerApplicationService.getAuthorizedSellerById(12L)).thenReturn(Optional.of(seller));
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Product created = productService.createSellerProduct(12L, request(5));

        assertEquals(ProductApprovalStatus.PENDING, created.getApprovalStatus());
        assertFalse(created.isActive());
        assertSame(seller, created.getSeller());
        assertEquals("Low Stock", created.getStockStatus());
        verify(productRepository).save(created);
    }

    @Test
    void editingOwnedApprovedProductHidesItUntilReapproval() {
        Product product = product(42L, 12L, ProductApprovalStatus.APPROVED, true);
        product.setRejectionReason("old reason");
        when(productRepository.findByIdAndSeller_IdAndDeletedFalse(42L, 12L)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Product updated = productService.updateSellerProduct(12L, 42L, request(9));

        assertEquals(ProductApprovalStatus.PENDING, updated.getApprovalStatus());
        assertFalse(updated.isActive());
        assertNull(updated.getRejectionReason());
        verify(productRepository).save(updated);
    }

    @Test
    void sellerCannotEditAnotherSellersProduct() {
        when(productRepository.findByIdAndSeller_IdAndDeletedFalse(42L, 12L)).thenReturn(Optional.empty());

        assertThrows(ProductService.ProductNotFoundException.class,
                () -> productService.updateSellerProduct(12L, 42L, request(9)));
        verify(productRepository, never()).save(any());
    }

    @Test
    void adminApprovalPublishesSellerProductAndRejectionStoresReason() {
        Product product = product(42L, 12L, ProductApprovalStatus.PENDING, false);
        when(productRepository.findById(42L)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Product approved = productService.reviewSellerProduct(42L, ProductApprovalStatus.APPROVED, null);
        assertTrue(approved.isActive());
        assertEquals(ProductApprovalStatus.APPROVED, approved.getApprovalStatus());

        approved.setApprovalStatus(ProductApprovalStatus.PENDING);
        approved.setActive(false);
        Product rejected = productService.reviewSellerProduct(42L, ProductApprovalStatus.REJECTED, "Image is unclear");
        assertFalse(rejected.isActive());
        assertEquals(ProductApprovalStatus.REJECTED, rejected.getApprovalStatus());
        assertEquals("Image is unclear", rejected.getRejectionReason());
    }

    @Test
    void adminDeleteHidesSellerProductWithoutRemovingOrderHistoryReference() {
        Product product = product(42L, 12L, ProductApprovalStatus.APPROVED, true);
        when(productRepository.findById(42L)).thenReturn(Optional.of(product));

        productService.deleteProduct(42L);

        assertTrue(product.isDeleted());
        assertFalse(product.isActive());
        verify(productRepository).save(product);
        verify(productRepository, never()).delete(any(Product.class));
    }

    @Test
    void publicProductListingQueriesOnlyApprovedActiveAndNotDeletedProducts() {
        List<Product> publicProducts = List.of(product(1L, null, ProductApprovalStatus.APPROVED, true));
        when(productRepository.findByApprovalStatusAndActiveTrueAndDeletedFalseOrderByIdDesc(
                ProductApprovalStatus.APPROVED
        )).thenReturn(publicProducts);

        assertSame(publicProducts, productService.getAllProducts());
        verify(productRepository).findByApprovalStatusAndActiveTrueAndDeletedFalseOrderByIdDesc(
                ProductApprovalStatus.APPROVED
        );
    }

    @Test
    void rejectsNegativeStockQuantity() {
        assertThrows(IllegalArgumentException.class,
                () -> productService.createSellerProduct(12L, request(-1)));
        verifyNoInteractions(sellerApplicationService);
    }

    private ProductService.ProductFormRequest request(int stockQuantity) {
        return new ProductService.ProductFormRequest(
                "Handmade soap",
                250.0,
                "100 g",
                "In Stock",
                "https://example.test/soap.jpg",
                null,
                "Bath",
                "Natural handmade soap",
                stockQuantity
        );
    }

    private Product product(Long id, Long sellerId, ProductApprovalStatus status, boolean active) {
        Product product = new Product();
        product.setId(id);
        product.setName("Handmade soap");
        product.setPrice(250.0);
        product.setStockStatus("In Stock");
        product.setWeight("100 g");
        product.setImage("https://example.test/soap.jpg");
        product.setApprovalStatus(status);
        product.setActive(active);
        if (sellerId != null) {
            product.setSeller(seller(sellerId));
        }
        return product;
    }

    private SellerApplication seller(Long id) {
        SellerApplication seller = new SellerApplication();
        seller.setId(id);
        seller.setSellerName("Seller");
        seller.setShopName("Shop");
        seller.setStatus(com.manemade.model.SellerApplicationStatus.APPROVED);
        seller.setActive(true);
        return seller;
    }
}
