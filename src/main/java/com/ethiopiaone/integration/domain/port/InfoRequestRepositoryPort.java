package com.ethiopiaone.integration.domain.port;

import com.ethiopiaone.integration.domain.model.InfoRequest;
import com.ethiopiaone.integration.domain.model.InfoRequestItem;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InfoRequestRepositoryPort {
    InfoRequest save(InfoRequest infoRequest);
    Optional<InfoRequest> findById(UUID id);
    List<InfoRequest> findByApplicationId(UUID applicationId);
    InfoRequestItem saveItem(InfoRequestItem item);
    List<InfoRequestItem> findItemsByRequestId(UUID requestId);
    void linkFile(UUID itemId, UUID submissionFileId);
    boolean allRequiredItemsFulfilled(UUID requestId);
    void markFulfilled(UUID requestId);
}
