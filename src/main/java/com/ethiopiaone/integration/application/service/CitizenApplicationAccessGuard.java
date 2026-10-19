package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.domain.exception.CitizenApplicationNotFoundException;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Centralises citizen application scoping. Agency / super-admin staff and
 * service API keys read the full dataset; every other authenticated caller
 * (i.e. a CITIZEN) may only read the applications they submitted
 * ({@code citizen_applications.submitted_by = JWT subject}).
 */
@Component
public class CitizenApplicationAccessGuard {

    private static final String ROLE_PREFIX = "ROLE_";
    private static final String API_KEY_AUTHORITY = "API_KEY";

    /** Workflow roles that may read every application (the full list). */
    private static final Set<String> STAFF_ROLES = Set.of(
            "SUPER_ADMIN", "RECEPTIONIST", "REVIEWER", "PAYMENT_OFFICER", "SUPERVISOR");

    /** True when the caller is staff or a service API key (unscoped reads). */
    public boolean isStaff() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return false;
        }
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(authority -> API_KEY_AUTHORITY.equals(authority)
                        || STAFF_ROLES.contains(stripRolePrefix(authority)));
    }

    /** Authenticated username (JWT subject) or {@code null} when anonymous. */
    public String currentUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }
        String name = auth.getName();
        if (name == null || name.isBlank() || "anonymousUser".equals(name)) {
            return null;
        }
        return name;
    }

    /**
     * Citizens may only read their own applications. Staff and API-key callers
     * are exempt. A non-owner gets the same 404 as a genuinely missing
     * application so the existence of other reference numbers is never revealed.
     */
    public void assertCanRead(CitizenApplication application) {
        if (isStaff()) {
            return;
        }
        String username = currentUsername();
        if (username != null && username.equalsIgnoreCase(application.getSubmittedBy())) {
            return;
        }
        throw new CitizenApplicationNotFoundException(application.getApplicationNumber());
    }

    private static String stripRolePrefix(String authority) {
        return authority != null && authority.startsWith(ROLE_PREFIX)
                ? authority.substring(ROLE_PREFIX.length())
                : authority;
    }
}
