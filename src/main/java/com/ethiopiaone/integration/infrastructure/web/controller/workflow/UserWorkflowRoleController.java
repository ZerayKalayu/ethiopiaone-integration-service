package com.ethiopiaone.integration.infrastructure.web.controller.workflow;

import com.ethiopiaone.integration.application.service.workflow.UserWorkflowRoleService;
import com.ethiopiaone.integration.domain.model.UserWorkflowRole;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.AssignUserRoleRequest;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.UpdateUserProfileRequest;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.UserWorkflowRoleResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Administration of the users that hold workflow roles.
 *
 * <p>The whole controller is SUPER_ADMIN only. Without the guard any
 * authenticated principal - including a CITIZEN - could read the full user
 * table and, through {@code POST}, grant themselves SUPER_ADMIN. The guard is
 * the server-side half of that; the admin UI's own role check is only the
 * other half.</p>
 */
@Slf4j
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RestController
@RequestMapping("/api/v1/workflows/roles")
@RequiredArgsConstructor
public class UserWorkflowRoleController {

    private final UserWorkflowRoleService roleService;

    @GetMapping
    public ResponseEntity<List<UserWorkflowRoleResponse>> list(
            @RequestParam(required = false) String username
    ) {
        List<UserWorkflowRoleResponse> responses;
        if (username != null && !username.isBlank()) {
            responses = roleService.findByUsername(username).stream()
                    .map(this::toResponse)
                    .toList();
        } else {
            responses = roleService.findAll().stream()
                    .map(this::toResponse)
                    .toList();
        }
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/check")
    public ResponseEntity<Map<String, Object>> checkAccess(
            @RequestParam String username,
            @RequestParam(required = false) String requiredRole
    ) {
        boolean canAct = roleService.canUserActOnTask(username, requiredRole);
        boolean isAdmin = roleService.isSuperAdmin(username);
        return ResponseEntity.ok(Map.of(
                "username", username,
                "requiredRole", requiredRole != null ? requiredRole : "none",
                "canAct", canAct,
                "isSuperAdmin", isAdmin
        ));
    }

    /**
     * Assigns a role to a user, creating the user when the username is new.
     */
    @PostMapping
    public ResponseEntity<UserWorkflowRoleResponse> assign(
            @Valid @RequestBody AssignUserRoleRequest request
    ) {
        log.info("Assigning role '{}' to user '{}'", request.workflowRole(), request.username());
        UserWorkflowRole assigned = roleService.assign(
                request.username(),
                request.workflowRole(),
                request.displayName(),
                request.email(),
                request.password()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(assigned));
    }

    /**
     * Updates the display name and email of every role row of a user.
     */
    @PutMapping("/{username}")
    public ResponseEntity<List<UserWorkflowRoleResponse>> updateProfile(
            @PathVariable String username,
            @Valid @RequestBody UpdateUserProfileRequest request
    ) {
        log.info("Updating profile of user '{}'", username);
        List<UserWorkflowRoleResponse> updated = roleService
                .updateProfile(username, request.displayName(), request.email())
                .stream()
                .map(this::toResponse)
                .toList();
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping
    public ResponseEntity<Void> revoke(
            @RequestParam String username,
            @RequestParam String workflowRole
    ) {
        log.info("Revoking role '{}' from user '{}'", workflowRole, username);
        roleService.revoke(username, workflowRole);
        return ResponseEntity.noContent().build();
    }

    private UserWorkflowRoleResponse toResponse(UserWorkflowRole role) {
        return new UserWorkflowRoleResponse(
                role.getId(),
                role.getUsername(),
                role.getWorkflowRole(),
                role.getDisplayName(),
                role.getEmail(),
                role.isActive()
        );
    }
}
