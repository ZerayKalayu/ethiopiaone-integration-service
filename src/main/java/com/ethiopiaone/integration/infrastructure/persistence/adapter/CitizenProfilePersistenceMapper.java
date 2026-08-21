// infrastructure/persistence/adapter/CitizenProfilePersistenceMapper.java
package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.domain.model.CitizenProfile;
import com.ethiopiaone.integration.infrastructure.persistence.entity.CitizenProfileJpaEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface CitizenProfilePersistenceMapper {
    CitizenProfileJpaEntity toEntity(CitizenProfile domain);
    CitizenProfile toDomain(CitizenProfileJpaEntity entity);
}