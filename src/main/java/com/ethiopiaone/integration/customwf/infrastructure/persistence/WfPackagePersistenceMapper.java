package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.domain.model.WfPackage;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.WfPackageJpaEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface WfPackagePersistenceMapper {

    /** The DB stamps are defaults; an absent timestamp is filled in on write. */
    @Mapping(target = "createdAt", defaultExpression = "java(java.time.LocalDateTime.now())")
    @Mapping(target = "updatedAt", defaultExpression = "java(java.time.LocalDateTime.now())")
    WfPackageJpaEntity toEntity(WfPackage domain);

    WfPackage toDomain(WfPackageJpaEntity entity);
}
