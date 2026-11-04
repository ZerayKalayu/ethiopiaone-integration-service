package com.ethiopiaone.integration.customwf.application.service;

import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDefinitionRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDraftRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfEventNotifier;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceTransitionRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfModelParser;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfServiceTaskDispatcher;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfTaskRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfTokenRepository;
import com.ethiopiaone.integration.customwf.domain.CustomWfInstanceStateMachine;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfElementType;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfInstanceStatus;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfTokenState;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfTransitionType;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDefinition;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDraft;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfFlowNode;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstance;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstanceEvent;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstanceTransition;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfProcessModel;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfSequenceFlow;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfTask;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfToken;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfTokenEvent;
import com.ethiopiaone.integration.customwf.infrastructure.engine.evaluator.ConditionEvaluator;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.BpmnDiagramLayoutEngine;
import com.ethiopiaone.integration.infrastructure.email.TaskNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The custom workflow token engine. Drives a process instance forward by
 * consuming boolean {@code CustomWfToken}s: each element visit writes an ACTIVE
 * token row, and auto-advancing element types (start/end events, gateways,
 * service tasks) immediately replan the next token(s). User tasks suspend the
 * token until the task is completed. Parallel joins wait until every incoming
 * flow has delivered a token. v1 scope: no boundary/timer/multi-instance.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomWorkflowEngineService {

    private static final int MAX_STEPS = 500;

    private final CustomWfDefinitionRepository definitionRepository;
    private final CustomWfInstanceRepository instanceRepository;
    private final CustomWfTokenRepository tokenRepository;
    private final CustomWfTaskRepository taskRepository;
    private final CustomWfServiceTaskDispatcher serviceTaskDispatcher;
    private final CustomWfEventNotifier eventNotifier;
    private final CustomWfModelParser modelParser;
    private final CustomWfInstanceTransitionRepository transitionRepository;
    private final BpmnDiagramLayoutEngine diagramLayoutEngine;
    private final TaskNotificationService taskNotificationService;
    private final CustomWfDraftRepository draftRepository;

    // ---------- Definition lifecycle ----------

    @Transactional
    public CustomWfDefinition deploy(String definitionKey, String name, String bpmnXml) {
        String storedXml = diagramLayoutEngine.ensureDiagram(definitionKey, bpmnXml);
        CustomWfProcessModel model = modelParser.parse(definitionKey, storedXml);
        List<CustomWfDefinition> existing = definitionRepository.findByDefinitionKey(definitionKey);
        int version = existing.stream().mapToInt(CustomWfDefinition::version).max().orElse(0) + 1;

        CustomWfDefinition def = new CustomWfDefinition(
                null, definitionKey, name, version, storedXml, true, java.time.LocalDateTime.now(), null);
        def = definitionRepository.save(def).withModel(model);
        log.info("Custom engine: deployed definition '{}' version {} ({} nodes, {} flows)",
                definitionKey, version, model.nodes().size(), model.flows().size());
        return def;
    }

    /**
     * Saves the modeler's edited canvas as a working copy, in
     * {@code custom_wf_draft} <em>only</em>.
     *
     * <p>A deployed {@link CustomWfDefinition} row is append-only, so an edit can
     * never change the model that already-running instances are executing: every
     * engine step reloads it by the id the instance recorded
     * ({@code getModel(instance.definitionId())}), and the production adapter
     * hands back {@code model == null}, forcing a re-parse of the stored XML.
     * Publishing an edit is the separate {@link #deploy} step, which appends a
     * new version.</p>
     *
     * <p>Returns the <em>unchanged</em> deployed definition the draft was derived
     * from, so the caller still learns which version it branched off. Resolves the
     * target draft as "the most recently updated draft for this definition key,
     * or a new one" — {@code PUT /definitions/{id}} carries only a definition id,
     * so the newest working copy for that process is the one it addresses.</p>
     */
    @Transactional
    public CustomWfDefinition saveDraft(Long definitionId, String name, String bpmnXml) {
        CustomWfDefinition existing = definitionRepository.findById(definitionId)
                .orElseThrow(() -> new CustomWorkflowException("Definition not found: " + definitionId));

        String draftName = name == null || name.isBlank() ? existing.name() : name;

        // Validate before persisting so the modeler still gets immediate feedback
        // on a canvas the engine could never run. The parsed model is discarded:
        // only a deploy may produce one.
        diagramLayoutEngine.ensureDiagram(existing.definitionKey(), bpmnXml);
        modelParser.parse(existing.definitionKey(), bpmnXml);

        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        CustomWfDraft draft = draftRepository
                .findByDefinitionKeyOrderByUpdatedAtDesc(existing.definitionKey())
                .stream()
                .findFirst()
                .map(d -> d.withContent(draftName, bpmnXml, now))
                .orElseGet(() -> new CustomWfDraft(null, existing.definitionKey(), draftName, bpmnXml,
                        null, null, now, now));
        draft = draftRepository.save(draft);

        log.info("Custom engine: saved draft {} of '{}' (deployed v{} untouched); "
                + "deploy to publish a new version", draft.id(), existing.definitionKey(), existing.version());
        return existing;
    }

    /**
     * Deletes a definition — but only when no custom-engine instance references
     * it. Running/historical instances keep the definition row alive (Camunda
     * keeps deployed versions reachable for running instances too).
     */
    @Transactional
    public void deleteDefinition(Long definitionId) {
        CustomWfDefinition existing = definitionRepository.findById(definitionId)
                .orElseThrow(() -> new CustomWorkflowException("Definition not found: " + definitionId));
        long referencingInstances = instanceRepository.countByDefinitionId(definitionId);
        if (referencingInstances > 0) {
            throw new CustomWorkflowException("Cannot delete definition '" + existing.definitionKey()
                    + "' v" + existing.version() + ": still referenced by " + referencingInstances
                    + " instance(s)");
        }
        definitionRepository.deleteById(definitionId);
        log.info("Custom engine: deleted definition '{}' v{}", existing.definitionKey(), existing.version());
    }

    public CustomWfProcessModel getModel(Long definitionId) {
        CustomWfDefinition def = definitionRepository.findById(definitionId)
                .orElseThrow(() -> new CustomWorkflowException("Definition not found: " + definitionId));
        if (def.model() == null) {
            def = def.withModel(modelParser.parse(def.definitionKey(), def.bpmnXml()));
        }
        return def.model();
    }

    // ---------- Instance lifecycle ----------

    @Transactional
    public CustomWfInstance startInstance(Long definitionId, String businessKey, Map<String, Object> variables, Long packageId) {
        CustomWfDefinition def = definitionRepository.findById(definitionId)
                .orElseThrow(() -> new CustomWorkflowException("Definition not found: " + definitionId));
        if (!def.active()) {
            throw new CustomWorkflowException("Definition is inactive: " + def.definitionKey());
        }

        CustomWfInstance instance = CustomWfInstance.create(
                def.id(), def.definitionKey(), def.version(), businessKey,
                variables == null ? Map.of() : variables, packageId);
        instance = instanceRepository.save(instance);

        recordTransition(instance, null, CustomWfTransitionType.STARTED, null, null);

        CustomWfProcessModel model = getModel(def.id());
        tokenRepository.save(CustomWfToken.arrivedBy(instance.id(), model.startElementId(),
                CustomWfElementType.START_EVENT.name(), null, null, null, null));
        eventNotifier.publish(CustomWfTokenEvent.activated(
                instance.instanceKey(), model.startElementId(), CustomWfElementType.START_EVENT.name()));

        advance(instance, model);
        return instanceRepository.findById(instance.id()).orElse(instance);
    }

    @Transactional
    public CustomWfInstance terminateInstance(String instanceKey) {
        CustomWfInstance instance = instanceRepository.findByInstanceKey(instanceKey)
                .orElseThrow(() -> new CustomWorkflowException("Instance not found: " + instanceKey));
        if (isTerminal(instance.status())) {
            return instance;
        }
        cancelActiveTokens(instance);
        instance = withTerminalStatus(instance, CustomWfInstanceStatus.TERMINATED,
                CustomWfTransitionType.TERMINATED, null, null);
        log.info("Custom engine: instance {} terminated", instanceKey);
        return instance;
    }

    // ---------- Operate-style state transitions ----------

    /**
     * Explicitly cancels a running instance (Operate "Cancel instance"): every
     * active token is canceled and the instance moves to CANCELED.
     */
    @Transactional
    public CustomWfInstance cancelInstance(String instanceKey) {
        CustomWfInstance instance = instanceRepository.findByInstanceKey(instanceKey)
                .orElseThrow(() -> new CustomWorkflowException("Instance not found: " + instanceKey));
        if (isTerminal(instance.status())) {
            return instance;
        }
        cancelActiveTokens(instance);
        instance = withTerminalStatus(instance, CustomWfInstanceStatus.CANCELED,
                CustomWfTransitionType.CANCELED, null, null);
        log.info("Custom engine: instance {} canceled", instanceKey);
        return instance;
    }

    /**
     * Suspends a running (non-terminal) instance. While suspended, tasks cannot
     * be completed and auto-advance is blocked; {@link #resumeInstance} returns
     * it to ACTIVE.
     */
    @Transactional
    public CustomWfInstance suspendInstance(String instanceKey) {
        CustomWfInstance instance = instanceRepository.findByInstanceKey(instanceKey)
                .orElseThrow(() -> new CustomWorkflowException("Instance not found: " + instanceKey));
        if (isTerminal(instance.status()) || instance.status() == CustomWfInstanceStatus.SUSPENDED) {
            return instance;
        }
        instance = changeStatus(instance, CustomWfInstanceStatus.SUSPENDED,
                CustomWfTransitionType.SUSPENDED, null, null);
        eventNotifier.publishInstance(CustomWfInstanceEvent.of(instance.instanceKey(),
                CustomWfInstanceStatus.ACTIVE, CustomWfInstanceStatus.SUSPENDED,
                CustomWfTransitionType.SUSPENDED, null, null));
        log.info("Custom engine: instance {} suspended", instanceKey);
        return instance;
    }

    /**
     * Resumes a suspended instance back to ACTIVE.
     */
    @Transactional
    public CustomWfInstance resumeInstance(String instanceKey) {
        CustomWfInstance instance = instanceRepository.findByInstanceKey(instanceKey)
                .orElseThrow(() -> new CustomWorkflowException("Instance not found: " + instanceKey));
        if (instance.status() != CustomWfInstanceStatus.SUSPENDED) {
            return instance;
        }
        instance = changeStatus(instance, CustomWfInstanceStatus.ACTIVE,
                CustomWfTransitionType.RESUMED, null, null);
        eventNotifier.publishInstance(CustomWfInstanceEvent.of(instance.instanceKey(),
                CustomWfInstanceStatus.SUSPENDED, CustomWfInstanceStatus.ACTIVE,
                CustomWfTransitionType.RESUMED, null, null));

        CustomWfProcessModel model = getModel(instance.definitionId());
        advance(instance, model);
        return instanceRepository.findById(instance.id()).orElse(instance);
    }

    /**
     * Resolves a pending incident and re-dispatches the failed service task. The
     * instance moves from INCIDENT back to ACTIVE and (re)advances.
     */
    @Transactional
    public CustomWfInstance resolveIncident(String instanceKey) {
        CustomWfInstance instance = instanceRepository.findByInstanceKey(instanceKey)
                .orElseThrow(() -> new CustomWorkflowException("Instance not found: " + instanceKey));
        if (instance.status() != CustomWfInstanceStatus.INCIDENT) {
            return instance;
        }
        instance = changeStatus(instance.withStatusAndIncident(
                CustomWfInstanceStatus.ACTIVE, null, null),
                CustomWfInstanceStatus.ACTIVE, CustomWfTransitionType.INCIDENT_RESOLVED,
                instance.incidentElementId(), null);
        eventNotifier.publishInstance(CustomWfInstanceEvent.of(instance.instanceKey(),
                CustomWfInstanceStatus.INCIDENT, CustomWfInstanceStatus.ACTIVE,
                CustomWfTransitionType.INCIDENT_RESOLVED, null, null));

        // The token that raised the incident is still ACTIVE at the failed service
        // task; re-drive it so the dispatch can succeed on retry.
        CustomWfProcessModel model = getModel(instance.definitionId());
        advance(instance, model);
        return instanceRepository.findById(instance.id()).orElse(instance);
    }

    private boolean isTerminal(CustomWfInstanceStatus s) {
        return CustomWfInstanceStateMachine.isTerminal(s);
    }

    private void cancelActiveTokens(CustomWfInstance instance) {
        for (CustomWfToken t : tokenRepository.findByInstanceKey(instance.id())) {
            if (t.state() == CustomWfTokenState.ACTIVE) {
                tokenRepository.save(cancel(t));
                eventNotifier.publish(new CustomWfTokenEvent(instance.instanceKey(), t.elementId(),
                        t.elementType(), "CANCELED", java.time.LocalDateTime.now()));
            }
        }
    }

    /**
     * Applies a terminal status (COMPLETED/TERMINATED/CANCELED): sets endedAt and
     * publishes an instance-level transition event.
     */
    private CustomWfInstance withTerminalStatus(CustomWfInstance instance, CustomWfInstanceStatus status,
                                                CustomWfTransitionType type, String elementId, String message) {
        CustomWfInstanceStatus from = instance.status();
        CustomWfInstance next = new CustomWfInstance(
                instance.id(), instance.instanceKey(), instance.definitionId(), instance.definitionKey(),
                instance.definitionVersion(), instance.businessKey(), status, instance.variables(),
                instance.startedAt(), java.time.LocalDateTime.now(),
                null, null, instance.packageId());
        next = instanceRepository.save(next);
        recordTransition(next, from, type, elementId, message);
        eventNotifier.publishInstance(CustomWfInstanceEvent.of(instance.instanceKey(),
                from, status, type, elementId, message));
        return next;
    }

    private CustomWfInstance changeStatus(CustomWfInstance instance, CustomWfInstanceStatus status,
                                          CustomWfTransitionType type, String elementId, String message) {
        CustomWfInstanceStatus from = instance.status();
        CustomWfInstance next = instance.withStatus(status);
        next = instanceRepository.save(next);
        recordTransition(next, from, type, elementId, message);
        return next;
    }

    private void recordTransition(CustomWfInstance instance, CustomWfInstanceStatus from,
                                  CustomWfTransitionType type, String elementId, String message) {
        transitionRepository.save(CustomWfInstanceTransition.of(
                instance.instanceKey(),
                from,
                instance.status(),
                type,
                elementId,
                message));
        log.info("Custom engine: instance {} transition {} ({} -> {})", instance.instanceKey(), type,
                from == null ? "-" : from.name(), instance.status().name());
    }

    // ---------- User task ----------

    @Transactional
    public CustomWfTask claimTask(Long taskId, String assignee) {
        CustomWfTask task = taskRepository.findById(taskId)
                .orElseThrow(() -> new CustomWorkflowException("Task not found: " + taskId));
        if (task.state().name().equals("COMPLETED")) {
            throw new CustomWorkflowException("Task already completed: " + taskId);
        }
        CustomWfTask claimed = task.withAssigneed(assignee);
        taskRepository.save(claimed);
        log.info("Custom engine: task {} claimed by {}", taskId, assignee);
        return claimed;
    }

    @Transactional
    public CustomWfInstance completeTask(Long taskId) {
        return completeTask(taskId, Map.of());
    }

    @Transactional
    public CustomWfInstance completeTask(Long taskId, Map<String, Object> variables) {
        CustomWfTask task = taskRepository.findById(taskId)
                .orElseThrow(() -> new CustomWorkflowException("Task not found: " + taskId));

        CustomWfInstance instance = instanceRepository.findById(task.instanceId())
                .orElseThrow(() -> new CustomWorkflowException("Instance not found for task " + taskId));
        if (instance.status() != CustomWfInstanceStatus.ACTIVE) {
            throw new CustomWorkflowException("Instance not active for task " + taskId
                    + " (current state: " + instance.status().name() + ")");
        }

        if (variables != null && !variables.isEmpty()) {
            Map<String, Object> merged = new HashMap<>(instance.variables());
            merged.putAll(variables);
            instance = instanceRepository.save(instance.withVariables(merged));
        }

        CustomWfToken token = tokenRepository.findById(task.tokenId())
                .orElseThrow(() -> new CustomWorkflowException("Token not found for task " + taskId));

        taskRepository.save(task.withCompleted(task.assignee()));
        tokenRepository.save(token.withCompleted());
        eventNotifier.publish(CustomWfTokenEvent.completed(instance.instanceKey(),
                token.elementId(), token.elementType()));

        CustomWfProcessModel model = getModel(instance.definitionId());
        completeAndAdvance(instance, model, token, 0);
        return instanceRepository.findById(instance.id()).orElse(instance);
    }

    // ---------- Token advancement ----------

    private void advance(CustomWfInstance instance, CustomWfProcessModel model) {
        int guard = MAX_STEPS;
        while (guard-- > 0) {
            // If the instance moved off ACTIVE while advancing (suspend, incident),
            // stop driving any further tokens.
            CustomWfInstance fresh = instanceRepository.findById(instance.id()).orElse(instance);
            if (fresh.status() != CustomWfInstanceStatus.ACTIVE) {
                return;
            }
            List<CustomWfToken> active = tokenRepository.findByInstanceKeyAndState(
                    instance.id(), CustomWfTokenState.ACTIVE);
            if (active.isEmpty()) {
                finishIfNoActiveTokens(fresh);
                return;
            }
            boolean progressed = false;
            // Only auto-advance token types that can complete on their own.
            for (CustomWfToken token : active) {
                CustomWfFlowNode node = model.node(token.elementId())
                        .orElseThrow(() -> new CustomWorkflowException(
                                "Token at unknown element " + token.elementId()));
                if (node.type() == CustomWfElementType.USER_TASK) {
                    continue; // waiting for human
                }
                completeAndAdvance(instance, model, token, MAX_STEPS - guard);
                progressed = true;
                break;
            }
            if (!progressed) {
                return; // everything remaining is a user task
            }
        }
        throw new CustomWorkflowException("Token engine exceeded step budget for instance "
                + instance.instanceKey());
    }

    /**
     * Completes the given token (if still active) and routes successor tokens
     * until the next suspension point.
     */
    private void completeAndAdvance(CustomWfInstance instance, CustomWfProcessModel model,
                                    CustomWfToken token, int depth) {
        if (depth > MAX_STEPS) {
            throw new CustomWorkflowException("Runaway token advance in instance " + instance.instanceKey());
        }

        CustomWfFlowNode node = model.node(token.elementId())
                .orElseThrow(() -> new CustomWorkflowException("Unknown element " + token.elementId()));

        switch (node.type()) {
            case START_EVENT -> {
                tokenRepository.save(token.withCompleted());
                eventNotifier.publish(CustomWfTokenEvent.completed(instance.instanceKey(),
                        token.elementId(), token.elementType()));
                completeAndTake(instance, model, token, node, node.outgoingFlowIds(), depth);
            }
            case END_EVENT -> {
                tokenRepository.save(token.withCompleted());
                eventNotifier.publish(CustomWfTokenEvent.completed(instance.instanceKey(),
                        token.elementId(), token.elementType()));
                finishIfNoActiveTokens(instance);
            }
            case EXCLUSIVE_GATEWAY -> {
                try {
                    Map<String, Object> latestVars = instanceRepository.findById(instance.id())
                            .map(CustomWfInstance::variables).orElse(instance.variables());
                    String chosen = chooseOutgoingFlow(node, latestVars, model);
                    tokenRepository.save(token.withCompleted());
                    eventNotifier.publish(CustomWfTokenEvent.completed(instance.instanceKey(),
                            token.elementId(), token.elementType()));
                    List<String> route = List.of(chosen);
                    completeAndTake(instance, model, token, node, route, depth);
                } catch (RuntimeException ex) {
                    throw ex;
                }
            }
            case PARALLEL_GATEWAY -> handleParallelGateway(instance, model, token, node, depth);
            case SERVICE_TASK -> {
                Map<String, Object> result;
                // Dispatch on the latest persisted variables, not on the snapshot
                // this recursion carries: an earlier node in the same advance may
                // already have merged variables (a decision output, a simulation
                // result) that this task's topic reads.
                Map<String, Object> dispatchVars = instanceRepository.findById(instance.id())
                        .map(CustomWfInstance::variables)
                        .orElse(instance.variables());
                try {
                    result = serviceTaskDispatcher.dispatch(
                            instance.instanceKey(), node.id(), node.taskTopic(),
                            dispatchVars, node.customHeaders());
                } catch (RuntimeException ex) {
                    raiseIncident(instance, token, node,
                            "Service task '" + node.id() + "' failed: " + ex.getMessage());
                    return;
                }
                tokenRepository.save(token.withCompleted());
                eventNotifier.publish(CustomWfTokenEvent.completed(instance.instanceKey(),
                        token.elementId(), token.elementType()));
                if (result != null && !result.isEmpty()) {
                    // Re-read the latest persisted variables so parallel service
                    // tasks merge on top of each other instead of clobbering.
                    CustomWfInstance latest = instanceRepository.findById(instance.id()).orElse(instance);
                    Map<String, Object> merged = new HashMap<>(latest.variables());
                    merged.putAll(result);
                    instanceRepository.save(latest.withVariables(merged));
                }
                completeAndTake(instance, model, token, node, node.outgoingFlowIds(), depth);
            }
            case USER_TASK -> {
                // reached only from completeTask(): the token was already marked
                // completed there; route the successor tokens onward
                completeAndTake(instance, model, token, node, node.outgoingFlowIds(), depth);
            }
            default -> throw new CustomWorkflowException("Unsupported element " + node.type());
        }
    }

    private void completeAndTake(CustomWfInstance instance, CustomWfProcessModel model,
                                 CustomWfToken completedToken, CustomWfFlowNode node,
                                 List<String> flowIds, int depth) {
        for (String flowId : flowIds) {
            CustomWfSequenceFlow flow = model.flow(flowId)
                    .orElseThrow(() -> new CustomWorkflowException("Unknown flow " + flowId));
            takeToken(instance, model, flow, depth + 1);
        }
    }

    /**
     * Delivers a token onto the target of a sequence flow. If the target is a
     * user task, a task row is created and the token suspends there; otherwise
     * the token is created and immediately processed.
     */
    private void takeToken(CustomWfInstance instance, CustomWfProcessModel model,
                           CustomWfSequenceFlow flow, int depth) {
        CustomWfFlowNode target = model.node(flow.targetElementId())
                .orElseThrow(() -> new CustomWorkflowException(
                        "Flow " + flow.id() + " targets unknown element " + flow.targetElementId()));

        CustomWfToken token = CustomWfToken.arrivedBy(instance.id(), target.id(), target.type().name(),
                target.name(), target.candidateGroups(), target.taskTopic(), flow.id());
        token = tokenRepository.save(token);
        eventNotifier.publish(CustomWfTokenEvent.activated(
                instance.instanceKey(), target.id(), target.type().name()));

        switch (target.type()) {
            case USER_TASK -> {
                CustomWfTask task = CustomWfTask.create(instance.id(), token.id(),
                        target.id(), target.name(), target.candidateGroups(), target.formId(),
                        target.formKey());
                taskRepository.save(task);
                log.info("Custom engine: instance {} created user task '{}' ({})",
                        instance.instanceKey(), task.taskName(), task.id());
                notifyRoleHolders(target, instance);
            }
case PARALLEL_GATEWAY -> handleParallelGateway(instance, model, token, target, depth);
            default -> completeAndAdvance(instance, model, token, depth + 1);
        }
    }

    /**
     * Emails all active users holding the user task's required role (the first
     * candidate group) that a new task is pending. Wrapped in try/catch so an
     * email failure can never roll back task creation.
     */
    private void notifyRoleHolders(CustomWfFlowNode target, CustomWfInstance instance) {
        String candidateGroups = target.candidateGroups();
        if (candidateGroups == null || candidateGroups.isBlank()) {
            return;
        }
        String requiredRole = candidateGroups.split(",")[0].trim();
        if (requiredRole.isEmpty()) {
            return;
        }
        try {
            taskNotificationService.notifyRoleAssigned(
                    requiredRole,
                    target.name(),
                    instance.businessKey(),
                    null
            );
        } catch (Exception ex) {
            log.warn("Custom engine: task-assignment notification failed for instance {}: {}",
                    instance.instanceKey(), ex.getMessage());
        }
    }

    /**
     * Parallel gateway semantics: fork (1 in, N out) fires immediately with one
     * token per outgoing flow; join (N in, 1 out) waits until every incoming
     * flow has an ACTIVE token at the gateway, then fires once.
     */
    private void handleParallelGateway(CustomWfInstance instance, CustomWfProcessModel model,
                                       CustomWfToken token, CustomWfFlowNode node, int depth) {
        boolean isFork = node.incomingFlowIds().size() <= 1;

        List<CustomWfToken> waiting = tokenRepository.findByInstanceKeyAndState(
                instance.id(), CustomWfTokenState.ACTIVE).stream()
                .filter(t -> t.elementId().equals(node.id()))
                .toList();

        if (!isFork) {
            // Join: count how many distinct incoming flows have delivered a token.
            Set<String> arrivedIncoming = waiting.stream()
                    .map(CustomWfToken::branchId)
                    .filter(b -> b != null)
                    .collect(Collectors.toSet());
            boolean allIn = node.incomingFlowIds().stream().allMatch(arrivedIncoming::contains);
            if (!allIn) {
                return; // still waiting for remaining branches
            }
        }

        // Fire: complete every token currently waiting at the gateway.
        for (CustomWfToken t : waiting) {
            if (t.state() == CustomWfTokenState.ACTIVE) {
                tokenRepository.save(t.withCompleted());
                eventNotifier.publish(CustomWfTokenEvent.completed(
                        instance.instanceKey(), t.elementId(), t.elementType()));
            }
        }

        if (isFork) {
            for (String flowId : node.outgoingFlowIds()) {
                CustomWfSequenceFlow flow = model.flow(flowId).orElseThrow();
                takeToken(instance, model, flow, depth + 1);
            }
        } else {
            if (node.outgoingFlowIds().size() != 1) {
                throw new CustomWorkflowException(
                        "Parallel join '" + node.id() + "' must have exactly one outgoing flow");
            }
            CustomWfSequenceFlow flow = model.flow(node.outgoingFlowIds().get(0)).orElseThrow();
            takeToken(instance, model, flow, depth + 1);
        }
    }

    private String chooseOutgoingFlow(CustomWfFlowNode gateway, Map<String, Object> variables,
                                      CustomWfProcessModel model) {
        // Evaluate conditional outgoing flows in document order; first match wins
        List<String> outgoing = gateway.outgoingFlowIds();
        if (outgoing == null) {
            outgoing = List.of();
        }
        for (String flowId : outgoing) {
            CustomWfSequenceFlow flow = model.flow(flowId).orElseThrow();
            if (flow.defaultFlow()) {
                continue;
            }
            try {
                if (ConditionEvaluator.evaluate(flow.condition(), variables)) {
                    return flowId;
                }
            } catch (IllegalArgumentException ex) {
                // A condition references a variable that is not set: surface it
                // with gateway and flow context instead of a generic branch error.
                throw new CustomWorkflowException(
                        "Exclusive gateway '" + gateway.id() + "' flow '" + flow.id()
                                + "': " + ex.getMessage());
            }
        }
        // If none match, take the flow named by the gateway's BPMN default attribute
        if (gateway.defaultFlowId() != null && !gateway.defaultFlowId().isBlank()) {
            if (model.flow(gateway.defaultFlowId()).isPresent()) {
                return gateway.defaultFlowId();
            }
        }
        // Also check for default flow marked on sequence flow
        Optional<CustomWfSequenceFlow> defaults = outgoing.stream()
                .map(model::flow)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .filter(CustomWfSequenceFlow::defaultFlow)
                .findFirst();
        if (defaults.isPresent()) {
            return defaults.get().id();
        }
        // Before the generic "no matching branch" error, report any condition
        // variable that is missing from the instance variables, naming the
        // variable, the gateway, and the flow whose condition references it.
        for (String flowId : outgoing) {
            CustomWfSequenceFlow flow = model.flow(flowId).orElseThrow();
            if (flow.defaultFlow() || flow.condition() == null || flow.condition().isBlank()) {
                continue;
            }
            for (String ref : referencedVariables(flow.condition())) {
                if (variables == null || !variables.containsKey(ref)) {
                    throw new CustomWorkflowException(
                            "Exclusive gateway '" + gateway.id() + "' flow '" + flow.id()
                                    + "': condition variable '" + ref + "' is not set. "
                                    + "Available variables: " + variableNames(variables));
                }
            }
        }
        throw new CustomWorkflowException(
                "Exclusive gateway '" + gateway.id() + "' has no matching branch and no default flow");
    }

    private static Set<String> referencedVariables(String expression) {
        Set<String> vars = new LinkedHashSet<>();
        if (expression == null) {
            return vars;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("\\b([A-Za-z_][A-Za-z0-9_]*)\\b").matcher(expression);
        while (m.find()) {
            String name = m.group(1);
            if (!Set.of("and", "or", "not", "true", "false", "null").contains(name.toLowerCase())) {
                vars.add(name);
            }
        }
        return vars;
    }

    private static String variableNames(Map<String, Object> variables) {
        if (variables == null || variables.isEmpty()) {
            return "<none>";
        }
        return variables.keySet().stream().sorted()
                .collect(java.util.stream.Collectors.joining(", "));
    }

    private void finishIfNoActiveTokens(CustomWfInstance instance) {
        List<CustomWfToken> active = tokenRepository.findByInstanceKeyAndState(
                instance.id(), CustomWfTokenState.ACTIVE);
        if (active.isEmpty()) {
            // Every status change re-persists the whole instance row, including
            // its variable snapshot, so the snapshot this caller holds must be the
            // latest one. An instance that ran service tasks earlier in this same
            // advance (a business rule task publishing serviceFee, for example)
            // has variables merged and saved under a row this snapshot predates -
            // writing it back here would silently drop them.
            CustomWfInstance latest = instanceRepository.findById(instance.id()).orElse(instance);
            if (latest.status() == CustomWfInstanceStatus.ACTIVE) {
                withTerminalStatus(latest, CustomWfInstanceStatus.COMPLETED,
                        CustomWfTransitionType.COMPLETED, null, null);
                log.info("Custom engine: instance {} completed", latest.instanceKey());
            }
        }
    }

    /**
     * Jumps the instance into INCIDENT state after a service-task failure. The
     * token stays ACTIVE at the failed element so {@code resolveIncident} can
     * re-dispatch it.
     */
    private void raiseIncident(CustomWfInstance instance, CustomWfToken token,
                               CustomWfFlowNode node, String message) {
        // Same reason as finishIfNoActiveTokens: a service task can fail after an
        // earlier node in this advance already merged variables, and the status
        // write re-persists that stale snapshot.
        CustomWfInstance current = instanceRepository.findById(instance.id()).orElse(instance);
        CustomWfInstance next = current.withStatusAndIncident(
                CustomWfInstanceStatus.INCIDENT, node.id(), message);
        next = changeStatus(next, CustomWfInstanceStatus.INCIDENT,
                CustomWfTransitionType.INCIDENT, node.id(), message);
        eventNotifier.publishInstance(CustomWfInstanceEvent.of(instance.instanceKey(),
                CustomWfInstanceStatus.ACTIVE, CustomWfInstanceStatus.INCIDENT,
                CustomWfTransitionType.INCIDENT, node.id(), message));
        log.warn("Custom engine: instance {} entered INCIDENT at {}: {}",
                instance.instanceKey(), node.id(), message);
    }

    private CustomWfToken cancel(CustomWfToken token) {
        return new CustomWfToken(token.id(), token.instanceId(), token.elementId(),
                token.elementType(), token.taskName(), token.candidateGroups(), token.jobType(),
                CustomWfTokenState.CANCELED, token.branchId(), token.arrivedAt(), java.time.LocalDateTime.now());
    }
}
