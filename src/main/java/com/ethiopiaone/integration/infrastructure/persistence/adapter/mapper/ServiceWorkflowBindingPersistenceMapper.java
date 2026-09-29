package com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper;

import com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding;
import com.ethiopiaone.integration.infrastructure.persistence.entity.ServiceWorkflowBindingJpaEntity;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class ServiceWorkflowBindingPersistenceMapper {

    public ServiceWorkflowBindingJpaEntity toEntity(ServiceWorkflowBinding domain) {
        return ServiceWorkflowBindingJpaEntity.builder()
                .id(domain.getId() != null ? domain.getId() : UUID.randomUUID())
                .serviceId(domain.getServiceId())
                .serviceName(domain.getServiceName())
                .serviceCategory(domain.getServiceCategory())
                .bpmnProcessId(domain.getBpmnProcessId())
                .processDefinitionKey(domain.getProcessDefinitionKey())
                .active(domain.isActive())
                .lifecycleStatus(domain.getLifecycleStatus() != null ? domain.getLifecycleStatus() : "ACTIVE")
                .packageId(domain.getPackageId())
                .serviceType(domain.getServiceType())
                .createdAt(domain.getCreatedAt())
                .updatedAt(domain.getUpdatedAt())
                .build();
    }

    public ServiceWorkflowBinding toDomain(ServiceWorkflowBindingJpaEntity entity) {
        return ServiceWorkflowBinding.builder()
                .id(entity.getId())
                .serviceId(entity.getServiceId())
                .serviceName(entity.getServiceName())
                .serviceCategory(entity.getServiceCategory())
                .bpmnProcessId(entity.getBpmnProcessId())
                .processDefinitionKey(entity.getProcessDefinitionKey())
                .active(entity.isActive())
                .lifecycleStatus(entity.getLifecycleStatus())
                .packageId(entity.getPackageId())
                .serviceType(entity.getServiceType())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
