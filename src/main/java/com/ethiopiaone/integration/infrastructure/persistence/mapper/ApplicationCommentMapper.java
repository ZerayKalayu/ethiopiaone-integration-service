package com.ethiopiaone.integration.infrastructure.persistence.mapper;

import com.ethiopiaone.integration.domain.model.ApplicationComment;
import com.ethiopiaone.integration.infrastructure.persistence.entity.ApplicationCommentEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ApplicationCommentMapper {
    ApplicationComment toDomain(ApplicationCommentEntity entity);
    ApplicationCommentEntity toEntity(ApplicationComment domain);
}
