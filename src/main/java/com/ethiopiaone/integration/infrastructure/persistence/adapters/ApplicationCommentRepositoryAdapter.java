package com.ethiopiaone.integration.infrastructure.persistence.adapters;

import com.ethiopiaone.integration.domain.model.ApplicationComment;
import com.ethiopiaone.integration.domain.port.ApplicationCommentRepositoryPort;
import com.ethiopiaone.integration.infrastructure.persistence.mapper.ApplicationCommentMapper;
import com.ethiopiaone.integration.infrastructure.persistence.repository.ApplicationCommentJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class ApplicationCommentRepositoryAdapter implements ApplicationCommentRepositoryPort {
    private final ApplicationCommentJpaRepository jpaRepository;
    private final ApplicationCommentMapper mapper;

    @Override
    public ApplicationComment save(ApplicationComment comment) {
        return mapper.toDomain(jpaRepository.save(mapper.toEntity(comment)));
    }

    @Override
    public List<ApplicationComment> findByApplicationId(UUID applicationId) {
        return jpaRepository.findByApplicationIdOrderByCreatedAtAsc(applicationId).stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<ApplicationComment> findByApplicationIdVisibleToCitizen(UUID applicationId) {
        return jpaRepository.findByApplicationIdAndVisibilityOrderByCreatedAtAsc(applicationId, ApplicationComment.Visibility.CITIZEN_VISIBLE)
                .stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }
}
