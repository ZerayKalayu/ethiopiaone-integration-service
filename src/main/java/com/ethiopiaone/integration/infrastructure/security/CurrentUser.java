// infrastructure/security/CurrentUser.java
package com.ethiopiaone.integration.infrastructure.security;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import java.lang.annotation.*;

/**
 * Injects the Keycloak subject claim (sub) of the authenticated user
 * directly into controller method parameters.
 *
 * Usage: public ResponseEntity<?> myEndpoint(@CurrentUser String keycloakUserId)
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@AuthenticationPrincipal(expression = "subject")
public @interface CurrentUser {}