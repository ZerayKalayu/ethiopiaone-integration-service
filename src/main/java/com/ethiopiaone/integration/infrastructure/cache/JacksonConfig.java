package com.ethiopiaone.integration.infrastructure.cache;

// infrastructure/web/config/JacksonConfig.java

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration
public class JacksonConfig {

    /**
     * Primary ObjectMapper used by Spring MVC for ALL @RequestBody /
     * @ResponseBody (de)serialization. Explicitly has NO polymorphic
     * type info activated — plain, predictable JSON binding for DTOs
     * like SubmitServiceApplicationRequest, ServiceDetailsDto, etc.
     */
    @Bean
    @Primary
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return mapper;
    }
}
