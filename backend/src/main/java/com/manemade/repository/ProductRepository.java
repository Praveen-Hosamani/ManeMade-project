package com.manemade.repository;

import com.manemade.model.Product;
import com.manemade.model.ProductApprovalStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    @EntityGraph(attributePaths = "seller")
    List<Product> findByApprovalStatusAndActiveTrueAndDeletedFalseOrderByIdDesc(
            ProductApprovalStatus approvalStatus
    );

    @EntityGraph(attributePaths = "seller")
    List<Product> findByDeletedFalseOrderByIdDesc();

    @EntityGraph(attributePaths = "seller")
    List<Product> findBySeller_IdAndDeletedFalseOrderByIdDesc(Long sellerId);

    Optional<Product> findByIdAndSeller_IdAndDeletedFalse(Long productId, Long sellerId);

    long countBySeller_IdAndDeletedFalse(Long sellerId);

    @Modifying
    @Query("update Product product set product.active = false where product.seller.id = :sellerId")
    int deactivateBySellerId(@Param("sellerId") Long sellerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select product from Product product where product.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);
}
