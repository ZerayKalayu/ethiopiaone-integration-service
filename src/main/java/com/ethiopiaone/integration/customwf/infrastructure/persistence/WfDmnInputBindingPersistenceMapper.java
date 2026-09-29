package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.domain.model.WfDmnInputBinding;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.WfDmnInputBindingJpaEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface WfDmnInputBindingPersistenceMapper {

    WfDmnInputBindingJpaEntity toEntity(WfDmnInputBinding domain);

    WfDmnInputBinding toDomain(WfDmnInputBindingJpaEntity entity);
}
