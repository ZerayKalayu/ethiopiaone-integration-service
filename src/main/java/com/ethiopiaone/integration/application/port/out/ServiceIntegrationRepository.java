package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.enums.AuthenticationType;
import com.ethiopiaone.integration.domain.enums.IntegrationType;
import com.ethiopiaone.integration.domain.model.ServiceIntegration;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ServiceIntegrationRepository {

    ServiceIntegration save(ServiceIntegration integration);

    Optional<ServiceIntegration> findById(UUID id);

    List<ServiceIntegration> findAll();

    List<ServiceIntegration> findByEnabled(boolean enabled);

    Optional<ServiceIntegration> findByIntegrationTypeAndBaseUrlAndDestinationPathAndClientIdAndAuthType(
            IntegrationType integrationType,
            String baseUrl,
            String destinationPath,
            String clientId,
            AuthenticationType authType
    );

    void deleteById(UUID id);

    boolean existsById(UUID id);
}