package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.infrastructure.web.dto.citizenapp.ApplicationStatusCallback;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ApplicationCallbackService {

    private final WebClient webClient;


    public void sendCallback(
            String callbackUrl,
            UUID applicationId,
            String referenceNumber,
            ApplicationStatus status,
            String reviewComment
    ) {


        String message = switch (status) {

            case APPROVED ->
                    "Application approved successfully. Processed by Zeray's EthiopiaOne Integration Service.";

            case REJECTED ->
                    "Application rejected. Processed by Zeray's EthiopiaOne Integration Service.";

            default ->
                    "Application applicationStatus updated";
        };


        ApplicationStatusCallback payload =
                new ApplicationStatusCallback(
                        applicationId,
                        referenceNumber,
                        status.name(),
                        reviewComment,
                        message,
                        Instant.now()
                );


        log.info("Sending callback to URL: {}", callbackUrl);
        log.info("Callback payload: {}", payload);


        webClient.post()
                .uri(callbackUrl)
                .bodyValue(payload)
                .exchangeToMono(response -> {


                    if (response.statusCode().is2xxSuccessful()) {

                        return response.bodyToMono(String.class)
                                .defaultIfEmpty("")
                                .doOnNext(body ->
                                        log.info(
                                                "Callback succeeded: {}",
                                                body
                                        )
                                );
                    }


                    return response.bodyToMono(String.class)
                            .defaultIfEmpty("")
                            .flatMap(body -> {

                                log.error(
                                        "Callback failed. Status={}, Body={}",
                                        response.statusCode(),
                                        body
                                );

                                return response.createException()
                                        .flatMap(Mono::error);
                            });

                })
                .subscribe();

    }
}