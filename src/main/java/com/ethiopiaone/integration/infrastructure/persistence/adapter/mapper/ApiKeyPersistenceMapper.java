// infrastructure/persistence/adapter/ApiKeyPersistenceMapper.java
package com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper;

import com.ethiopiaone.integration.domain.model.ApiKey;
import com.ethiopiaone.integration.infrastructure.persistence.entity.ApiKeyJpaEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ApiKeyPersistenceMapper {
    ApiKeyJpaEntity toEntity(ApiKey domain);
    ApiKey toDomain(ApiKeyJpaEntity entity);
}