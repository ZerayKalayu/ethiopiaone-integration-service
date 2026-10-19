// infrastructure/persistence/adapter/CitizenApplicationRepositoryAdapter.java
package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.common.pagination.PageRequest;
import com.ethiopiaone.integration.application.common.pagination.PageResult;
import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper.CitizenApplicationPersistenceMapper;
import com.ethiopiaone.integration.infrastructure.persistence.repository.CitizenApplicationJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class CitizenApplicationRepositoryAdapter
        implements CitizenApplicationRepository {

    private final CitizenApplicationJpaRepository jpaRepository;
    private final CitizenApplicationPersistenceMapper mapper;

    @Override
    public CitizenApplication save(CitizenApplication application) {
        return mapper.toDomain(
                jpaRepository.save(mapper.toEntity(application))
        );
    }

    @Override
    public Optional<CitizenApplication> findById(UUID internalId) {

        return jpaRepository.findById(internalId)
                .map(mapper::toDomain);
    }

    @Override
    public Optional<CitizenApplication> findByApplicationId(UUID applicationId) {
        return jpaRepository.findByApplicationId(applicationId)
                .map(mapper::toDomain);
    }

    @Override
    public Optional<CitizenApplication> findByApplicationNumber(
            String applicationNumber) {
        return jpaRepository.findByApplicationNumber(applicationNumber)
                .map(mapper::toDomain);
    }

    @Override
    public List<CitizenApplication> findByApplicationNumberIn(
            List<String> applicationNumbers) {
        return jpaRepository.findByApplicationNumberIn(applicationNumbers)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<CitizenApplication> findByServiceId(UUID serviceId) {
        return jpaRepository.findByServiceId(serviceId)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<CitizenApplication> findByApplicantEmail(String email) {
        return jpaRepository.findByEmail(email)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<CitizenApplication> findByApplicantPhone(String phoneNumber) {
        return jpaRepository.findByPhoneNumber(phoneNumber)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<CitizenApplication> findByApplicationStatus(
            ApplicationStatus status) {
        return jpaRepository.findByApplicationStatus(status)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public PageResult<CitizenApplication> findAll(PageRequest request) {

        Pageable pageable =
                org.springframework.data.domain.PageRequest.of(
                        request.page(),
                        request.size(),
                        org.springframework.data.domain.Sort
                                .by("submittedAt")
                                .descending()
                );

        return mapper.toPageResult(
                jpaRepository.findAll(pageable)
        );
    }

    @Override
    public PageResult<CitizenApplication> findAllBySubmittedBy(
            String submittedBy, PageRequest request) {

        Pageable pageable =
                org.springframework.data.domain.PageRequest.of(
                        request.page(),
                        request.size(),
                        org.springframework.data.domain.Sort
                                .by("submittedAt")
                                .descending()
                );

        return mapper.toPageResult(
                jpaRepository.findBySubmittedBy(submittedBy, pageable)
        );
    }

    public Page<CitizenApplication> findAll(Pageable pageable) {

        return jpaRepository
                .findAll(pageable)
                .map(mapper::toDomain);
    }


    @Override
    public void delete(CitizenApplication citizenApplication) {
        jpaRepository.delete(
                mapper.toEntity(citizenApplication)
        );
    }
}