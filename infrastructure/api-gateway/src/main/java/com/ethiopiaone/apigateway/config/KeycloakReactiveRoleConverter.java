package com.ethiopiaone.apigateway.config;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.GrantedAuthority;

import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.*;

@Component
public class KeycloakReactiveRoleConverter
        implements Converter<Jwt, Mono<AbstractAuthenticationToken>> {

    @Override
    public Mono<AbstractAuthenticationToken> convert(Jwt jwt) {

        Map<String, Object> realmAccess = jwt.getClaim("realm_access");

        Collection<GrantedAuthority> authorities = new ArrayList<>();

        if (realmAccess != null) {
            Object roles = realmAccess.get("roles");

            if (roles instanceof Collection<?> list) {
                for (Object r : list) {
                    authorities.add(
                        new SimpleGrantedAuthority("ROLE_" + r)
                    );
                }
            }
        }

        return Mono.just(new JwtAuthenticationToken(jwt, authorities));
    }
}