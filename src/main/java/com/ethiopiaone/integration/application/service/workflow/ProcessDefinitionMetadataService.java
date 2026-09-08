package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.infrastructure.persistence.entity.ProcessDefinitionMetadataJpaEntity;
import com.ethiopiaone.integration.infrastructure.persistence.repository.ProcessDefinitionMetadataJpaRepository;
import com.ethiopiaone.integration.infrastructure.workflow.camunda.BpmnModelParser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Persists and queries per-user-task metadata discovered from deployed BPMN
 * models. Used by {@link WorkflowProperties} to resolve task names and roles
 * from the process model with a YAML fallback. Row-level upserts are keyed by
 * (processDefinitionKey, elementId) so re-deploys are idempotent.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessDefinitionMetadataService {

    private final ProcessDefinitionMetadataJpaRepository repository;
    private final BpmnModelParser modelParser;

    @Transactional
    public void register(
            byte[] bpmnBytes,
            String bpmnProcessId,
            long processDefinitionKey,
            int version,
            String resourceName,
            String orgId
    ) {
        List<BpmnModelParser.ParsedUserTask> tasks = modelParser.parse(bpmnBytes);
        if (tasks.isEmpty()) {
            log.debug("No user-task metadata to register for process '{}'", bpmnProcessId);
            return;
        }

        int saved = 0;
        for (BpmnModelParser.ParsedUserTask task : tasks) {
            repository.findByProcessDefinitionKeyAndElementId(
                            processDefinitionKey, task.elementId())
                    .map(existing -> copy(existing, task, bpmnProcessId, version,
                            resourceName, orgId))
                    .orElseGet(() -> newEntity(bpmnProcessId, version, processDefinitionKey,
                            task, resourceName, orgId));
            saved++;
        }
        repository.flush();
        log.info("Registered {} user-task metadata row(s) for process '{}' (key={}, version={})",
                saved, bpmnProcessId, processDefinitionKey, version);
    }

    @Transactional(readOnly = true)
    public Optional<String> findTaskName(String elementId) {
        return latestByElementId(elementId).map(ProcessDefinitionMetadataJpaEntity::getTaskName)
                .filter(s -> s != null && !s.isBlank());
    }

    @Transactional(readOnly = true)
    public Optional<List<String>> findCandidateGroups(String elementId) {
        return latestByElementId(elementId)
                .map(ProcessDefinitionMetadataJpaEntity::getCandidateGroups)
                .filter(s -> s != null && !s.isBlank())
                .map(ProcessDefinitionMetadataService::splitGroups);
    }

    @Transactional(readOnly = true)
    public List<ProcessDefinitionMetadataJpaEntity> listByBpmnProcessId(String bpmnProcessId) {
        return repository.findByBpmnProcessId(bpmnProcessId);
    }

    @Transactional(readOnly = true)
    public List<ProcessDefinitionMetadataJpaEntity> listAll() {
        return repository.findAll();
    }

    @Transactional(readOnly = true)
    public List<String> listDistinctProcessIds() {
        return repository.findDistinctBpmnProcessIds();
    }

    @Transactional(readOnly = true)
    public Optional<ProcessDefinitionMetadataJpaEntity> findLatestVersion(String bpmnProcessId) {
        return repository.findTopByBpmnProcessIdOrderByVersionDesc(bpmnProcessId);
    }

    @Transactional(readOnly = true)
    public List<ProcessDefinitionMetadataJpaEntity> listByBpmnProcessIdAndVersion(
            String bpmnProcessId, int version) {
        return repository.findByBpmnProcessIdAndVersion(bpmnProcessId, version);
    }

    @Transactional
    public void updateDeploymentStatus(String bpmnProcessId, String status) {
        List<ProcessDefinitionMetadataJpaEntity> rows = repository.findByBpmnProcessId(bpmnProcessId);
        for (ProcessDefinitionMetadataJpaEntity row : rows) {
            row.setDeploymentStatus(status);
        }
        repository.flush();
        log.info("Updated deployment status to '{}' for process '{}'", status, bpmnProcessId);
    }

    private Optional<ProcessDefinitionMetadataJpaEntity> latestByElementId(String elementId) {
        List<ProcessDefinitionMetadataJpaEntity> rows = repository.findByElementId(elementId);
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        // Prefer the highest process definition version (latest deployment).
        return rows.stream()
                .max(java.util.Comparator.comparing(ProcessDefinitionMetadataJpaEntity::getVersion));
    }

    private ProcessDefinitionMetadataJpaEntity newEntity(
            String bpmnProcessId,
            int version,
            long processDefinitionKey,
            BpmnModelParser.ParsedUserTask task,
            String resourceName,
            String orgId
    ) {
        return repository.save(ProcessDefinitionMetadataJpaEntity.builder()
                .bpmnProcessId(bpmnProcessId)
                .version(version)
                .processDefinitionKey(processDefinitionKey)
                .elementId(task.elementId())
                .taskName(task.taskName())
                .candidateGroups(task.candidateGroups())
                .formId(task.formId())
                .resourceName(resourceName)
                .orgId(orgId)
                .deploymentStatus("DEPLOYED")
                .build());
    }

    private ProcessDefinitionMetadataJpaEntity copy(
            ProcessDefinitionMetadataJpaEntity existing,
            BpmnModelParser.ParsedUserTask task,
            String bpmnProcessId,
            int version,
            String resourceName,
            String orgId
    ) {
        existing.setTaskName(task.taskName());
        existing.setCandidateGroups(task.candidateGroups());
        existing.setFormId(task.formId());
        existing.setBpmnProcessId(bpmnProcessId);
        existing.setVersion(version);
        existing.setResourceName(resourceName);
        if (orgId != null) {
            existing.setOrgId(orgId);
        }
        return repository.save(existing);
    }

    private static List<String> splitGroups(String raw) {
        List<String> result = new ArrayList<>();
        for (String part : raw.split(",")) {
            String p = part.trim();
            if (!p.isEmpty() && !result.contains(p)) {
                result.add(p);
            }
        }
        return result;
    }
}
