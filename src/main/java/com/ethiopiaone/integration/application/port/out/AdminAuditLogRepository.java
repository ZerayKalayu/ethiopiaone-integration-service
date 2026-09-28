package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.AdminAuditLog;

import java.util.List;

public interface AdminAuditLogRepository {

    AdminAuditLog save(AdminAuditLog log);

    List<AdminAuditLog> findRecent(int limit);
}
