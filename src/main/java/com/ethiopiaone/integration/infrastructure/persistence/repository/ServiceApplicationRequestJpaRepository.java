// infrastructure/persistence/repository/ServiceApplicationRequestJpaRepository.java
package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.ServiceApplicationRequestJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ServiceApplicationRequestJpaRepository
        extends JpaRepository<ServiceApplicationRequestJpaEntity, UUID> {

    // Native query — GIN index lookup inside JSONB personal_info
    @Query(value =
            "SELECT * FROM public.service_application_requests " +
                    "WHERE personal_info ->> 'nationalId' = :nationalId " +
                    "ORDER BY created_at DESC",
            nativeQuery = true)
    List<ServiceApplicationRequestJpaEntity> findByNationalId(
            @Param("nationalId") String nationalId);

    @Query(value =
            "SELECT * FROM public.service_application_requests " +
                    "WHERE personal_info ->> 'tinNumber' = :tinNumber " +
                    "ORDER BY created_at DESC",
            nativeQuery = true)
    List<ServiceApplicationRequestJpaEntity> findByTinNumber(
            @Param("tinNumber") String tinNumber);
    @Query("SELECT e FROM ServiceApplicationRequestJpaEntity e " +
            "WHERE e.paymentReference = :paymentReference " +
            "ORDER BY e.createdAt DESC")
    List<ServiceApplicationRequestJpaEntity> findByPaymentReference(
            @Param("paymentReference") String paymentReference);
}