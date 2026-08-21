package com.ethiopiaone.integration.infrastructure.web.dto.auth;

import java.util.List;

public record LoginResponse(
        String token,
        String tokenType,
        UserInfo user
) {
    public record UserInfo(
            String username,
            String displayName,
            String email,
            String role,
            List<String> workflowRoles
    ) {
    }
}
