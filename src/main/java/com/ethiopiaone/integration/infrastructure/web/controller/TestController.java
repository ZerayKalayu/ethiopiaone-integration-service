package com.ethiopiaone.integration.infrastructure.web.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
@RestController
@RequestMapping("/api")
@Slf4j
public class TestController {

    @Value("${INTEGRATION_SERVICE_API_KEY:dev-test-key}")
    private String expectedApiKey;

    @GetMapping("/test")
    public ResponseEntity<String> test(
            @RequestHeader(value = "X-Api-Key", required = false) String apiKey) {

        log.info("Received X-Api-Key = {}", apiKey);

        if (apiKey == null || !expectedApiKey.equals(apiKey)) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body("Invalid API Key");
        }

        return ResponseEntity.ok("Integration Service Working - Client Authenticated");
    }
}
