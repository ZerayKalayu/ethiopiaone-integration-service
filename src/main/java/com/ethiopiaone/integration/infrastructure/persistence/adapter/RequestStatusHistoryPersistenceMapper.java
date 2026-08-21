// infrastructure/persistence/adapter/RequestStatusHistoryPersistenceMapper.java
package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.domain.model.RequestStatusHistory;
import com.ethiopiaone.integration.infrastructure.persistence.entity.RequestStatusHistoryJpaEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface RequestStatusHistoryPersistenceMapper {
    RequestStatusHistoryJpaEntity toEntity(RequestStatusHistory domain);
    RequestStatusHistory toDomain(RequestStatusHistoryJpaEntity entity);
}