package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.domain.model.WfPackageDmn;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.WfPackageDmnJpaEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface WfPackageDmnPersistenceMapper {

    WfPackageDmnJpaEntity toEntity(WfPackageDmn domain);

    WfPackageDmn toDomain(WfPackageDmnJpaEntity entity);
}
