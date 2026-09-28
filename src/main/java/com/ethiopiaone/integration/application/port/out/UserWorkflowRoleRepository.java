package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.UserWorkflowRole;

import java.util.List;
import java.util.UUID;

public interface UserWorkflowRoleRepository {

    List<UserWorkflowRole> findByUsername(String username);

    List<UserWorkflowRole> findByWorkflowRole(String workflowRole);

    List<UserWorkflowRole> findAllActive();

    List<UserWorkflowRole> findAll();

    UserWorkflowRole save(UserWorkflowRole role);

    void deleteByUsernameAndWorkflowRole(String username, String workflowRole);

    void updatePasswordHashByUsername(String username, String passwordHash);
}
