package com.ethiopiaone.integration.customwf.engine;

import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDefinitionRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDraftRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfEventNotifier;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceTransitionRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfTaskRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfTokenRepository;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfInstanceStatus;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfTaskState;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfTokenState;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDefinition;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDraft;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstance;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstanceEvent;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstanceTransition;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfTask;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfToken;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfTokenEvent;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory stand-ins for the custom engine's persistence + push ports, so
 * {@link com.ethiopiaone.integration.customwf.application.service.CustomWorkflowEngineService}
 * can be exercised without Postgres, Spring or a deployed service.
 *
 * <p>Deliberately faithful to the production adapters where it matters:</p>
 * <ul>
 *   <li>{@code save} on a definition with a {@code null} id appends a new row
 *       (mirrors {@code CustomWfDefinitionAdapter} + {@code deploy}'s
 *       {@code version = max + 1}); a non-null id overwrites that row in place
 *       (mirrors JPA {@code save} on a detached entity).</li>
 *   <li>Reads return {@code model == null} for definitions, exactly like
 *       {@code CustomWfDefinitionAdapter.toDomain} — so {@code getModel} always
 *       re-parses from the stored {@code bpmn_xml}. This is what makes a mutated
 *       {@code bpmn_xml} visible to already-running instances.</li>
 *   <li>{@code findLatestActive} filters {@code active} and takes the highest
 *       version, like {@code findFirstByDefinitionKeyAndActiveTrueOrderByVersionDesc}.</li>
 * </ul>
 */
public final class InMemoryCustomWfPorts {

    private InMemoryCustomWfPorts() {
    }

    public static Definitions definitions() {
        return new Definitions();
    }

    public static Instances instances() {
        return new Instances();
    }

    public static Tokens tokens() {
        return new Tokens();
    }

    public static Tasks tasks() {
        return new Tasks();
    }

    public static Transitions transitions() {
        return new Transitions();
    }

    public static Drafts drafts() {
        return new Drafts();
    }

    public static final class Definitions implements CustomWfDefinitionRepository {

        private final AtomicLong seq = new AtomicLong();
        private final Map<Long, CustomWfDefinition> rows = new LinkedHashMap<>();

        @Override
        public CustomWfDefinition save(CustomWfDefinition d) {
            long id = d.id() == null ? seq.incrementAndGet() : d.id();
            CustomWfDefinition stored = new CustomWfDefinition(id, d.definitionKey(), d.name(),
                    d.version(), d.bpmnXml(), d.active(), d.deployedAt(), null);
            rows.put(id, stored);
            return stored;
        }

        @Override
        public Optional<CustomWfDefinition> findById(Long id) {
            return Optional.ofNullable(rows.get(id));
        }

        @Override
        public List<CustomWfDefinition> findByDefinitionKey(String definitionKey) {
            return rows.values().stream()
                    .filter(d -> d.definitionKey().equals(definitionKey))
                    .sorted(Comparator.comparing(CustomWfDefinition::version).reversed())
                    .toList();
        }

        @Override
        public Optional<CustomWfDefinition> findLatestActive(String definitionKey) {
            return findByDefinitionKey(definitionKey).stream().filter(CustomWfDefinition::active).findFirst();
        }

        @Override
        public List<CustomWfDefinition> findAllDefinitions() {
            return List.copyOf(rows.values());
        }

        @Override
        public void deleteById(Long id) {
            rows.remove(id);
        }
    }

    public static final class Instances implements CustomWfInstanceRepository {

        private final AtomicLong seq = new AtomicLong();
        private final Map<Long, CustomWfInstance> rows = new LinkedHashMap<>();

        @Override
        public CustomWfInstance save(CustomWfInstance i) {
            long id = i.id() == null ? seq.incrementAndGet() : i.id();
            CustomWfInstance stored = new CustomWfInstance(id, i.instanceKey(), i.definitionId(),
                    i.definitionKey(), i.definitionVersion(), i.businessKey(), i.status(), i.variables(),
                    i.startedAt(), i.endedAt(), i.incidentElementId(), i.incidentMessage(),
                    i.packageId());
            rows.put(id, stored);
            return stored;
        }

        @Override
        public Optional<CustomWfInstance> findById(Long id) {
            return Optional.ofNullable(rows.get(id));
        }

        @Override
        public Optional<CustomWfInstance> findByInstanceKey(String instanceKey) {
            return rows.values().stream().filter(i -> i.instanceKey().equals(instanceKey)).findFirst();
        }

        @Override
        public List<CustomWfInstance> findAll() {
            return List.copyOf(rows.values());
        }

        @Override
        public List<CustomWfInstance> findByStatus(CustomWfInstanceStatus status) {
            return rows.values().stream().filter(i -> i.status() == status).toList();
        }

        @Override
        public long countByDefinitionId(Long definitionId) {
            return rows.values().stream().filter(i -> definitionId.equals(i.definitionId())).count();
        }
    }

    public static final class Tokens implements CustomWfTokenRepository {

        private final AtomicLong seq = new AtomicLong();
        private final Map<Long, CustomWfToken> rows = new LinkedHashMap<>();

        @Override
        public CustomWfToken save(CustomWfToken t) {
            long id = t.id() == null ? seq.incrementAndGet() : t.id();
            CustomWfToken stored = new CustomWfToken(id, t.instanceId(), t.elementId(), t.elementType(),
                    t.taskName(), t.candidateGroups(), t.jobType(), t.state(), t.branchId(),
                    t.arrivedAt(), t.completedAt());
            rows.put(id, stored);
            return stored;
        }

        @Override
        public List<CustomWfToken> findByInstanceKey(Long instanceKey) {
            return rows.values().stream().filter(t -> instanceKey.equals(t.instanceId())).toList();
        }

        @Override
        public List<CustomWfToken> findByInstanceKeyAndState(Long instanceKey, CustomWfTokenState state) {
            return rows.values().stream()
                    .filter(t -> instanceKey.equals(t.instanceId()) && t.state() == state)
                    .toList();
        }

        @Override
        public Optional<CustomWfToken> findById(Long id) {
            return Optional.ofNullable(rows.get(id));
        }

        public List<String> elementTrace(Long instanceId) {
            List<String> trace = new ArrayList<>();
            for (CustomWfToken t : findByInstanceKey(instanceId)) {
                trace.add(t.elementId());
            }
            return trace;
        }
    }

    public static final class Tasks implements CustomWfTaskRepository {

        private final AtomicLong seq = new AtomicLong();
        private final Map<Long, CustomWfTask> rows = new LinkedHashMap<>();

        @Override
        public CustomWfTask save(CustomWfTask t) {
            long id = t.id() == null ? seq.incrementAndGet() : t.id();
            CustomWfTask stored = new CustomWfTask(id, t.instanceId(), t.tokenId(), t.elementId(),
                    t.taskName(), t.candidateGroups(), t.formId(), t.formKey(), t.assignee(), t.state(),
                    t.priority(), t.createdAt(), t.claimedAt(), t.completedAt());
            rows.put(id, stored);
            return stored;
        }

        @Override
        public Optional<CustomWfTask> findById(Long id) {
            return Optional.ofNullable(rows.get(id));
        }

        @Override
        public Optional<CustomWfTask> findByIdAndState(Long id, CustomWfTaskState state) {
            return findById(id).filter(t -> t.state() == state);
        }

        @Override
        public List<CustomWfTask> findByInstanceKeyAndState(Long instanceKey, CustomWfTaskState state) {
            return rows.values().stream()
                    .filter(t -> instanceKey.equals(t.instanceId()) && t.state() == state)
                    .toList();
        }

        @Override
        public List<CustomWfTask> findByState(CustomWfTaskState state) {
            return rows.values().stream().filter(t -> t.state() == state).toList();
        }

        @Override
        public List<CustomWfTask> findByInstanceKey(Long instanceKey) {
            return rows.values().stream().filter(t -> instanceKey.equals(t.instanceId())).toList();
        }

        @Override
        public List<CustomWfTask> findOpen() {
            return findByState(CustomWfTaskState.CREATED);
        }
    }

    public static final class Transitions implements CustomWfInstanceTransitionRepository {

        private final AtomicLong seq = new AtomicLong();
        private final Map<Long, CustomWfInstanceTransition> rows = new LinkedHashMap<>();

        @Override
        public CustomWfInstanceTransition save(CustomWfInstanceTransition t) {
            long id = t.id() == null ? seq.incrementAndGet() : t.id();
            CustomWfInstanceTransition stored = new CustomWfInstanceTransition(id, t.instanceKey(),
                    t.fromStatus(), t.toStatus(), t.transition(), t.elementId(), t.message(), t.occurredAt());
            rows.put(id, stored);
            return stored;
        }

        @Override
        public List<CustomWfInstanceTransition> findByInstanceKey(String instanceKey) {
            return rows.values().stream().filter(t -> t.instanceKey().equals(instanceKey)).toList();
        }

        @Override
        public Optional<CustomWfInstanceTransition> findById(Long id) {
            return Optional.ofNullable(rows.get(id));
        }
    }

    public static final class Drafts implements CustomWfDraftRepository {

        private final AtomicLong seq = new AtomicLong();
        private final Map<Long, CustomWfDraft> rows = new LinkedHashMap<>();

        @Override
        public CustomWfDraft save(CustomWfDraft d) {
            long id = d.id() == null ? seq.incrementAndGet() : d.id();
            CustomWfDraft stored = new CustomWfDraft(id, d.definitionKey(), d.name(), d.bpmnXml(),
                    d.deployedDefinitionId(), d.deployedVersion(), d.createdAt(), d.updatedAt());
            rows.put(id, stored);
            return stored;
        }

        @Override
        public Optional<CustomWfDraft> findById(Long id) {
            return Optional.ofNullable(rows.get(id));
        }

        @Override
        public List<CustomWfDraft> findByDefinitionKeyOrderByUpdatedAtDesc(String definitionKey) {
            return rows.values().stream()
                    .filter(d -> d.definitionKey().equals(definitionKey))
                    .sorted(Comparator.comparing(CustomWfDraft::updatedAt,
                            Comparator.nullsLast(Comparator.reverseOrder())))
                    .toList();
        }

        @Override
        public List<CustomWfDraft> findAll() {
            return List.copyOf(rows.values());
        }

        @Override
        public void deleteById(Long id) {
            rows.remove(id);
        }
    }

    /** Discards the SSE push channel; the tables are the source of truth in the test. */
    public static final class SilentNotifier implements CustomWfEventNotifier {

        @Override
        public void publish(CustomWfTokenEvent event) {
            // no-op
        }

        @Override
        public void publishInstance(CustomWfInstanceEvent event) {
            // no-op
        }

        @Override
        public void subscribe(String instanceKey, SseEmitter emitter) {
            // no-op
        }
    }
}
