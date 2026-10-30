package com.ethiopiaone.integration.customwf.infrastructure.persistence.repository;

import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.CustomWfDmnJpaEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CustomWfDmnJpaRepository extends JpaRepository<CustomWfDmnJpaEntity, Long> {

    List<CustomWfDmnJpaEntity> findByDmnKeyOrderByVersionAsc(String dmnKey);

    @Query(value = """
            SELECT * FROM custom_wf_dmn
             WHERE active = TRUE
               AND :decisionId = ANY(decision_ids)
             ORDER BY deployed_at DESC, version DESC
             LIMIT 1
            """, nativeQuery = true)
    Optional<CustomWfDmnJpaEntity> findLatestActiveByDecisionId(@Param("decisionId") String decisionId);

    Optional<CustomWfDmnJpaEntity> findByDmnKeyAndStatus(String dmnKey, String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from CustomWfDmnJpaEntity d where d.dmnKey = :dmnKey")
    List<CustomWfDmnJpaEntity> lockByDmnKey(@Param("dmnKey") String dmnKey);
}
