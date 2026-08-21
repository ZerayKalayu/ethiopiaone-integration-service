package com.ethiopiaone.integration.infrastructure.web.controller.auth;

import com.ethiopiaone.integration.application.service.workflow.UserWorkflowRoleService;
import com.ethiopiaone.integration.infrastructure.security.JwtTokenService;
import com.ethiopiaone.integration.infrastructure.web.dto.auth.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
        String username = request.username().trim();
        String password = request.password();

        String storedHash = roleService.getPasswordHash(username);
        if (storedHash == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "message", "User not found. Check with your administrator."));
        }

        if (!passwordEncoder.matches(password, storedHash)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "message", "Invalid password."));
        }

        List<String> roles = roleService.findByUsername(username).stream()
                .filter(r -> r.isActive())
                .map(r -> r.getWorkflowRole())
                .distinct()
                .toList();

        String token = jwtTokenService.generateToken(username, roles);

        boolean isAdmin = roles.contains("SUPER_ADMIN");
        boolean isAgency = roles.stream().anyMatch(r ->
                List.of("RECEPTIONIST", "REVIEWER", "PAYMENT_OFFICER", "SUPERVISOR").contains(r));

        String role = "CITIZEN";
        if (isAdmin) role = "SUPER_ADMIN";
        else if (isAgency) role = "AGENCY_OFFICER";

        var first = roleService.findByUsername(username).stream().findFirst().orElse(null);
        String displayName = first != null ? first.getDisplayName() : username;
        String email = first != null ? first.getEmail() : "";

        LoginResponse.UserInfo userInfo = new LoginResponse.UserInfo(
                username, displayName, email, role, roles
        );

        log.info("User '{}' logged in successfully", username);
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

    private String extractToken(String authorization) {
        if (authorization != null && authorization.startsWith("Bearer ")) {
            return authorization.substring(7);
        }
        return null;
    }
}
