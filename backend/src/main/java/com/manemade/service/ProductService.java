package com.manemade.service;

import com.manemade.model.Product;
import com.manemade.model.ProductApprovalStatus;
import com.manemade.model.SellerApplication;
import com.manemade.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final SellerApplicationService sellerApplicationService;

    public ProductService(
            ProductRepository productRepository,
            SellerApplicationService sellerApplicationService) {
        this.productRepository = productRepository;
        this.sellerApplicationService = sellerApplicationService;
    }

    @Transactional(readOnly = true)
    public List<Product> getAllProducts() {
        return productRepository.findByApprovalStatusAndActiveTrueAndDeletedFalseOrderByIdDesc(
                ProductApprovalStatus.APPROVED
        );
    }

    @Transactional(readOnly = true)
    public Optional<Product> getProductById(Long id) {
        return productRepository.findById(id)
                .filter(product -> !product.isDeleted()
                        && product.isActive()
                        && product.getApprovalStatus() == ProductApprovalStatus.APPROVED);
    }

    @Transactional(readOnly = true)
    public List<Product> getAdminProducts() {
        return productRepository.findByDeletedFalseOrderByIdDesc();
    }

    @Transactional
    public Product createAdminProduct(ProductFormRequest request) {
        validateProduct(request);
        Product product = new Product();
        applyAdminFields(product, request);
        product.setCategory(normalizeOptional(request.category(), "General"));
        product.setDescription(normalizeOptional(request.description(), ""));
        product.setStockQuantity(request.stockQuantity() == null ? 0 : request.stockQuantity());
        product.setApprovalStatus(ProductApprovalStatus.APPROVED);
        product.setActive(true);
        return productRepository.save(product);
    }

    @Transactional
    public Product updateAdminProduct(Long id, ProductFormRequest request) {
        validateProduct(request);
        Product product = getManageableProduct(id);
        applyAdminFields(product, request);
        if (request.category() != null) {
            product.setCategory(normalizeOptional(request.category(), "General"));
        }
        if (request.description() != null) {
            product.setDescription(normalizeOptional(request.description(), ""));
        }
        if (request.stockQuantity() != null) {
            validateStockQuantity(request.stockQuantity());
            product.setStockQuantity(request.stockQuantity());
        }
        return productRepository.save(product);
    }

    @Transactional
    public void deleteProduct(Long id) {
        Product product = getManageableProduct(id);
        if (product.getSeller() != null) {
            product.setDeleted(true);
            product.setActive(false);
            productRepository.save(product);
            return;
        }
        productRepository.delete(product);
    }

    @Transactional(readOnly = true)
    public List<Product> getSellerProducts(Long sellerId) {
        return productRepository.findBySeller_IdAndDeletedFalseOrderByIdDesc(sellerId);
    }

    @Transactional
    public Product createSellerProduct(Long sellerId, ProductFormRequest request) {
        validateSellerProduct(request);
        SellerApplication seller = getAuthorizedSeller(sellerId);
        Product product = new Product();
        applySellerFields(product, request);
        product.setSeller(seller);
        product.setApprovalStatus(ProductApprovalStatus.PENDING);
        product.setActive(false);
        return productRepository.save(product);
    }

    @Transactional
    public Product updateSellerProduct(Long sellerId, Long productId, ProductFormRequest request) {
        validateSellerProduct(request);
        Product product = productRepository.findByIdAndSeller_IdAndDeletedFalse(productId, sellerId)
                .orElseThrow(() -> new ProductNotFoundException("Product not found."));
        applySellerFields(product, request);
        product.setApprovalStatus(ProductApprovalStatus.PENDING);
        product.setActive(false);
        product.setRejectionReason(null);
        return productRepository.save(product);
    }

    @Transactional
    public void deleteSellerProduct(Long sellerId, Long productId) {
        Product product = productRepository.findByIdAndSeller_IdAndDeletedFalse(productId, sellerId)
                .orElseThrow(() -> new ProductNotFoundException("Product not found."));
        product.setDeleted(true);
        product.setActive(false);
        productRepository.save(product);
    }

    @Transactional
    public Product reviewSellerProduct(Long productId, ProductApprovalStatus status, String rejectionReason) {
        if (status != ProductApprovalStatus.APPROVED && status != ProductApprovalStatus.REJECTED) {
            throw new IllegalArgumentException("Product status must be APPROVED or REJECTED.");
        }
        if (rejectionReason != null && rejectionReason.trim().length() > 5000) {
            throw new IllegalArgumentException("Rejection reason must be 5000 characters or fewer.");
        }
        Product product = getManageableProduct(productId);
        if (product.getSeller() == null) {
            throw new IllegalArgumentException("Only seller-submitted products require review.");
        }
        product.setApprovalStatus(status);
        product.setActive(status == ProductApprovalStatus.APPROVED);
        product.setRejectionReason(status == ProductApprovalStatus.REJECTED
                ? normalizeOptional(rejectionReason, null)
                : null);
        return productRepository.save(product);
    }

    @Transactional
    public Product setProductAvailability(Long productId, boolean active) {
        Product product = getManageableProduct(productId);
        if (active && product.getApprovalStatus() != ProductApprovalStatus.APPROVED) {
            throw new IllegalArgumentException("Only approved products can be activated.");
        }
        product.setActive(active);
        return productRepository.save(product);
    }

    private Product getManageableProduct(Long id) {
        return productRepository.findById(id)
                .filter(product -> !product.isDeleted())
                .orElseThrow(() -> new ProductNotFoundException("Product not found."));
    }

    private SellerApplication getAuthorizedSeller(Long sellerId) {
        return sellerApplicationService.getAuthorizedSellerById(sellerId)
                .orElseThrow(() -> new ProductNotFoundException("Authorized seller account not found."));
    }

    private void validateSellerProduct(ProductFormRequest request) {
        validateProduct(request);
        if (request.category() == null || request.category().isBlank()
                || request.description() == null || request.description().isBlank()
                || request.stockQuantity() == null) {
            throw new IllegalArgumentException("Complete all product fields.");
        }
        validateStockQuantity(request.stockQuantity());
        if (request.category().trim().length() > 100) {
            throw new IllegalArgumentException("Category must be 100 characters or fewer.");
        }
        if (request.description().trim().length() > 5000) {
            throw new IllegalArgumentException("Description must be 5000 characters or fewer.");
        }
    }

    private void validateProduct(ProductFormRequest request) {
        if (request == null
                || request.name() == null || request.name().isBlank()
                || request.price() == null
                || request.weight() == null || request.weight().isBlank()
                || request.stockStatus() == null || request.stockStatus().isBlank()
                || request.image() == null || request.image().isBlank()) {
            throw new IllegalArgumentException("Complete all required product fields.");
        }
        if (request.name().trim().length() > 150
                || request.weight().trim().length() > 100
                || request.stockStatus().trim().length() > 30
                || request.image().trim().length() > 2048
                || (request.category() != null && request.category().trim().length() > 100)
                || (request.description() != null && request.description().trim().length() > 5000)
                || (request.updates() != null && request.updates().trim().length() > 255)) {
            throw new IllegalArgumentException("One or more product fields exceed the allowed length.");
        }
        if (!List.of("In Stock", "Low Stock", "Out of Stock")
                .contains(request.stockStatus().trim())) {
            throw new IllegalArgumentException("Stock status must be In Stock, Low Stock, or Out of Stock.");
        }
        if (!Double.isFinite(request.price()) || request.price() <= 0) {
            throw new IllegalArgumentException("Price must be a positive number.");
        }
        if (request.stockQuantity() != null) {
            validateStockQuantity(request.stockQuantity());
        }
        validateImageReference(request.image());
    }

    private void validateImageReference(String image) {
        String value = image.trim();
        String lower = value.toLowerCase(Locale.ROOT);
        if (value.startsWith("/") || value.startsWith("./") || lower.startsWith("data:image/")) {
            return;
        }
        try {
            URI uri = URI.create(value);
            if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null) {
                throw new IllegalArgumentException("Product image must be a valid HTTP(S) URL or local path.");
            }
        } catch (IllegalArgumentException exception) {
            if (exception.getMessage() != null && exception.getMessage().startsWith("Product image")) {
                throw exception;
            }
            throw new IllegalArgumentException("Product image must be a valid HTTP(S) URL or local path.");
        }
    }

    private void validateStockQuantity(Integer quantity) {
        if (quantity == null || quantity < 0) {
            throw new IllegalArgumentException("Stock quantity cannot be negative.");
        }
    }

    private void applyAdminFields(Product product, ProductFormRequest request) {
        product.setName(request.name().trim());
        product.setPrice(request.price());
        product.setWeight(request.weight().trim());
        product.setStockStatus(request.stockStatus().trim());
        product.setImage(request.image().trim());
        product.setUpdates(normalizeOptional(request.updates(), ""));
    }

    private void applySellerFields(Product product, ProductFormRequest request) {
        product.setName(request.name().trim());
        product.setPrice(request.price());
        product.setWeight(request.weight().trim());
        product.setImage(request.image().trim());
        product.setCategory(request.category().trim());
        product.setDescription(request.description().trim());
        product.setStockQuantity(request.stockQuantity());
        product.setStockStatus(stockStatusFor(request.stockQuantity()));
    }

    private String stockStatusFor(int quantity) {
        if (quantity == 0) {
            return "Out of Stock";
        }
        return quantity <= 5 ? "Low Stock" : "In Stock";
    }

    private String normalizeOptional(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    public record ProductFormRequest(
            String name,
            Double price,
            String weight,
            String stockStatus,
            String image,
            String updates,
            String category,
            String description,
            Integer stockQuantity
    ) {}

    public static class ProductNotFoundException extends RuntimeException {
        public ProductNotFoundException(String message) {
            super(message);
        }
    }
}
