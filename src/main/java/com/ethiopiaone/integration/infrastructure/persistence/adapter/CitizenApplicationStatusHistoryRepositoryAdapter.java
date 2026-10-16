package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.application.port.out.CitizenApplicationStatusHistoryRepository;
import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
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

    private final CitizenApplicationRepository applications;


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


    /**
     * Status history does not own the application number, so the reference is
     * resolved through the owning {@link CitizenApplicationRepository} and the
     * history is then read by the application row id that
     * {@code fk_status_history_application} points at.
     *
     * <p>This previously returned {@code List.of()}, which silently emptied the
     * {@code history} array of
     * {@code GET /api/v1/citizen-applications/{applicationNumber}/workflow}
     * even though the rows were being written.
     *
     * @return the history ordered oldest first, or an empty list when the
     * reference is unknown.
     */
    @Override
    public List<CitizenApplicationStatusHistory> findByApplicationNumber(
            String referenceNumber) {

        if (referenceNumber == null || referenceNumber.isBlank()) {
            return List.of();
        }

        UUID citizenApplicationId = applications
                .findByApplicationNumber(referenceNumber)
                .map(CitizenApplication::getId)
                .orElse(null);

        if (citizenApplicationId == null) {
            return List.of();
        }

        return findByCitizenApplicationId(citizenApplicationId);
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