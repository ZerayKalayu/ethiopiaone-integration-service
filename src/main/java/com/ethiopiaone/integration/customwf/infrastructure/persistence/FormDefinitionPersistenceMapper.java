package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.FormDefinitionJpaEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface FormDefinitionPersistenceMapper {

    /** {@code fields} is NOT NULL in the DB, so an absent list becomes empty. */
    @Mapping(target = "fields", defaultExpression = "java(java.util.List.of())")
    @Mapping(target = "variableMapping", defaultExpression = "java(java.util.Map.of())")
    @Mapping(target = "createdAt", defaultExpression = "java(java.time.LocalDateTime.now())")
    @Mapping(target = "updatedAt", defaultExpression = "java(java.time.LocalDateTime.now())")
    FormDefinitionJpaEntity toEntity(FormDefinition domain);

    FormDefinition toDomain(FormDefinitionJpaEntity entity);
}
