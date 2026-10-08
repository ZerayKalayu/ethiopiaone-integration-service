package com.ethiopiaone.integration.customwf.infrastructure.persistence.repository;

import com.ethiopiaone.integration.customwf.infrastructure.persistence.entity.CustomWfDmnJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CustomWfDmnJpaRepository extends JpaRepository<CustomWfDmnJpaEntity, Long> {

    /** All versions of one graph, oldest first — used to compute the next version. */
    List<CustomWfDmnJpaEntity> findByDmnKeyOrderByVersionAsc(String dmnKey);

    /**
     * Native, not derived: a node names a decision id, so the predicate is an
     * "= ANY" containment test against the denormalised {@code decision_ids}
     * array (GIN-indexed by V39). Newest deployment wins.
     */
    @Query(value = """
            SELECT * FROM custom_wf_dmn
             WHERE active = TRUE
               AND :decisionId = ANY(decision_ids)
             ORDER BY deployed_at DESC, version DESC
             LIMIT 1
            """, nativeQuery = true)
    Optional<CustomWfDmnJpaEntity> findLatestActiveByDecisionId(@Param("decisionId") String decisionId);

    /** Find the active (non-retired) DMN graph for a given dmnKey. */
    Optional<CustomWfDmnJpaEntity> findByDmnKeyAndActiveTrue(String dmnKey);
}
