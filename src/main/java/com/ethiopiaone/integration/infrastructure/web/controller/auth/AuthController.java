package com.ethiopiaone.integration.infrastructure.web.controller.auth;

import com.ethiopiaone.integration.application.service.workflow.UserWorkflowRoleService;
import com.ethiopiaone.integration.domain.model.UserWorkflowRole;
import com.ethiopiaone.integration.infrastructure.security.JwtTokenService;
import com.ethiopiaone.integration.infrastructure.web.dto.auth.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserWorkflowRoleService roleService;
    private final JwtTokenService jwtTokenService;
    private final PasswordEncoder passwordEncoder;

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        String username = request.username() == null ? "" : request.username().trim();
        String password = request.password();

        if (username.isEmpty() || password == null || password.isEmpty()) {
            return unauthorized("Username and password are required.");
        }

        // Single lookup. The repository matches the username case-insensitively,
        // so "Admin" and "admin" both resolve to the same user.
        List<UserWorkflowRole> rows = roleService.findByUsername(username).stream()
                .filter(UserWorkflowRole::isActive)
                .toList();

        String storedHash = rows.stream()
                .map(UserWorkflowRole::getPasswordHash)
                .filter(h -> h != null && !h.isBlank())
                .findFirst()
                .orElse(null);

        if (storedHash == null) {
            return unauthorized("User not found. Check with your administrator.");
        }

        if (!passwordEncoder.matches(password, storedHash)) {
            return unauthorized("Invalid password.");
        }

        // Issue the JWT for the username exactly as stored, so every later
        // role lookup (which is also case-insensitive) stays consistent.
        String canonicalUsername = rows.get(0).getUsername();

        List<String> roles = rows.stream()
                .map(UserWorkflowRole::getWorkflowRole)
                .filter(r -> r != null && !r.isBlank())
                .distinct()
                .toList();

        String token = jwtTokenService.generateToken(canonicalUsername, roles);

        boolean isAdmin = roles.contains("SUPER_ADMIN");
        boolean isAgency = roles.stream().anyMatch(r ->
                List.of("RECEPTIONIST", "REVIEWER", "PAYMENT_OFFICER", "SUPERVISOR").contains(r));

        String role = "CITIZEN";
        if (isAdmin) role = "SUPER_ADMIN";
        else if (isAgency) role = "AGENCY_OFFICER";

        var first = rows.get(0);
        String displayName = first.getDisplayName() != null ? first.getDisplayName() : canonicalUsername;
        String email = first.getEmail() != null ? first.getEmail() : "";

        LoginResponse.UserInfo userInfo = new LoginResponse.UserInfo(
                canonicalUsername, displayName, email, role, roles
        );

        log.info("User '{}' logged in successfully", canonicalUsername);
        return ResponseEntity.ok(new LoginResponse(token, "Bearer", userInfo));
    }

    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(
            @RequestHeader("Authorization") String authorization,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        String token = extractToken(authorization);
        if (token == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "message", "Missing or invalid authorization header."));
        }

        String username;
        try {
            username = jwtTokenService.getUsername(token);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "message", "Invalid or expired token."));
        }

        String storedHash = roleService.getPasswordHash(username);
        if (storedHash == null || !passwordEncoder.matches(request.oldPassword(), storedHash)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("success", false, "message", "Current password is incorrect."));
        }

        String newHash = passwordEncoder.encode(request.newPassword());
        roleService.updatePasswordHash(username, newHash);

        log.info("User '{}' changed password successfully", username);
        return ResponseEntity.ok(Map.of("success", true, "message", "Password changed successfully."));
    }

    /**
     * Sets a new password for a user without asking for the old one.
     *
     * <p>SUPER_ADMIN only: this is the operator's "forgot the password" path,
     * and without the guard any authenticated principal could take over any
     * account, including the admin's own. A user changing their own password
     * uses {@code /change-password}, which takes the subject from the token
     * and requires the current password.</p>
     */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        String storedHash = roleService.getPasswordHash(request.username());
        if (storedHash == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("success", false, "message", "User not found."));
        }

        String newHash = passwordEncoder.encode(request.newPassword());
        roleService.updatePasswordHash(request.username(), newHash);

        log.info("Password reset for user '{}'", request.username());
        return ResponseEntity.ok(Map.of("success", true, "message", "Password reset successfully."));
    }

    private ResponseEntity<?> unauthorized(String message) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("success", false, "message", message));
    }

    private String extractToken(String authorization) {
        if (authorization != null && authorization.startsWith("Bearer ")) {
            return authorization.substring(7);
        }
        return null;
    }
}
