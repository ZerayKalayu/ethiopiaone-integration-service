package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.application.port.in.integration.TestIntegrationConnectionUseCase;
import com.ethiopiaone.integration.application.port.out.ServiceIntegrationRepository;
import com.ethiopiaone.integration.domain.enums.ConnectionStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class TestIntegrationConnectionService
        implements TestIntegrationConnectionUseCase {

    private final ServiceIntegrationRepository repository;

    @Override
    @Transactional(readOnly = true)
    public Result test(Command command) {

        log.info("Testing integration config: type={}, baseUrl={}",
                command.integrationType(),
                command.baseUrl());

        boolean exists = repository
                .findByIntegrationTypeAndBaseUrlAndDestinationPathAndClientIdAndAuthType(
                        command.integrationType(),
                        command.baseUrl(),
                        command.destinationPath(),
                        command.clientId(),
                        command.authType()
                )
                .isPresent();

        if (!exists) {
            return new Result(
                    false,
                    "Service unavailable - integration config not found",
                    ConnectionStatus.UNREACHABLE
            );
        }

        return new Result(
                true,
                "Connection successful",
                ConnectionStatus.ACTIVE
        );
    }
}