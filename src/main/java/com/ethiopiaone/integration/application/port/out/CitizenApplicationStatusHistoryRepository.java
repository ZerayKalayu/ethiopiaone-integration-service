package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.model.CitizenApplicationStatusHistory;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CitizenApplicationStatusHistoryRepository {

    CitizenApplicationStatusHistory save(
            CitizenApplicationStatusHistory history);

    List<CitizenApplicationStatusHistory> findByCitizenApplicationId(
            UUID citizenApplicationId);

    List<CitizenApplicationStatusHistory> findByApplicationNumber(
            String referenceNumber);

    List<CitizenApplicationStatusHistory> findByApplicationStatus(
            ApplicationStatus status);

    Optional<CitizenApplicationStatusHistory> findLatestByCitizenApplicationId(
            UUID citizenApplicationId);

}