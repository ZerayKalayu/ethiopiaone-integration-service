// infrastructure/web/mapper/ServiceIntegrationWebMapper.java
package com.ethiopiaone.integration.infrastructure.web.mapper;

import com.ethiopiaone.integration.application.port.in.integration.CreateServiceIntegrationUseCase;
import com.ethiopiaone.integration.application.port.in.integration.TestIntegrationConnectionUseCase;
import com.ethiopiaone.integration.application.port.in.integration.UpdateServiceIntegrationUseCase;
import com.ethiopiaone.integration.domain.model.ServiceIntegration;
import com.ethiopiaone.integration.infrastructure.web.dto.integration.*;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ServiceIntegrationWebMapper {

    CreateServiceIntegrationUseCase.Command toCreateCommand(
            CreateServiceIntegrationRequest request
    );

    TestIntegrationConnectionUseCase.Command toTestConnectionCommand(
            ServiceIntegrationApiConnectionRequest request
    );

    UpdateServiceIntegrationUseCase.Command toUpdateCommand(
            UpdateServiceIntegrationRequest request
    );

    ServiceIntegrationResponse toResponse(ServiceIntegration domain);

    TestConnectionResponse toTestResponse(
            TestIntegrationConnectionUseCase.Result result
    );

}