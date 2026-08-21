// infrastructure/persistence/adapter/ServiceRequestPersistenceMapper.java
package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.domain.model.ServiceRequest;
import com.ethiopiaone.integration.infrastructure.persistence.entity.ServiceRequestJpaEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ServiceRequestPersistenceMapper {
    ServiceRequestJpaEntity toEntity(ServiceRequest domain);
    ServiceRequest toDomain(ServiceRequestJpaEntity entity);
}