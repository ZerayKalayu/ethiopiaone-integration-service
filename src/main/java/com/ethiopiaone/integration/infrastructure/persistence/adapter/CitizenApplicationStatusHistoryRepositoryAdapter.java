package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationStatusHistoryRepository;
import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.model.CitizenApplicationStatusHistory;
import com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper.CitizenApplicationStatusHistoryPersistenceMapper;
import com.ethiopiaone.integration.infrastructure.persistence.repository.CitizenApplicationStatusHistoryJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class CitizenApplicationStatusHistoryRepositoryAdapter
        implements CitizenApplicationStatusHistoryRepository {

    private final CitizenApplicationStatusHistoryJpaRepository jpaRepository;

    private final CitizenApplicationStatusHistoryPersistenceMapper mapper;


    @Override
    public CitizenApplicationStatusHistory save(
            CitizenApplicationStatusHistory history) {

        return mapper.toDomain(
                jpaRepository.save(
                        mapper.toEntity(history)
                )
        );
    }


    @Override
    public List<CitizenApplicationStatusHistory> findByCitizenApplicationId(
            UUID citizenApplicationId) {

        return jpaRepository
                .findByCitizenApplicationIdOrderByStatusDateTimeAsc(citizenApplicationId)
                .stream()
                .map(mapper::toDomain)
                .toList();
    }


    @Override
    public List<CitizenApplicationStatusHistory> findByApplicationNumber(
            String referenceNumber) {

        // Status history does not own applicationNumber.
        // Query through CitizenApplicationRepository instead.
        return List.of();
    }


    @Override
    public List<CitizenApplicationStatusHistory> findByApplicationStatus(
            ApplicationStatus status) {

        return jpaRepository
                .findByApplicationStatusOrderByStatusDateTimeAsc(status)
                .stream()
                .map(mapper::toDomain)
                .toList();
    }


    @Override
    public Optional<CitizenApplicationStatusHistory> findLatestByCitizenApplicationId(
            UUID citizenApplicationId) {

        return jpaRepository
                .findTopByCitizenApplicationIdOrderByStatusDateTimeDesc(citizenApplicationId)
                .map(mapper::toDomain);
    }
}