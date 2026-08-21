package com.ethiopiaone.integration.infrastructure.web.dto.auth;

public record ChangePasswordRequest(String oldPassword, String newPassword) {
}
