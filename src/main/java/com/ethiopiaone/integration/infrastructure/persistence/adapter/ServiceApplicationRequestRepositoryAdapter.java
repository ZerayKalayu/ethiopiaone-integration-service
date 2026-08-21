// infrastructure/persistence/adapter/ServiceApplicationRequestRepositoryAdapter.java
package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.ServiceApplicationRequestRepository;
import com.ethiopiaone.integration.domain.model.ServiceApplicationRequest;
import com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper.ServiceApplicationRequestPersistenceMapper;
import com.ethiopiaone.integration.infrastructure.persistence.repository.ServiceApplicationRequestJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class ServiceApplicationRequestRepositoryAdapter
        implements ServiceApplicationRequestRepository {

    private final ServiceApplicationRequestJpaRepository jpaRepository;
    private final ServiceApplicationRequestPersistenceMapper mapper;

    @Override
    public ServiceApplicationRequest save(ServiceApplicationRequest request) {
        return mapper.toDomain(
                jpaRepository.save(mapper.toEntity(request))
        );
    }

    @Override
    public List<ServiceApplicationRequest> findByNationalId(String nationalId) {
        return jpaRepository.findByNationalId(nationalId)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<ServiceApplicationRequest> findByTinNumber(String tinNumber) {
        return jpaRepository.findByTinNumber(tinNumber)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<ServiceApplicationRequest> findByPaymentReference(
            String paymentReference) {
        return jpaRepository.findByPaymentReference(paymentReference)
                .stream().map(mapper::toDomain).toList();
    }
}