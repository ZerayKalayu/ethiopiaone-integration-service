package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.domain.model.WfTaskRoleOverride;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.WfTaskRoleOverrideJpaEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface WfTaskRoleOverridePersistenceMapper {

    @Mapping(target = "createdAt", defaultExpression = "java(java.time.LocalDateTime.now())")
    WfTaskRoleOverrideJpaEntity toEntity(WfTaskRoleOverride domain);

    WfTaskRoleOverride toDomain(WfTaskRoleOverrideJpaEntity entity);
}
