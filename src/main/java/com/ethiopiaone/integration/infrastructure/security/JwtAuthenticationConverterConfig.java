// infrastructure/security/JwtAuthenticationConverterConfig.java
// DISABLED — replaced by local JWT auth (JwtTokenService + JwtAuthenticationFilter).
// Kept for reference when Keycloak integration is re-enabled.
// package com.ethiopiaone.integration.infrastructure.security;
//
// import org.springframework.context.annotation.Bean;
// import org.springframework.context.annotation.Configuration;
// import org.springframework.core.convert.converter.Converter;
// import org.springframework.security.authentication.AbstractAuthenticationToken;
// import org.springframework.security.core.GrantedAuthority;
// import org.springframework.security.core.authority.SimpleGrantedAuthority;
// import org.springframework.security.oauth2.jwt.Jwt;
// import org.springframework.security.oauth2.server.resource.authentication.*;
//
// import java.util.*;
// import java.util.stream.Collectors;
//
// @Configuration
// public class JwtAuthenticationConverterConfig {
//     ...