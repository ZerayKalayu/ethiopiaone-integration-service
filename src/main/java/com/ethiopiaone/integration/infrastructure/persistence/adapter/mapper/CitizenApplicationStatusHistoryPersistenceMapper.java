package com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper;

import com.ethiopiaone.integration.domain.model.CitizenApplicationStatusHistory;
import com.ethiopiaone.integration.infrastructure.persistence.entity.CitizenApplicationStatusHistoryEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface CitizenApplicationStatusHistoryPersistenceMapper {

    CitizenApplicationStatusHistoryEntity toEntity(
            CitizenApplicationStatusHistory domain);

    CitizenApplicationStatusHistory toDomain(
            CitizenApplicationStatusHistoryEntity entity);
}