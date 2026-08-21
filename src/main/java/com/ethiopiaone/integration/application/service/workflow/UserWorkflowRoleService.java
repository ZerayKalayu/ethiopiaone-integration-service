package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.port.out.UserWorkflowRoleRepository;
import com.ethiopiaone.integration.domain.model.UserWorkflowRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@CacheConfig(cacheNames = "userWorkflowRoles")
public class UserWorkflowRoleService {

    private final UserWorkflowRoleRepository repository;

    /**
     * Returns the set of workflow roles for a user, cached for 5 minutes.
     */
    @Cacheable(key = "#username")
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
     * Assigns a workflow role to a user. Returns the created assignment.
     * Evicts the cache for this user so the next lookup picks up the change.
     */
    @Transactional
    @CacheEvict(key = "#username")
    public UserWorkflowRole assign(String username, String workflowRole,
                                   String displayName, String email) {
        log.info("Assigning workflow role '{}' to user '{}'", workflowRole, username);
        UserWorkflowRole role = UserWorkflowRole.builder()
                .id(UUID.randomUUID())
                .username(username)
                .workflowRole(workflowRole)
                .displayName(displayName)
                .email(email)
                .active(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        return repository.save(role);
    }

    /**
     * Revokes a workflow role from a user. Evicts the cache for this user.
     */
    @Transactional
    @CacheEvict(key = "#username")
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
    @CacheEvict(key = "#username")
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
    @CacheEvict(key = "#username")
    public void evictCache(String username) {
        log.debug("Evicted cache for user '{}'", username);
    }
}
