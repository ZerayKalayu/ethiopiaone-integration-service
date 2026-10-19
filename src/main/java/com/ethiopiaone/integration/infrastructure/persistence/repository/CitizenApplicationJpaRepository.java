// infrastructure/persistence/repository/CitizenApplicationJpaRepository.java
package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.infrastructure.persistence.entity.CitizenApplicationJpaEntity;
import com.ethiopiaone.integration.infrastructure.persistence.repository.projection.LabelCount;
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

    // Citizen-scoped list: only the applications the caller submitted.
    Page<CitizenApplicationJpaEntity> findBySubmittedBy(
            String submittedBy, Pageable pageable);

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

    // ---- Dashboard aggregate projections ----

    @Query("SELECT COUNT(e) FROM CitizenApplicationJpaEntity e")
    long countAllApplications();

    @Query("SELECT e.applicationStatus AS label, COUNT(e) AS count " +
            "FROM CitizenApplicationJpaEntity e GROUP BY e.applicationStatus ORDER BY COUNT(e) DESC")
    List<LabelCount> aggregateByStatus();

    @Query("SELECT e.serviceName AS label, COUNT(e) AS count " +
            "FROM CitizenApplicationJpaEntity e GROUP BY e.serviceName ORDER BY COUNT(e) DESC")
    List<LabelCount> aggregateByServiceName();

    @Query("SELECT FUNCTION('to_char', e.submittedAt, 'YYYY-MM-DD') AS label, COUNT(e) AS count " +
            "FROM CitizenApplicationJpaEntity e " +
            "GROUP BY FUNCTION('to_char', e.submittedAt, 'YYYY-MM-DD') " +
            "ORDER BY FUNCTION('to_char', e.submittedAt, 'YYYY-MM-DD')")
    List<LabelCount> aggregateBySubmissionDate();

    // Average processing time (days) for applications that reached a terminal
    // state. Native query: EXTRACT(EPOCH ...) is not portable JPQL.
    @Query(value = "SELECT AVG(EXTRACT(EPOCH FROM (updated_at - submitted_at)) / 86400.0) " +
            "FROM citizen_applications " +
            "WHERE application_status IN ('APPROVED','REJECTED','COMPLETED')",
            nativeQuery = true)
    Double averageProcessingDays();
}