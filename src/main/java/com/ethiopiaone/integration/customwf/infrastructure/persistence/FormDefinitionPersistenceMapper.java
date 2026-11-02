package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.FormDefinitionJpaEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface FormDefinitionPersistenceMapper {

    /** {@code fields} is NOT NULL in the DB, so an absent map becomes empty. */
    @Mapping(target = "fields", defaultExpression = "java(java.util.Map.of())")
    @Mapping(target = "variableMapping", defaultExpression = "java(java.util.Map.of())")
    @Mapping(target = "createdAt", defaultExpression = "java(java.time.LocalDateTime.now())")
    @Mapping(target = "updatedAt", defaultExpression = "java(java.time.LocalDateTime.now())")
    FormDefinitionJpaEntity toEntity(FormDefinition domain);

    /**
     * {@code fieldOrder} is a plain component of both sides (V104 column), so
     * MapStruct maps it directly; {@code null} means "keep the JSON
     * {@code properties} insertion order".
     */
    FormDefinition toDomain(FormDefinitionJpaEntity entity);
}
