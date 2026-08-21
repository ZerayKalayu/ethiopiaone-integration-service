// infrastructure/web/mapper/CitizenProfileWebMapper.java
package com.ethiopiaone.integration.infrastructure.web.mapper;

import com.ethiopiaone.integration.domain.model.CitizenProfile;
import com.ethiopiaone.integration.infrastructure.web.dto.citizen.CitizenProfileResponse;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface CitizenProfileWebMapper {
    CitizenProfileResponse toResponse(CitizenProfile domain);
}