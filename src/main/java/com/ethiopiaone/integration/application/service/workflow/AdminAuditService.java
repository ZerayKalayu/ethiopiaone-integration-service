package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.application.port.out.AdminAuditLogRepository;
import com.ethiopiaone.integration.domain.model.AdminAuditLog;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records an immutable audit trail of admin actions against the process /
 * binding management surface (deploy, bind, activate, retire, lifecycle).
 * The actor is derived from the authenticated JWT principal.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminAuditService {

    public static final String ACTION_DEPLOY = "DEPLOY";
    public static final String ACTION_BIND = "BIND";
    public static final String ACTION_PROCESS_STATUS = "PROCESS_STATUS";
    public static final String ACTION_BINDING_STATUS = "BINDING_STATUS";

    public static final String TYPE_PROCESS = "PROCESS_DEFINITION";
    public static final String TYPE_BINDING = "SERVICE_BINDING";

    private final AdminAuditLogRepository repository;

    @Transactional
    public void record(String action, String targetType, String targetId, String detail) {
        String actor = currentActor();
        repository.save(AdminAuditLog.builder()
                .actor(actor)
                .action(action)
                .targetType(targetType)
                .targetId(targetId)
                .detail(detail)
                .build());
        log.info("Audit: actor='{}' action='{}' targetType='{}' targetId='{}' detail='{}'",
                actor, action, targetType, targetId, detail);
    }

    @Transactional(readOnly = true)
    public java.util.List<AdminAuditLog> recent(int limit) {
        return repository.findRecent(limit);
    }

    private String currentActor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName())) {
            return auth.getName();
        }
        return "system";
    }
}
