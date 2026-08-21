// infrastructure/agency/AgencyAdapterConfig.java
package com.ethiopiaone.integration.infrastructure.agency;

import com.ethiopiaone.integration.application.port.out.AgencyAdapter;
import com.ethiopiaone.integration.domain.model.ServiceIntegration;
import com.ethiopiaone.integration.domain.model.ServiceRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Exposes a single AgencyAdapter bean that delegates to the correct
 * implementation at runtime via AgencyAdapterFactory.
 *
 * ForwardRequestService and ServiceIntegrationService inject this bean.
 * The factory resolves the concrete adapter per ServiceIntegration config.
 */
@Configuration
@RequiredArgsConstructor
public class AgencyAdapterConfig {

    private final AgencyAdapterFactory factory;

    @Bean
    public AgencyAdapter agencyAdapter() {
        return new AgencyAdapter() {

            @Override
            public AgencyResponse forward(ServiceRequest request,
                                          ServiceIntegration config) {
                return factory.resolve(config).forward(request, config);
            }

            @Override
            public boolean testConnection(ServiceIntegration config) {
                return factory.resolve(config).testConnection(config);
            }
        };
    }
}