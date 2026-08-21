// infrastructure/persistence/repository/CitizenApplicationJpaRepository.java
package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.infrastructure.persistence.entity.CitizenApplicationJpaEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CitizenApplicationJpaRepository
        extends JpaRepository<CitizenApplicationJpaEntity, UUID> {

    // B-tree index — direct column lookup
    Optional<CitizenApplicationJpaEntity> findByApplicationNumber(
            String referenceNumber);

    List<CitizenApplicationJpaEntity> findByApplicationNumberIn(
            List<String> applicationNumbers);

    Optional<CitizenApplicationJpaEntity> findByApplicationId(UUID applicationId);

    List<CitizenApplicationJpaEntity> findByServiceId(UUID serviceId);

    List<CitizenApplicationJpaEntity> findByEmail(String email);

    List<CitizenApplicationJpaEntity> findByPhoneNumber(String phoneNumber);

    List<CitizenApplicationJpaEntity> findByApplicationStatus(
            ApplicationStatus status);

    // JPQL for applicationStatus + serviceId combined filter
    @Query("SELECT e FROM CitizenApplicationJpaEntity e " +
            "WHERE e.serviceId = :serviceId " +
            "AND e.applicationStatus = :applicationStatus " +
            "ORDER BY e.submittedAt DESC")
    List<CitizenApplicationJpaEntity> findByServiceIdAndApplicationStatus(
            @Param("serviceId") UUID serviceId,
            @Param("applicationStatus") ApplicationStatus applicationStatus);
    Page<CitizenApplicationJpaEntity>
    findAll(Pageable pageable);
}