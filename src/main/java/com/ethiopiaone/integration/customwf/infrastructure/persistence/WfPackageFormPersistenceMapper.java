package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.domain.model.WfPackageForm;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.WfPackageFormJpaEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface WfPackageFormPersistenceMapper {

    WfPackageFormJpaEntity toEntity(WfPackageForm domain);

    WfPackageForm toDomain(WfPackageFormJpaEntity entity);
}
