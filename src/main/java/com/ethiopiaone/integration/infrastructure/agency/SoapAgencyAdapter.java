package com.ethiopiaone.integration.infrastructure.agency;

import com.ethiopiaone.integration.application.port.out.AgencyAdapter;
import com.ethiopiaone.integration.domain.model.ServiceIntegration;
import com.ethiopiaone.integration.domain.model.ServiceRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class SoapAgencyAdapter implements AgencyAdapter {

    @Override
    public AgencyResponse forward(ServiceRequest request, ServiceIntegration config) {

        // ---------------------------------------------------------
        // Stub implementation (SOAP not yet wired)
        // ---------------------------------------------------------
        log.warn("SoapAgencyAdapter is a stub — integrationId={} ref={}",
                config.getId(),
                request.getReferenceNumber());

        return new AgencyResponse(
                false,
                null,
                null,
                null,
                "SOAP adapter not yet implemented for integrationId: "
                        + config.getId()
        );
    }

    @Override
    public boolean testConnection(ServiceIntegration config) {

        log.warn("SoapAgencyAdapter testConnection stub for integrationId={}",
                config.getId());

        // Stub always false until real WSDL integration is added
        return false;
    }
}