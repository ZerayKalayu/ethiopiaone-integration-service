package com.ethiopiaone.integration.infrastructure.persistence.adapter;

import com.ethiopiaone.integration.application.port.out.UserWorkflowRoleRepository;
import com.ethiopiaone.integration.domain.model.UserWorkflowRole;
import com.ethiopiaone.integration.infrastructure.persistence.adapter.mapper.UserWorkflowRolePersistenceMapper;
import com.ethiopiaone.integration.infrastructure.persistence.repository.UserWorkflowRoleJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class UserWorkflowRoleRepositoryAdapter
        implements UserWorkflowRoleRepository {

    private final UserWorkflowRoleJpaRepository jpaRepository;
    private final UserWorkflowRolePersistenceMapper mapper;

    @Override
    public List<UserWorkflowRole> findByUsername(String username) {
        return jpaRepository.findByUsernameIgnoreCase(username).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public List<UserWorkflowRole> findByWorkflowRole(String workflowRole) {
        return jpaRepository.findByWorkflowRole(workflowRole).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public List<UserWorkflowRole> findAllActive() {
        return jpaRepository.findByActiveTrue().stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public List<UserWorkflowRole> findAll() {
        return jpaRepository.findAll().stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public UserWorkflowRole save(UserWorkflowRole role) {
        return mapper.toDomain(jpaRepository.save(mapper.toEntity(role)));
    }

    @Override
    public void deleteByUsernameAndWorkflowRole(String username, String workflowRole) {
        jpaRepository.deleteByUsernameIgnoreCaseAndWorkflowRole(username, workflowRole);
    }

    @Override
    public void updatePasswordHashByUsername(String username, String passwordHash) {
        jpaRepository.updatePasswordHashByUsername(username, passwordHash);
    }
}
