package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.FormDefinitionJpaEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;
import java.util.stream.Collectors;

@Mapper(componentModel = "spring")
public interface FormDefinitionPersistenceMapper {

    /** {@code fields} is NOT NULL in the DB, so an absent map becomes empty. */
    @Mapping(target = "fields", defaultExpression = "java(java.util.Map.of())")
    @Mapping(target = "variableMapping", defaultExpression = "java(java.util.Map.of())")
    @Mapping(target = "createdAt", defaultExpression = "java(java.time.LocalDateTime.now())")
    @Mapping(target = "updatedAt", defaultExpression = "java(java.time.LocalDateTime.now())")
    @Mapping(target = "fieldOrder", source = "fieldOrder")
    FormDefinitionJpaEntity toEntity(FormDefinition domain);

    /**
     * Extract field key order from the stored schema {@code properties},
     * or from the {@code fieldOrder} column if present.
     */
    default List<String> extractFieldOrder(FormDefinitionJpaEntity entity) {
        if (entity.getFieldOrder() != null && !entity.getFieldOrder().isEmpty()) {
            return entity.getFieldOrder();
        }
        // Fallback: derive order from the properties Map key set
        return null;
    }

    default List<String> extractFieldOrderFromSchema(FormDefinition domain) {
        if (domain.getFields() != null && domain.getFields().containsKey("properties")) {
            Object props = domain.getFields().get("properties");
            if (props instanceof Map<?, ?> map) {
                return new java.util.ArrayList<>(map.keySet());
            }
        }
        return null;
    }

    default List<String> extractFieldOrder(FormDefinition domain) {
        // Prefer explicit fieldOrder, then fall back to schema properties key order
        if (domain.getFieldOrder() != null && !domain.getFieldOrder().isEmpty()) {
            return domain.getFieldOrder();
        }
        return extractFieldOrderFromSchema(domain);
    }

    FormDefinition toDomain(FormDefinitionJpaEntity entity);
}
