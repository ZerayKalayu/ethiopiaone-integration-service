package com.ethiopiaone.integration.infrastructure.web.dto.auth;

public record ResetPasswordRequest(String username, String newPassword) {
}
