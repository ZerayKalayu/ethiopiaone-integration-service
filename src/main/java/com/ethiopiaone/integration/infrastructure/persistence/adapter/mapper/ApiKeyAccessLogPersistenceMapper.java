package com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper;

// infrastructure/persistence/adapter/ApiKeyAccessLogPersistenceMapper.java

import com.ethiopiaone.integration.domain.model.ApiKeyAccessLog;
import com.ethiopiaone.integration.infrastructure.persistence.entity.ApiKeyAccessLogJpaEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ApiKeyAccessLogPersistenceMapper {
    ApiKeyAccessLogJpaEntity toEntity(ApiKeyAccessLog domain);
    ApiKeyAccessLog toDomain(ApiKeyAccessLogJpaEntity entity);
}
