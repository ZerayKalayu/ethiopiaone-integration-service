package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.infrastructure.persistence.entity.CitizenApplicationStatusHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CitizenApplicationStatusHistoryJpaRepository
        extends JpaRepository<CitizenApplicationStatusHistoryEntity, UUID> {


    List<CitizenApplicationStatusHistoryEntity>
    findByCitizenApplicationIdOrderByStatusDateTimeAsc(
            UUID citizenApplicationId
    );


    List<CitizenApplicationStatusHistoryEntity>
    findByApplicationStatusOrderByStatusDateTimeAsc(
            ApplicationStatus status
    );


    Optional<CitizenApplicationStatusHistoryEntity>
    findTopByCitizenApplicationIdOrderByStatusDateTimeDesc(
            UUID citizenApplicationId
    );
}