package com.ethiopiaone.apigateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    private final KeycloakReactiveRoleConverter keycloakReactiveRoleConverter;

    public SecurityConfig(KeycloakReactiveRoleConverter keycloakReactiveRoleConverter) {
        this.keycloakReactiveRoleConverter = keycloakReactiveRoleConverter;
    }

    // ── Bean 1: security rules ──────────────────────────────────────────
    // Pass-through gateway. The integration service enforces its OWN auth
    // (JwtTokenService) per request. Routing only — do NOT validate Keycloak
    // JWT here, otherwise `Authorize`/`WorkflowTask` etc. 401 on our app's tokens.
    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .authorizeExchange(exchanges -> exchanges
                        .anyExchange().permitAll()
                )
                .build();
    }

    // ── Bean 2: pass through / no auth (removed Keycloak JWT enforcement) ──

}





/*
package com.ethiopiaone.apigateway.config;  // ← fix package too

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.Map;
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {

        JwtAuthenticationConverter jwtConverter = new JwtAuthenticationConverter();
        jwtConverter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Map<String, Object> resourceAccess = jwt.getClaimAsMap("resource_access");
            if (resourceAccess == null) return List.of();
            Object clientData = resourceAccess.get("swagger-client");
            if (!(clientData instanceof Map<?, ?> clientMap)) return List.of();
            Object rolesObj = clientMap.get("roles");
            if (!(rolesObj instanceof Collection<?> roles)) return List.of();
            return roles.stream()
                .filter(r -> r instanceof String)
                .map(r -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + r))
                .toList();
        });

        var reactiveConverter = new ReactiveJwtAuthenticationConverterAdapter(jwtConverter);

        return http
            .csrf(ServerHttpSecurity.CsrfSpec::disable)
            .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
            .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
            .authorizeExchange(exchanges -> exchanges
                .pathMatchers("/swagger-ui/**", "/v3/api-docs/**", "/actuator/**").permitAll()
                //.pathMatchers("/api/v1/**").hasAuthority("ROLE_USER")
                //.pathMatchers("/api/v1/**").authenticated()
                .anyExchange().authenticated()
            )
            .oauth2ResourceServer(oauth2 ->
                oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(reactiveConverter))
            )
            .build();
    }
    // ← NO other methods
}*/
