// infrastructure/web/mapper/ServiceRequestWebMapper.java
package com.ethiopiaone.integration.infrastructure.web.mapper;

import com.ethiopiaone.integration.domain.model.ServiceRequest;
import com.ethiopiaone.integration.infrastructure.web.dto.agency.AgencyRequestDetailResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.agency.AgencyRequestSummaryResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.request.ServiceRequestResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.request.ServiceRequestSummaryResponse;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ServiceRequestWebMapper {

    ServiceRequestResponse toResponse(ServiceRequest domain);

    ServiceRequestSummaryResponse toSummaryResponse(ServiceRequest domain);

    AgencyRequestDetailResponse toAgencyDetailResponse(ServiceRequest domain);

    AgencyRequestSummaryResponse toAgencySummaryResponse(ServiceRequest domain);
}