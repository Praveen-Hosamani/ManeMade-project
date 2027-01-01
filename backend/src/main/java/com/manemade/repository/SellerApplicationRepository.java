package com.manemade.repository;

import com.manemade.model.SellerApplication;
import com.manemade.model.SellerApplicationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface SellerApplicationRepository extends JpaRepository<SellerApplication, Long> {

    Optional<SellerApplication> findByEmailIgnoreCase(String email);

    List<SellerApplication> findByStatusOrderBySubmittedAtAsc(SellerApplicationStatus status);

    List<SellerApplication> findByStatusAndActiveTrueOrderBySubmittedAtAsc(
            SellerApplicationStatus status
    );

    List<SellerApplication> findByStatusAndPasswordHashIsNullOrderBySubmittedAtAsc(
            SellerApplicationStatus status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select application from SellerApplication application where application.id = :id")
    Optional<SellerApplication> findByIdForUpdate(@Param("id") Long id);
}
