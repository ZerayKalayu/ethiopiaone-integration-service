package com.ethiopiaone.integration.infrastructure.agency;

import com.ethiopiaone.integration.application.port.out.AgencyAdapter;
import com.ethiopiaone.integration.domain.enums.ConnectionStatus;
import com.ethiopiaone.integration.domain.enums.IntegrationType;
import com.ethiopiaone.integration.domain.model.ServiceIntegration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class AgencyAdapterFactory {

    private final SimulatedAgencyAdapter simulatedAdapter;
    private final RestAgencyAdapter restAdapter;
    private final SoapAgencyAdapter soapAdapter;

    public AgencyAdapter resolve(ServiceIntegration integration) {

        // ---------------------------------------------------------
        // 1. SIMULATION OVERRIDE (highest priority)
        // ---------------------------------------------------------
        if (integration.getConnectionStatus() == ConnectionStatus.SIMULATED) {

            log.debug("Resolved SimulatedAgencyAdapter for integrationId={}",
                    integration.getId());

            return simulatedAdapter;
        }

        // ---------------------------------------------------------
        // 2. TYPE-BASED ROUTING
        // ---------------------------------------------------------
        IntegrationType type = integration.getIntegrationType();

        if (type == null) {
            log.warn("IntegrationType is null for integrationId={}, falling back to simulated",
                    integration.getId());
            return simulatedAdapter;
        }

        return switch (type) {

            case REST_API -> {
                log.debug("Resolved RestAgencyAdapter for integrationId={}",
                        integration.getId());
                yield restAdapter;
            }

            case SOAP -> {
                log.debug("Resolved SoapAgencyAdapter for integrationId={}",
                        integration.getId());
                yield soapAdapter;
            }

            case MANUAL -> {
                log.debug("Resolved SimulatedAgencyAdapter (MANUAL) for integrationId={}",
                        integration.getId());
                yield simulatedAdapter;
            }

            case SFTP, DATABASE -> {
                log.warn("Unsupported integration type={} for integrationId={}, using simulated",
                        type, integration.getId());
                yield simulatedAdapter;
            }
        };
    }
}