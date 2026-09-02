package com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper;

import com.ethiopiaone.integration.domain.model.TaskNote;
import com.ethiopiaone.integration.infrastructure.persistence.entity.TaskNoteEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface TaskNotePersistenceMapper {

    TaskNoteEntity toEntity(TaskNote domain);

    TaskNote toDomain(TaskNoteEntity entity);
}
