package com.ethiopiaone.integration.infrastructure.persistence.repository;

import com.ethiopiaone.integration.infrastructure.persistence.entity.InfoRequestEntity;
import com.ethiopiaone.integration.infrastructure.persistence.entity.InfoRequestItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

public interface InfoRequestJpaRepository extends JpaRepository<InfoRequestEntity, UUID> {
    List<InfoRequestEntity> findByApplicationIdOrderByCreatedAtDesc(UUID applicationId);
}

public interface InfoRequestItemJpaRepository extends JpaRepository<InfoRequestItemEntity, UUID> {
    List<InfoRequestItemEntity> findByInfoRequestId(UUID infoRequestId);

    @Modifying
    @Transactional
    @Query(value = "INSERT INTO info_request_item_file(info_request_item_id, submission_file_id, linked_at) VALUES (:itemId, :fileId, NOW()) ON CONFLICT DO NOTHING", nativeQuery = true)
    void linkFile(UUID itemId, UUID fileId);

    @Query(value = "SELECT COUNT(*) FROM info_request_item WHERE info_request_id = :requestId AND required = true AND fulfilled = false", nativeQuery = true)
    int countUnfulfilledRequired(UUID requestId);

    @Modifying
    @Transactional
    @Query(value = "UPDATE info_request SET status = 'FULFILLED', fulfilled_at = NOW() WHERE id = :requestId", nativeQuery = true)
    void markFulfilled(UUID requestId);
}
