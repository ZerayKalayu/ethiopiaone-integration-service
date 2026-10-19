// application/port/out/CitizenApplicationRepository.java
package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.application.common.pagination.PageRequest;
import com.ethiopiaone.integration.application.common.pagination.PageResult;
import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.model.CitizenApplication;


import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CitizenApplicationRepository {

    CitizenApplication save(CitizenApplication application);
    Optional<CitizenApplication> findById(
            UUID internalId
    );
    Optional<CitizenApplication> findByApplicationId(UUID applicationId);
    Optional<CitizenApplication> findByApplicationNumber(String applicationNumber);

    List<CitizenApplication> findByApplicationNumberIn(List<String> applicationNumbers);

    List<CitizenApplication> findByServiceId(UUID serviceId);

    List<CitizenApplication> findByApplicantEmail(String email);

    List<CitizenApplication> findByApplicantPhone(String phoneNumber);

    List<CitizenApplication> findByApplicationStatus(ApplicationStatus status);

    PageResult<CitizenApplication> findAll(PageRequest pageRequest);

    /** Citizen-scoped list: only the applications submitted by {@code submittedBy}. */
    PageResult<CitizenApplication> findAllBySubmittedBy(
            String submittedBy, PageRequest pageRequest);
    //Page<CitizenApplication> findAll(Pageable pageable);
    void delete(CitizenApplication citizenApplication);
}