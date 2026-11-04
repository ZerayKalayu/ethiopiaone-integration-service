package com.ethiopiaone.integration.infrastructure.persistence.adapters;

import com.ethiopiaone.integration.domain.model.InfoRequest;
import com.ethiopiaone.integration.domain.model.InfoRequestItem;
import com.ethiopiaone.integration.domain.port.InfoRequestRepositoryPort;
import com.ethiopiaone.integration.infrastructure.persistence.mapper.InfoRequestMapper;
import com.ethiopiaone.integration.infrastructure.persistence.repository.InfoRequestItemJpaRepository;
import com.ethiopiaone.integration.infrastructure.persistence.repository.InfoRequestJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class InfoRequestRepositoryAdapter implements InfoRequestRepositoryPort {
    private final InfoRequestJpaRepository requestRepo;
    private final InfoRequestItemJpaRepository itemRepo;
    private final InfoRequestMapper mapper;

    @Override
    public InfoRequest save(InfoRequest infoRequest) {
        return mapper.toDomain(requestRepo.save(mapper.toEntity(infoRequest)));
    }

    @Override
    public Optional<InfoRequest> findById(UUID id) {
        return requestRepo.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<InfoRequest> findByApplicationId(UUID applicationId) {
        return requestRepo.findByApplicationIdOrderByCreatedAtDesc(applicationId).stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public InfoRequestItem saveItem(InfoRequestItem item) {
        return mapper.toDomain(itemRepo.save(mapper.toEntity(item)));
    }

    @Override
    public List<InfoRequestItem> findItemsByRequestId(UUID requestId) {
        return itemRepo.findByInfoRequestId(requestId).stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public void linkFile(UUID itemId, UUID submissionFileId) {
        itemRepo.linkFile(itemId, submissionFileId);
        // mark item fulfilled if linked
        var item = itemRepo.findById(itemId).orElse(null);
        if (item != null && !item.isFulfilled()) {
            item.setFulfilled(true);
            itemRepo.save(item);
        }
    }

    @Override
    public boolean allRequiredItemsFulfilled(UUID requestId) {
        return itemRepo.countUnfulfilledRequired(requestId) == 0;
    }

    @Override
    public void markFulfilled(UUID requestId) {
        itemRepo.markFulfilled(requestId);
    }
}
