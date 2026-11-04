package com.ethiopiaone.integration.infrastructure.persistence.mapper;

import com.ethiopiaone.integration.domain.model.InfoRequest;
import com.ethiopiaone.integration.domain.model.InfoRequestItem;
import com.ethiopiaone.integration.infrastructure.persistence.entity.InfoRequestEntity;
import com.ethiopiaone.integration.infrastructure.persistence.entity.InfoRequestItemEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface InfoRequestMapper {
    InfoRequest toDomain(InfoRequestEntity entity);
    InfoRequestEntity toEntity(InfoRequest domain);
    InfoRequestItem toDomain(InfoRequestItemEntity entity);
    InfoRequestItemEntity toEntity(InfoRequestItem domain);
}
