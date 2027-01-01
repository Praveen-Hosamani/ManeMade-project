package com.manemade.service;

import com.manemade.model.SellerApplication;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class SellerSessionService {

    public static final String SESSION_ATTRIBUTE = "sellerApplicationId";

    private final SellerApplicationService sellerApplicationService;

    public SellerSessionService(SellerApplicationService sellerApplicationService) {
        this.sellerApplicationService = sellerApplicationService;
    }

    public Optional<SellerApplication> getAuthenticatedSeller(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute(SESSION_ATTRIBUTE) instanceof Long sellerId)) {
            return Optional.empty();
        }

        Optional<SellerApplication> seller = sellerApplicationService.getAuthorizedSellerById(sellerId);
        if (seller.isEmpty()) {
            session.removeAttribute(SESSION_ATTRIBUTE);
        }
        return seller;
    }
}
