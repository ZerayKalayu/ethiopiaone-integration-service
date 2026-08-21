package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.UserWorkflowRoleJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

public interface UserWorkflowRoleJpaRepository
        extends JpaRepository<UserWorkflowRoleJpaEntity, UUID> {

    List<UserWorkflowRoleJpaEntity> findByUsername(String username);

    List<UserWorkflowRoleJpaEntity> findByWorkflowRole(String workflowRole);

    List<UserWorkflowRoleJpaEntity> findByActiveTrue();

    void deleteByUsernameAndWorkflowRole(String username, String workflowRole);

    @Modifying
    @Transactional
    @Query("UPDATE UserWorkflowRoleJpaEntity e SET e.passwordHash = :hash WHERE e.username = :username")
    void updatePasswordHashByUsername(String username, String hash);
}
