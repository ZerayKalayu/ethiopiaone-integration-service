package com.ethiopiaone.integration.infrastructure.agency;

import com.ethiopiaone.integration.application.port.out.AgencyAdapter;
import com.ethiopiaone.integration.domain.enums.ConnectionStatus;
import com.ethiopiaone.integration.domain.model.ServiceIntegration;
import com.ethiopiaone.integration.domain.model.ServiceRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
public class SimulatedAgencyAdapter implements AgencyAdapter {

    @Override
    public AgencyResponse forward(ServiceRequest request, ServiceIntegration config) {

        log.info("SimulatedAgencyAdapter processing ref={}",
                request.getReferenceNumber());

        // Simulation behavior is now derived from connectionStatus
        ConnectionStatus status = config.getConnectionStatus();

        return switch (status) {

            case SIMULATED, ACTIVE, DEGRADED -> {

                log.info("Simulation APPROVE path for ref={}",
                        request.getReferenceNumber());

                yield new AgencyResponse(
                        true,
                        "SIM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                        Map.of(
                                "integrationId", config.getId().toString(),
                                "decision", "APPROVED",
                                "processedAt", LocalDateTime.now().toString(),
                                "referenceNote", "Simulated approval"
                        ),
                        LocalDateTime.now().plusDays(3),
                        null
                );
            }

            case UNREACHABLE -> {

                log.info("Simulation UNREACHABLE for ref={}",
                        request.getReferenceNumber());

                yield new AgencyResponse(
                        false,
                        null,
                        null,
                        null,
                        "Integration unreachable: " + config.getId()
                );
            }
        };
    }

    @Override
    public boolean testConnection(ServiceIntegration config) {

        log.info("SimulatedAgencyAdapter testConnection integrationId={}",
                config.getId());

        // simple rule: reachable unless explicitly marked
        return config.getConnectionStatus() != ConnectionStatus.UNREACHABLE;
    }
}