package com.ethiopiaone.integration.infrastructure.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/v1/auth/login").permitAll()
                        .requestMatchers(
                                "/actuator/health",
                                "/actuator/info"
                        ).permitAll()
                        .requestMatchers(
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**"
                        ).permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // The Workflow Modeler is a desktop-style tool with no login
                        // screen, so the custom (Camunda-free) engine API it talks to
                        // is intentionally open. Everything else stays JWT-protected.
                        .requestMatchers("/api/v1/custom-workflows/**").permitAll()
                        // Publishing a form or a package from the modeler needs the same
                        // open treatment: the modeler has no way to obtain a token, so a
                        // SUPER_ADMIN gate here could never be passed from that tool.
                        // The companion `@PreAuthorize` annotations on
                        // FormDefinitionController and WfPackageController were removed
                        // for the same reason - URL-level permitAll alone would leave
                        // them rejecting anonymous callers with 403.
                        .requestMatchers("/api/v1/forms/**", "/api/v1/packages/**").permitAll()
                        // The modeler's post-publish "Bind to service?" prompt (D5/P4c)
                        // lists catalog services in a dropdown, and that tool has no
                        // login - so the bare LIST read is open. Only names/codes are
                        // exposed (no schemas, no form definitions); every other
                        // /api/v1/catalog/** path - categories, service-types,
                        // form-schema, and all catalog writes - keeps its token.
                        .requestMatchers(HttpMethod.GET, "/api/v1/catalog/services").permitAll()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
