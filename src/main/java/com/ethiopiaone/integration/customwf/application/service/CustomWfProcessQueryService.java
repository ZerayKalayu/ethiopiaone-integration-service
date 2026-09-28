package com.ethiopiaone.integration.customwf.application.service;

import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDefinitionRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfModelParser;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfTokenRepository;
import com.ethiopiaone.integration.customwf.application.service.dto.CustomWfProcessSummary;
import com.ethiopiaone.integration.customwf.application.service.dto.FlowNodeRow;
import com.ethiopiaone.integration.customwf.application.service.dto.InstanceRow;
import com.ethiopiaone.integration.customwf.application.service.dto.ProcessRow;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfInstanceStatus;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDefinition;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstance;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfProcessModel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Read-only, Operate-style query surface over the custom engine's definitions
 * and instances: the Processes list (name / process id / version / counters),
 * the selectable flow nodes for the "Flow Node" filter, and filtered instance
 * lookups. No writes happen here — the engine owns lifecycle transitions.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomWfProcessQueryService {

    private final CustomWfDefinitionRepository definitionRepository;
    private final CustomWfInstanceRepository instanceRepository;
    private final CustomWfTokenRepository tokenRepository;
    private final CustomWfModelParser modelParser;

    /**
     * Operate-style Processes list: one row per deployed definition version.
     * All filters are optional; {@code flowNode} narrows to definitions whose
     * BPMN actually contains that element.
     */
    public List<ProcessRow> listProcesses(String name,
                                          Integer version,
                                          String flowNode,
                                          Boolean active,
                                          Boolean incidents) {
        List<CustomWfDefinition> definitions = definitionRepository.findAllDefinitions();
        List<CustomWfInstance> instances = instanceRepository.findAll();
        Map<String, CustomWfProcessModel> modelCache = new HashMap<>();
        List<ProcessRow> rows = new ArrayList<>();

        for (CustomWfDefinition def : definitions) {
            if (version != null && !version.equals(def.version())) {
                continue;
            }
            if (active != null && def.active() != active) {
                continue;
            }

            String processName = resolveProcessName(def, modelCache);
            if (name != null && !name.isBlank()
                    && !processName.toLowerCase(Locale.ROOT).contains(name.toLowerCase(Locale.ROOT))) {
                continue;
            }
            if (flowNode != null && !flowNode.isBlank()) {
                CustomWfProcessModel model = parse(def, modelCache);
                if (model == null || model.node(flowNode).isEmpty()) {
                    continue;
                }
            }

            long total = 0;
            long running = 0;
            long completed = 0;
            long incidentCount = 0;
            for (CustomWfInstance instance : instances) {
                if (!matchesDefinition(instance, def)) {
                    continue;
                }
                total++;
                CustomWfInstanceStatus status = instance.status();
                if (status == CustomWfInstanceStatus.ACTIVE
                        || status == CustomWfInstanceStatus.SUSPENDED
                        || status == CustomWfInstanceStatus.INCIDENT) {
                    running++;
                }
                if (status == CustomWfInstanceStatus.COMPLETED) {
                    completed++;
                }
                if (status == CustomWfInstanceStatus.INCIDENT) {
                    incidentCount++;
                }
            }
            if (Boolean.TRUE.equals(incidents) && incidentCount == 0) {
                continue;
            }

            rows.add(new ProcessRow(
                    def.id(),
                    def.definitionKey(),
                    def.definitionKey(),
                    processName,
                    def.name(),
                    def.version(),
                    def.active(),
                    String.valueOf(def.deployedAt()),
                    running,
                    completed,
                    total,
                    incidentCount));
        }

        rows.sort(Comparator
                .comparing(ProcessRow::processName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                .thenComparing(ProcessRow::version, Comparator.reverseOrder()));
        return rows;
    }

    /**
     * The flow nodes of the latest (active, else newest) version of a process,
     * used to populate the Operate "Flow Node" filter criterion.
     */
    public List<FlowNodeRow> listFlowNodes(String definitionKey) {
        CustomWfDefinition def = definitionRepository.findLatestActive(definitionKey)
                .orElseGet(() -> definitionRepository.findByDefinitionKey(definitionKey).stream()
                        .findFirst().orElse(null));
        if (def == null) {
            return List.of();
        }
        CustomWfProcessModel model = parse(def, new HashMap<>());
        if (model == null) {
            return List.of();
        }
        return model.nodes().values().stream()
                .map(node -> new FlowNodeRow(
                        node.id(),
                        node.name() == null ? "" : node.name(),
                        node.type().name(),
                        node.candidateGroups() == null ? "" : node.candidateGroups()))
                .toList();
    }

    /**
     * Global Process Dashboard counters across all custom-engine instances:
     * running (non-terminal), active, incident and suspended totals. Drives
     * the Operate-style "Running Process Instances in total" header plus the
     * "Active" and "With incidents" tiles.
     */
    public CustomWfProcessSummary summary() {
        long active = 0;
        long incident = 0;
        long suspended = 0;
        for (CustomWfInstance instance : instanceRepository.findAll()) {
            CustomWfInstanceStatus status = instance.status();
            if (status == CustomWfInstanceStatus.ACTIVE) {
                active++;
            } else if (status == CustomWfInstanceStatus.INCIDENT) {
                incident++;
            } else if (status == CustomWfInstanceStatus.SUSPENDED) {
                suspended++;
            }
        }
        return new CustomWfProcessSummary(active + incident + suspended, active, incident, suspended);
    }

    /** Instances filtered by process, version, one-or-more states and (optionally) a visited flow node. */
    public List<CustomWfInstance> findInstances(String definitionKey,
                                                Integer version,
                                                Collection<CustomWfInstanceStatus> statuses,
                                                String flowNode) {
        return instanceRepository.findAll().stream()
                .filter(i -> definitionKey == null || definitionKey.isBlank()
                        || definitionKey.equals(i.definitionKey()))
                .filter(i -> version == null || version.equals(i.definitionVersion()))
                .filter(i -> statuses == null || statuses.isEmpty() || statuses.contains(i.status()))
                .filter(i -> flowNode == null || flowNode.isBlank() || hasFlowNode(i, flowNode))
                .sorted(Comparator.comparing(CustomWfInstance::startedAt,
                        Comparator.nullsLast(Comparator.<java.time.LocalDateTime>naturalOrder())).reversed())
                .toList();
    }

    /**
     * Operate-style Process Instance table rows: {@link #findInstances} results
     * enriched with the resolved process name (BPMN process name -> definition
     * name -> definition key), ready for the "Name" column.
     */
    public List<InstanceRow> findInstanceRows(String definitionKey,
                                              Integer version,
                                              Collection<CustomWfInstanceStatus> statuses,
                                              String flowNode) {
        Map<String, CustomWfProcessModel> modelCache = new HashMap<>();
        Map<Long, String> nameCache = new HashMap<>();
        return findInstances(definitionKey, version, statuses, flowNode).stream()
                .map(i -> new InstanceRow(
                        i.instanceKey(),
                        nameCache.computeIfAbsent(i.definitionId(),
                                id -> definitionRepository.findById(id)
                                        .map(def -> resolveProcessName(def, modelCache))
                                        .orElse(i.definitionKey())),
                        i.definitionKey(),
                        i.definitionVersion(),
                        i.status().name(),
                        i.businessKey() == null ? "" : i.businessKey(),
                        String.valueOf(i.startedAt()),
                        i.endedAt() == null ? null : String.valueOf(i.endedAt())))
                .toList();
    }

    private boolean hasFlowNode(CustomWfInstance instance, String flowNode) {
        return tokenRepository.findByInstanceKey(instance.id()).stream()
                .anyMatch(token -> flowNode.equals(token.elementId()));
    }

    private boolean matchesDefinition(CustomWfInstance instance, CustomWfDefinition def) {
        return def.definitionKey().equals(instance.definitionKey())
                && Objects.equals(def.version(), instance.definitionVersion());
    }

    private String resolveProcessName(CustomWfDefinition def, Map<String, CustomWfProcessModel> cache) {
        CustomWfProcessModel model = parse(def, cache);
        if (model != null && model.processName() != null && !model.processName().isBlank()) {
            return model.processName();
        }
        if (def.name() != null && !def.name().isBlank()) {
            return def.name();
        }
        return def.definitionKey();
    }

    private CustomWfProcessModel parse(CustomWfDefinition def, Map<String, CustomWfProcessModel> cache) {
        String cacheKey = def.definitionKey() + "#" + def.version();
        if (cache.containsKey(cacheKey)) {
            return cache.get(cacheKey);
        }
        CustomWfProcessModel model = null;
        try {
            model = def.model() != null ? def.model()
                    : modelParser.parse(def.definitionKey(), def.bpmnXml());
        } catch (Exception e) {
            log.warn("Could not parse BPMN for '{}' v{}: {}", def.definitionKey(), def.version(), e.getMessage());
        }
        cache.put(cacheKey, model);
        return model;
    }
}
