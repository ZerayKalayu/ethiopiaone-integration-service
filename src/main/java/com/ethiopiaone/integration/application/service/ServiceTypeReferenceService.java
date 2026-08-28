package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.infrastructure.persistence.entity.ServiceTypeReferenceJpaEntity;
import com.ethiopiaone.integration.infrastructure.persistence.repository.ServiceTypeReferenceJpaRepository;
import com.ethiopiaone.integration.infrastructure.web.dto.service.ServiceTypeGroupResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.service.ServiceTypeReferenceResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Read-only catalogue of the service types offered under each service
 * category. Consumers (the Angular submit form) use this to render the
 * service-type picker. Backed by the service_type_reference table.
 */
@Service
@RequiredArgsConstructor
public class ServiceTypeReferenceService {

    private final ServiceTypeReferenceJpaRepository repository;

    @Transactional(readOnly = true)
    public List<ServiceTypeReferenceResponse> listByCategory(String serviceCategory) {
        return repository
                .findByServiceCategoryAndEnabledTrueOrderBySortOrderAsc(serviceCategory)
                .stream()
                .map(ServiceTypeReferenceService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ServiceTypeGroupResponse> listGrouped() {
        Map<String, List<ServiceTypeReferenceJpaEntity>> byCategory = repository
                .findByEnabledTrueOrderByServiceCategoryAscSortOrderAsc()
                .stream()
                .collect(Collectors.groupingBy(ServiceTypeReferenceJpaEntity::getServiceCategory));

        return byCategory.entrySet().stream()
                .map(e -> new ServiceTypeGroupResponse(
                        e.getKey(),
                        e.getValue().stream()
                                .map(ServiceTypeReferenceService::toResponse)
                                .toList()))
                .toList();
    }

    private static ServiceTypeReferenceResponse toResponse(
            ServiceTypeReferenceJpaEntity e) {
        return new ServiceTypeReferenceResponse(
                e.getServiceCategory(),
                e.getServiceType(),
                e.getLabel(),
                e.getSortOrder());
    }
}
