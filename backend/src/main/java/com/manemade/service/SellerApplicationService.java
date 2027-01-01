package com.manemade.service;

import com.manemade.model.SellerApplication;
import com.manemade.model.SellerApplicationStatus;
import com.manemade.repository.ProductRepository;
import com.manemade.repository.SellerApplicationRepository;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class SellerApplicationService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern MOBILE_PATTERN = Pattern.compile("^[+0-9() -]{7,30}$");
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_BCRYPT_PASSWORD_BYTES = 72;

    private final SellerApplicationRepository applicationRepository;
    private final ProductRepository productRepository;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public SellerApplicationService(
            SellerApplicationRepository applicationRepository,
            ProductRepository productRepository) {
        this.applicationRepository = applicationRepository;
        this.productRepository = productRepository;
    }

    @Transactional
    public SellerApplication submitApplication(SellerApplicationRequest request) {
        validate(request);
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        Optional<SellerApplication> existing = applicationRepository.findByEmailIgnoreCase(email);
        SellerApplication application;

        if (existing.isPresent()) {
            application = existing.get();
            boolean incompletePendingApplication =
                    application.getStatus() == SellerApplicationStatus.PENDING
                            && isBlank(application.getPasswordHash());
            if (application.getStatus() != SellerApplicationStatus.REJECTED
                    && !incompletePendingApplication) {
                throw new ApplicationConflictException("An application already exists for this email.");
            }
        } else {
            application = new SellerApplication();
        }

        application.setSellerName(request.sellerName().trim());
        application.setShopName(request.shopName().trim());
        application.setEmail(email);
        application.setMobileNumber(request.mobileNumber().trim());
        application.setShopAddress(request.shopAddress().trim());
        application.setShopCategory(request.shopCategory().trim());
        application.setPasswordHash(passwordEncoder.encode(request.password()));
        application.setStatus(SellerApplicationStatus.PENDING);
        application.setActive(false);
        application.setSubmittedAt(LocalDateTime.now());
        application.setReviewedAt(null);
        return applicationRepository.save(application);
    }

    public List<SellerApplication> getPendingApplications() {
        return applicationRepository.findByStatusOrderBySubmittedAtAsc(SellerApplicationStatus.PENDING);
    }

    public List<SellerApplication> getApprovedActiveSellers() {
        return applicationRepository.findByStatusAndActiveTrueOrderBySubmittedAtAsc(
                SellerApplicationStatus.APPROVED
        );
    }

    @Transactional
    public void removeApprovedSeller(Long id) {
        SellerApplication seller = applicationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ApplicationNotFoundException("Seller account not found."));
        if (seller.getStatus() != SellerApplicationStatus.APPROVED) {
            throw new ApplicationConflictException("Only approved sellers can be removed here.");
        }
        seller.setActive(false);
        applicationRepository.save(seller);
        productRepository.deactivateBySellerId(id);
    }

    public List<SellerApplication> getApprovedSellersNeedingPasswordSetup() {
        return applicationRepository.findByStatusAndPasswordHashIsNullOrderBySubmittedAtAsc(
                SellerApplicationStatus.APPROVED
        );
    }

    public SellerLoginResult authenticateSeller(String email, String password) {
        Optional<SellerApplication> application = applicationRepository.findByEmailIgnoreCase(email.trim());
        if (application.isEmpty()) {
            return new SellerLoginResult(SellerLoginStatus.INVALID_CREDENTIALS, null);
        }

        SellerApplication seller = application.get();
        if (seller.getStatus() == SellerApplicationStatus.PENDING) {
            return new SellerLoginResult(SellerLoginStatus.PENDING_APPROVAL, null);
        }
        if (seller.getStatus() == SellerApplicationStatus.REJECTED) {
            return new SellerLoginResult(SellerLoginStatus.REJECTED, null);
        }
        if (!seller.isActive()) {
            return new SellerLoginResult(SellerLoginStatus.INACTIVE, null);
        }
        if (isBlank(seller.getPasswordHash())) {
            return new SellerLoginResult(SellerLoginStatus.PASSWORD_NOT_SET, null);
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_PASSWORD_BYTES) {
            return new SellerLoginResult(SellerLoginStatus.INVALID_CREDENTIALS, null);
        }
        if (!passwordEncoder.matches(password, seller.getPasswordHash())) {
            return new SellerLoginResult(SellerLoginStatus.INVALID_CREDENTIALS, null);
        }
        return new SellerLoginResult(SellerLoginStatus.SUCCESS, seller.getId());
    }

    public Optional<SellerApplication> getAuthorizedSellerById(Long id) {
        return applicationRepository.findById(id)
                .filter(seller -> seller.getStatus() == SellerApplicationStatus.APPROVED && seller.isActive());
    }

    @Transactional
    public SellerApplication updateSellerProfile(Long sellerId, SellerProfileRequest request) {
        if (request == null
                || isBlank(request.sellerName())
                || isBlank(request.shopName())
                || isBlank(request.mobileNumber())
                || isBlank(request.shopAddress())
                || isBlank(request.shopCategory())) {
            throw new IllegalArgumentException("Complete all shop profile fields.");
        }
        if (request.sellerName().trim().length() > 150
                || request.shopName().trim().length() > 150
                || request.shopCategory().trim().length() > 100
                || request.shopAddress().trim().length() > 5000) {
            throw new IllegalArgumentException("One or more profile fields exceed the allowed length.");
        }
        if (!MOBILE_PATTERN.matcher(request.mobileNumber().trim()).matches()) {
            throw new IllegalArgumentException("Enter a valid mobile number.");
        }

        SellerApplication seller = getAuthorizedSellerById(sellerId)
                .orElseThrow(() -> new ApplicationNotFoundException("Authorized seller account not found."));
        seller.setSellerName(request.sellerName().trim());
        seller.setShopName(request.shopName().trim());
        seller.setMobileNumber(request.mobileNumber().trim());
        seller.setShopAddress(request.shopAddress().trim());
        seller.setShopCategory(request.shopCategory().trim());
        return applicationRepository.save(seller);
    }

    @Transactional
    public SellerApplication initializeApprovedSellerPassword(
            Long id,
            String password,
            String confirmPassword) {
        validatePassword(password, confirmPassword);
        SellerApplication application = applicationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ApplicationNotFoundException("Seller application not found."));
        if (application.getStatus() != SellerApplicationStatus.APPROVED) {
            throw new ApplicationConflictException("Only approved sellers can initialize password login.");
        }
        if (!isBlank(application.getPasswordHash())) {
            throw new ApplicationConflictException("This seller already has a password configured.");
        }

        application.setPasswordHash(passwordEncoder.encode(password));
        application.setActive(true);
        return applicationRepository.save(application);
    }

    @Transactional
    public SellerApplication approveApplication(Long id) {
        SellerApplication application = getPendingApplicationForUpdate(id);
        if (isBlank(application.getPasswordHash())) {
            throw new ApplicationConflictException(
                    "The seller must submit a password before this application can be approved."
            );
        }

        application.setStatus(SellerApplicationStatus.APPROVED);
        application.setActive(true);
        application.setReviewedAt(LocalDateTime.now());
        return applicationRepository.save(application);
    }

    @Transactional
    public SellerApplication rejectApplication(Long id) {
        SellerApplication application = getPendingApplicationForUpdate(id);
        application.setStatus(SellerApplicationStatus.REJECTED);
        application.setActive(false);
        application.setReviewedAt(LocalDateTime.now());
        return applicationRepository.save(application);
    }

    private SellerApplication getPendingApplicationForUpdate(Long id) {
        SellerApplication application = applicationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ApplicationNotFoundException("Seller application not found."));
        if (application.getStatus() != SellerApplicationStatus.PENDING) {
            throw new ApplicationConflictException("Only pending seller applications can be reviewed.");
        }
        return application;
    }

    private void validate(SellerApplicationRequest request) {
        if (request == null
                || isBlank(request.sellerName())
                || isBlank(request.shopName())
                || isBlank(request.email())
                || isBlank(request.mobileNumber())
                || isBlank(request.shopAddress())
                || isBlank(request.shopCategory())
                || isBlank(request.password())
                || isBlank(request.confirmPassword())) {
            throw new IllegalArgumentException("Complete all seller registration fields.");
        }
        if (!EMAIL_PATTERN.matcher(request.email().trim()).matches()) {
            throw new IllegalArgumentException("Enter a valid email address.");
        }
        if (request.sellerName().trim().length() > 150
                || request.shopName().trim().length() > 150
                || request.email().trim().length() > 255
                || request.shopCategory().trim().length() > 100
                || request.shopAddress().trim().length() > 5000) {
            throw new IllegalArgumentException("One or more registration fields exceed the allowed length.");
        }
        if (!MOBILE_PATTERN.matcher(request.mobileNumber().trim()).matches()) {
            throw new IllegalArgumentException("Enter a valid mobile number.");
        }
        validatePassword(request.password(), request.confirmPassword());
    }

    private void validatePassword(String password, String confirmPassword) {
        if (isBlank(password) || isBlank(confirmPassword)) {
            throw new IllegalArgumentException("Password and confirmation are required.");
        }
        if (password.length() < MIN_PASSWORD_LENGTH
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_PASSWORD_BYTES) {
            throw new IllegalArgumentException("Password must be at least 8 characters and no more than 72 bytes.");
        }
        if (!password.equals(confirmPassword)) {
            throw new IllegalArgumentException("Password and confirmation do not match.");
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public record SellerApplicationRequest(
            String sellerName,
            String shopName,
            String email,
            String mobileNumber,
            String shopAddress,
            String shopCategory,
            String password,
            String confirmPassword
    ) {}

    public record SellerProfileRequest(
            String sellerName,
            String shopName,
            String mobileNumber,
            String shopAddress,
            String shopCategory
    ) {}

    public enum SellerLoginStatus {
        SUCCESS,
        INVALID_CREDENTIALS,
        PENDING_APPROVAL,
        REJECTED,
        INACTIVE,
        PASSWORD_NOT_SET
    }

    public record SellerLoginResult(SellerLoginStatus status, Long sellerId) {}

    public static class ApplicationConflictException extends RuntimeException {
        public ApplicationConflictException(String message) {
            super(message);
        }
    }

    public static class ApplicationNotFoundException extends RuntimeException {
        public ApplicationNotFoundException(String message) {
            super(message);
        }
    }
}
