package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.port.out.UserWorkflowRoleRepository;
import com.ethiopiaone.integration.domain.exception.DuplicateUserRoleException;
import com.ethiopiaone.integration.domain.exception.UserManagementValidationException;
import com.ethiopiaone.integration.domain.exception.UserNotFoundException;
import com.ethiopiaone.integration.domain.model.UserWorkflowRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@CacheConfig(cacheNames = "userWorkflowRoles")
public class UserWorkflowRoleService {

    private final UserWorkflowRoleRepository repository;

    private final PasswordEncoder passwordEncoder;

    /**
     * Returns the set of workflow roles for a user, cached for 5 minutes.
     *
     * <p>The cache key is lower-cased so that "Admin" and "admin" share one
     * entry. The repository lookup is already case-insensitive
     * ({@code findByUsernameIgnoreCase}), so a case-sensitive key would serve
     * two entries for one user and an eviction on one spelling would leave the
     * other stale.</p>
     */
    @Cacheable(key = "#username == null ? 'anonymous' : #username.toLowerCase()")
    public Set<String> getRolesForUsername(String username) {
        if (username == null) return Set.of();
        return repository.findByUsername(username).stream()
                .filter(UserWorkflowRole::isActive)
                .map(UserWorkflowRole::getWorkflowRole)
                .collect(Collectors.toSet());
    }

    public boolean isSuperAdmin(String username) {
        return getRolesForUsername(username).contains("SUPER_ADMIN");
    }

    /**
     * Returns true when the user holds the given role (or is a super-admin
     * who may act on any task). When the task has no required role, access
     * is always granted.
     */
    public boolean canUserActOnTask(String username, String requiredRole) {
        if (requiredRole == null || requiredRole.isBlank()) {
            return true;
        }
        if (isSuperAdmin(username)) {
            return true;
        }
        return getRolesForUsername(username).contains(requiredRole);
    }

    @Transactional(readOnly = true)
    public List<UserWorkflowRole> findAll() {
        return repository.findAll();
    }

    @Transactional(readOnly = true)
    public List<UserWorkflowRole> findByUsername(String username) {
        return repository.findByUsername(username);
    }

    /**
     * Assigns a workflow role to a user, creating the user when the username
     * is not known yet.
     *
     * <p>The table stores one row per (username, role) pair and every row of a
     * user carries that user's password hash, so "create a user" and "add a
     * role to a user" are the same call. The only difference is the password:
     * a brand new user needs one (the column is NOT NULL), an existing one
     * reuses the hash already on their rows unless a new password is supplied.
     * </p>
     *
     * <p>The display name and email are per user, not per role, so they are
     * written to every row of that user and inherited from an existing row
     * when the caller leaves them blank.</p>
     */
    @Transactional
    @CacheEvict(key = "#username == null ? 'anonymous' : #username.toLowerCase()")
    public UserWorkflowRole assign(String username, String workflowRole,
                                   String displayName, String email,
                                   String rawPassword) {
        String canonicalUser = requireText(username, "username");
        String canonicalRole = requireText(workflowRole, "workflowRole").toUpperCase(Locale.ROOT);

        List<UserWorkflowRole> existing = repository.findByUsername(canonicalUser);
        if (existing.stream().anyMatch(r -> canonicalRole.equalsIgnoreCase(r.getWorkflowRole()))) {
            throw new DuplicateUserRoleException(canonicalUser, canonicalRole);
        }

        String passwordHash = resolvePasswordHash(existing, canonicalUser, rawPassword);
        String resolvedDisplayName = firstNonBlank(displayName, displayNameOf(existing));
        String resolvedEmail = firstNonBlank(email, emailOf(existing));

        if (existing.isEmpty()) {
            log.info("Creating user '{}' with role '{}'", canonicalUser, canonicalRole);
        } else {
            log.info("Assigning workflow role '{}' to existing user '{}'", canonicalRole, canonicalUser);
            propagateProfile(existing, resolvedDisplayName, resolvedEmail);
        }

        UserWorkflowRole role = UserWorkflowRole.builder()
                .id(UUID.randomUUID())
                .username(canonicalUser)
                .workflowRole(canonicalRole)
                .displayName(resolvedDisplayName)
                .email(resolvedEmail)
                .passwordHash(passwordHash)
                .active(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        return repository.save(role);
    }

    /**
     * Updates the display name and email of every role row belonging to a
     * user. A blank value leaves the current one in place.
     */
    @Transactional
    @CacheEvict(key = "#username == null ? 'anonymous' : #username.toLowerCase()")
    public List<UserWorkflowRole> updateProfile(String username, String displayName, String email) {
        String canonicalUser = requireText(username, "username");
        List<UserWorkflowRole> rows = repository.findByUsername(canonicalUser);
        if (rows.isEmpty()) {
            throw new UserNotFoundException(canonicalUser);
        }

        String resolvedDisplayName = firstNonBlank(displayName, displayNameOf(rows));
        String resolvedEmail = firstNonBlank(email, emailOf(rows));
        if (resolvedDisplayName == null && resolvedEmail == null) {
            throw new UserManagementValidationException(
                    "Provide a display name or an email to update for user '" + canonicalUser + "'.");
        }

        LocalDateTime now = LocalDateTime.now();
        List<UserWorkflowRole> updated = new ArrayList<>(rows.size());
        for (UserWorkflowRole row : rows) {
            updated.add(repository.save(withProfile(row, resolvedDisplayName, resolvedEmail, now)));
        }
        log.info("Updated profile of user '{}' ({} row(s))", canonicalUser, updated.size());
        return updated;
    }

    /**
     * Revokes a workflow role from a user. Evicts the cache for this user.
     */
    @Transactional
    @CacheEvict(key = "#username == null ? 'anonymous' : #username.toLowerCase()")
    public void revoke(String username, String workflowRole) {
        log.info("Revoking workflow role '{}' from user '{}'", workflowRole, username);
        repository.deleteByUsernameAndWorkflowRole(username, workflowRole);
    }

    /**
     * Returns the password hash for a user (any role row — they all share the same hash).
     */
    public String getPasswordHash(String username) {
        return repository.findByUsername(username).stream()
                .filter(UserWorkflowRole::isActive)
                .map(UserWorkflowRole::getPasswordHash)
                .filter(h -> h != null && !h.isBlank())
                .findFirst()
                .orElse(null);
    }

    /**
     * Updates the password hash for all rows of a user.
     */
    @Transactional
    @CacheEvict(key = "#username == null ? 'anonymous' : #username.toLowerCase()")
    public void updatePasswordHash(String username, String newPasswordHash) {
        log.info("Updating password hash for user '{}'", username);
        repository.updatePasswordHashByUsername(username, newPasswordHash);
    }

    /**
     * Returns all active users with the given workflow role.
     */
    @Transactional(readOnly = true)
    public List<UserWorkflowRole> findActiveByWorkflowRole(String workflowRole) {
        return repository.findByWorkflowRole(workflowRole).stream()
                .filter(UserWorkflowRole::isActive)
                .toList();
    }

    /**
     * Returns the email addresses of all active users with the given workflow role.
     */
    @Transactional(readOnly = true)
    public List<String> getEmailsByWorkflowRole(String workflowRole) {
        return repository.findByWorkflowRole(workflowRole).stream()
                .filter(UserWorkflowRole::isActive)
                .map(UserWorkflowRole::getEmail)
                .filter(e -> e != null && !e.isBlank())
                .toList();
    }

    /**
     * Manually evict the cache entry for a user.
     */
    @CacheEvict(key = "#username == null ? 'anonymous' : #username.toLowerCase()")
    public void evictCache(String username) {
        log.debug("Evicted cache for user '{}'", username);
    }

    /**
     * The hash the new row will carry.
     *
     * <p>Every row of a user holds that user's hash, and the column is NOT
     * NULL, so a new row can never be written without one: a new user needs a
     * password, an existing user reuses the hash already on their rows.</p>
     */
    private String resolvePasswordHash(List<UserWorkflowRole> existing, String username, String rawPassword) {
        boolean hasPassword = rawPassword != null && !rawPassword.isBlank();

        if (existing.isEmpty()) {
            if (!hasPassword) {
                throw new UserManagementValidationException(
                        "A password is required to create the user '" + username + "'.");
            }
            return passwordEncoder.encode(rawPassword);
        }

        if (hasPassword) {
            // Setting a password while adding a role re-hashes every row of the
            // user, so the new role authenticates with the same credentials.
            String hash = passwordEncoder.encode(rawPassword);
            repository.updatePasswordHashByUsername(username, hash);
            return hash;
        }

        String existingHash = existing.stream()
                .map(UserWorkflowRole::getPasswordHash)
                .filter(h -> h != null && !h.isBlank())
                .findFirst()
                .orElse(null);
        if (existingHash == null) {
            throw new UserManagementValidationException(
                    "User '" + username + "' has no password on record; supply a password.");
        }
        return existingHash;
    }

    /**
     * Writes the resolved display name and email to every row of the user, so
     * the identity stays the same whichever role row is read.
     */
    private void propagateProfile(List<UserWorkflowRole> rows, String displayName, String email) {
        LocalDateTime now = LocalDateTime.now();
        for (UserWorkflowRole row : rows) {
            String newDisplayName = firstNonBlank(displayName, row.getDisplayName());
            String newEmail = firstNonBlank(email, row.getEmail());
            if (Objects.equals(newDisplayName, row.getDisplayName())
                    && Objects.equals(newEmail, row.getEmail())) {
                continue;
            }
            repository.save(withProfile(row, newDisplayName, newEmail, now));
        }
    }

    private static UserWorkflowRole withProfile(UserWorkflowRole row, String displayName, String email,
                                                LocalDateTime updatedAt) {
        return UserWorkflowRole.builder()
                .id(row.getId())
                .username(row.getUsername())
                .workflowRole(row.getWorkflowRole())
                .displayName(displayName)
                .email(email)
                .passwordHash(row.getPasswordHash())
                .active(row.isActive())
                .createdAt(row.getCreatedAt())
                .updatedAt(updatedAt)
                .build();
    }

    private static String displayNameOf(List<UserWorkflowRole> rows) {
        return rows.stream()
                .map(UserWorkflowRole::getDisplayName)
                .filter(v -> v != null && !v.isBlank())
                .findFirst()
                .orElse(null);
    }

    private static String emailOf(List<UserWorkflowRole> rows) {
        return rows.stream()
                .map(UserWorkflowRole::getEmail)
                .filter(v -> v != null && !v.isBlank())
                .findFirst()
                .orElse(null);
    }

    private static String requireText(String value, String field) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty()) {
            throw new UserManagementValidationException(field + " is required.");
        }
        return trimmed;
    }

    private static String firstNonBlank(String preferred, String fallback) {
        if (preferred != null && !preferred.isBlank()) {
            return preferred.trim();
        }
        return fallback;
    }
}
