// infrastructure/persistence/adapter/ServiceIntegrationPersistenceMapper.java
package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.domain.model.ServiceIntegration;
import com.ethiopiaone.integration.infrastructure.persistence.entity.ServiceIntegrationJpaEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ServiceIntegrationPersistenceMapper {
    ServiceIntegrationJpaEntity toEntity(ServiceIntegration domain);
    ServiceIntegration toDomain(ServiceIntegrationJpaEntity entity);
}