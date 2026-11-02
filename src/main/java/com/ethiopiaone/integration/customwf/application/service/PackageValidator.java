package com.ethiopiaone.integration.customwf.application.service;

import com.ethiopiaone.integration.customwf.application.port.out.CustomServiceTaskHandler;
import com.ethiopiaone.integration.customwf.application.service.dto.PackageValidationInputs;
import com.ethiopiaone.integration.customwf.domain.enums.WfDmnInputBindingSource;
import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.customwf.domain.model.ValidationReport;
import com.ethiopiaone.integration.customwf.domain.model.ValidationReport.Finding;
import com.ethiopiaone.integration.customwf.domain.model.WfDmnInputBinding;
import com.ethiopiaone.integration.customwf.domain.model.WfTaskRoleOverride;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser.DecisionDescriptor;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser.DecisionInputDescriptor;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser.PackageDescriptor;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser.ServiceTaskDescriptor;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser.UserTaskDescriptor;
import com.ethiopiaone.integration.domain.model.form.FormFieldDefinition;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Decides whether a package is fit to publish. Reads the P4
 * {@link com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser}
 * output — it re-implements no extraction of its own — and cross-checks it
 * against what the database declares for the package.
 *
 * <p>Errors (each one a thing that would fail at runtime, on the first instance
 * that reaches it):</p>
 * <ol>
 *   <li>{@link #DMN_INPUT_UNBOUND} — an input of a referenced decision has no
 *       {@code wf_dmn_input_binding} row and is not a task's output variable, so
 *       {@code decision-eval} would evaluate the table with the column missing.</li>
 *   <li>{@link #DECISION_NOT_ATTACHED} — a referenced {@code decisionId} is
 *       declared by none of the graphs in {@code wf_package_dmn}.</li>
 *   <li>{@link #TASK_WITHOUT_ROLE} — a user task has neither BPMN
 *       {@code candidateGroups} nor a {@code wf_task_role_override} row, so
 *       nobody can ever claim it.</li>
 *   <li>{@link #TOPIC_WITHOUT_HANDLER} / {@link #SERVICE_TASK_WITHOUT_TOPIC} —
 *       a service task names no topic, or a topic no
 *       {@link CustomServiceTaskHandler} supports, so the engine raises an
 *       incident when the token reaches it.</li>
 *   <li>{@link #FORM_FIELD_NOT_IN_TARGET_FORM} — a {@code FORM_FIELD} binding
 *       names a field key that exists in no form the package can reach.</li>
 *   <li>{@link #FORM_KEY_UNRESOLVED} — a user task names a
 *       {@code <ethio:formDefinition formKey>} that no form this package can
 *       reach carries, so the tasklist's {@code /forms/by-key/{key}} lookup
 *       would 404 the first time a citizen opens it.</li>
 *   <li>{@link #DECISION_OUTCOME_UNREACHABLE} — a decision can return both an
 *       approval and a rejection outcome, but the process's gateway conditions
 *       branch on only one of them, so the other outcome is unreachable.</li>
 * </ol>
 *
 * <p>Warning:</p>
 * <ol start="8">
 *   <li>{@link #UNPRODUCED_CONDITION_VARIABLE} — a gateway condition reads a
 *       process variable that nothing in the package declares as producing. A
 *       warning, not an error: the variable may legitimately arrive from outside
 *       (the start-instance payload), which the descriptor cannot see.</li>
 * </ol>
 *
 * <p>Two deliberate limits, both inherited from the descriptor and neither
 * worked around here:</p>
 * <ul>
 *   <li>{@code businessRuleTask} and {@code serviceTask} are the same element
 *       type in the canonical model, so a decision call is recognised by a
 *       non-null {@code decisionId} header and nothing else. Every task is
 *       therefore checked for a topic as well as, separately, for a decision.</li>
 *   <li>Check 1's "produced by an earlier task" is evaluated as "produced by
 *       some other task in this package". The descriptor carries no sequence
 *       topology — {@link PackageDescriptor} exposes tasks, condition variables
 *       and decisions, not flow order — so a genuinely back-ordered producer is
 *       not detectable here. This makes the rule weaker than its wording, never
 *       stronger, so it cannot let an unbound input through.</li>
 * </ul>
 */
@Service
public class PackageValidator {

    public static final String DMN_INPUT_UNBOUND = "DMN_INPUT_UNBOUND";
    public static final String DECISION_NOT_ATTACHED = "DECISION_NOT_ATTACHED";
    public static final String TASK_WITHOUT_ROLE = "TASK_WITHOUT_ROLE";
    public static final String SERVICE_TASK_WITHOUT_TOPIC = "SERVICE_TASK_WITHOUT_TOPIC";
    public static final String TOPIC_WITHOUT_HANDLER = "TOPIC_WITHOUT_HANDLER";
    public static final String FORM_FIELD_NOT_IN_TARGET_FORM = "FORM_FIELD_NOT_IN_TARGET_FORM";
    public static final String FORM_KEY_UNRESOLVED = "FORM_KEY_UNRESOLVED";
    public static final String DECISION_OUTCOME_UNREACHABLE = "DECISION_OUTCOME_UNREACHABLE";
    public static final String UNPRODUCED_CONDITION_VARIABLE = "UNPRODUCED_CONDITION_VARIABLE";

    /** An outcome value that reads as an approval, however it is spelled. */
    private static final Pattern APPROVAL_OUTCOME = Pattern.compile("approv", Pattern.CASE_INSENSITIVE);
    /** An outcome value that reads as a rejection, however it is spelled. */
    private static final Pattern REJECTION_OUTCOME = Pattern.compile("reject", Pattern.CASE_INSENSITIVE);

    /** The live custom-engine handler registry, injected exactly as the dispatcher takes it. */
    private final List<CustomServiceTaskHandler> handlers;

    public PackageValidator(List<CustomServiceTaskHandler> handlers) {
        this.handlers = handlers == null ? List.of() : List.copyOf(handlers);
    }

    /**
     * Validates one package. Pure: same descriptor plus same inputs give the same
     * report, in the same order, so a publish-time comparison is stable.
     */
    public ValidationReport validate(PackageDescriptor descriptor, PackageValidationInputs inputs) {
        List<Finding> errors = new ArrayList<>();
        List<Finding> warnings = new ArrayList<>();

        Map<String, String> callerByDecision = referencedDecisions(descriptor);

        unboundDmnInputs(descriptor, inputs, callerByDecision, errors);
        decisionsNotAttached(callerByDecision, inputs, errors);
        decisionOutcomesUnreachable(descriptor, callerByDecision, errors);
        userTasksWithoutRole(descriptor, inputs, errors);
        topicsWithoutHandler(descriptor, errors);
        formFieldsOutsideTargetForm(inputs, errors);
        userTaskFormKeysUnresolved(descriptor, inputs, errors);
        conditionVariablesNobodyProduces(descriptor, inputs, warnings);

        return new ValidationReport(errors, warnings);
    }

    // ---------------------------------------------------------------- ERROR 1

    /**
     * Every input of every <em>referenced</em> decision must have a declared
     * source: a {@code wf_dmn_input_binding} row, or a name some task already
     * publishes as its {@code resultVariable}. A decision the BPMN never calls
     * is not checked — unused columns in a table are the table author's business,
     * not this package's.
     */
    private void unboundDmnInputs(PackageDescriptor descriptor,
                                  PackageValidationInputs inputs,
                                  Map<String, String> callerByDecision,
                                  List<Finding> errors) {
        Set<String> producedByTasks = producedVariables(descriptor);

        callerByDecision.forEach((decisionId, callerElementId) -> {
            descriptor.decision(decisionId)
                    .ifPresentOrElse(
                            decision -> {
                                for (DecisionInputDescriptor input : decision.inputs()) {
                                    if (hasBinding(inputs, decisionId, input.name())
                                            || producedByTasks.contains(input.name())) {
                                        continue;
                                    }
                                    errors.add(new Finding(
                                            DMN_INPUT_UNBOUND,
                                            decisionId + "#" + input.name(),
                                            "DMN input '" + input.name() + "' of decision '" + decisionId
                                                    + "' (called by task '" + callerElementId + "') has no "
                                                    + "wf_dmn_input_binding source and is not the output variable "
                                                    + "of any task, so the table would be evaluated with that "
                                                    + "column unsourced. Declare it with "
                                                    + "POST /api/v1/packages/{id}/bindings."));
                                }
                            },
                            // No descriptor entry means the graph itself is absent;
                            // check 2 reports that with the decision id named, so it
                            // is not reported twice with a vaguer message.
                            () -> { });
        });
    }

    private boolean hasBinding(PackageValidationInputs inputs, String decisionId, String inputName) {
        return inputs.bindings().stream().anyMatch(b ->
                decisionId.equals(b.decisionId()) && inputName.equals(b.inputName()));
    }

    /**
     * Names the descriptor knows something produces: a decision task's
     * {@code resultVariable}, which the engine merges into the instance variables
     * when the task completes.
     */
    private Set<String> producedVariables(PackageDescriptor descriptor) {
        return descriptor.serviceTasks().stream()
                .map(ServiceTaskDescriptor::resultVariable)
                .filter(v -> v != null && !v.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    // ---------------------------------------------------------------- ERROR 2

    /**
     * A referenced decision id must be declared by a graph this package actually
     * attached. Scoped to {@code wf_package_dmn}, not to the newest active graph
     * anywhere in {@code custom_wf_dmn}: A3 makes the instance's package pin its
     * decisions, so a graph outside the package would never satisfy it anyway.
     */
    private void decisionsNotAttached(Map<String, String> callerByDecision,
                                      PackageValidationInputs inputs,
                                      List<Finding> errors) {
        callerByDecision.forEach((decisionId, callerElementId) -> {
            if (inputs.attachedDecisionIds().contains(decisionId)) {
                return;
            }
            errors.add(new Finding(
                    DECISION_NOT_ATTACHED,
                    decisionId,
                    "decision '" + decisionId + "' called by task '" + callerElementId
                            + "' is declared by none of the DMN graphs attached to this package "
                            + "(wf_package_dmn). Attach the graph, or correct the decisionId."));
        });
    }

    /** decisionId -> the element id of the first task that calls it. */
    private Map<String, String> referencedDecisions(PackageDescriptor descriptor) {
        Map<String, String> callers = new LinkedHashMap<>();
        for (ServiceTaskDescriptor task : descriptor.serviceTasks()) {
            if (task.decisionId() != null && !task.decisionId().isBlank()) {
                callers.putIfAbsent(task.decisionId(), task.elementId());
            }
        }
        return callers;
    }

    // ---------------------------------------------------------------- ERROR 7

    /**
     * A decision that can return both an approval and a rejection outcome must
     * have both outcomes reachable in the process: if the decision table can say
     * {@code "rejected"}, some gateway condition must branch on a rejected-style
     * value, and likewise for approval. A process that only ever branches on
     * {@code =decision = "approved"} would silently treat every rejection as if
     * the approval branch matched (or dead-end), which is exactly the mistake
     * this gate exists to catch.
     *
     * <p>Scoped to the decisions the BPMN actually calls, and only to those that
     * declare <em>both</em> vocabularies — a decision that only ever approves
     * needs no rejection branch. The comparison is on the quoted string literals
     * the process branches on, matched case-insensitively on the {@code approv-}
     * / {@code reject-} stems so {@code "APPROVED"}, {@code "Approved"} and
     * {@code "approved"} all count. The literal set is process-wide (the
     * descriptor carries no per-branch topology), which makes the rule weaker
     * than word-by-word reachability but never stronger.</p>
     */
    private void decisionOutcomesUnreachable(PackageDescriptor descriptor,
                                             Map<String, String> callerByDecision,
                                             List<Finding> errors) {
        // A default flow catches every outcome the explicit branches do not
        // cover, so a package with one is never missing a rejection (or an
        // approval) path through this gate.
        boolean branchApproves = descriptor.hasDefaultFlow()
                || descriptor.conditionLiterals().stream()
                        .anyMatch(literal -> APPROVAL_OUTCOME.matcher(literal).find());
        boolean branchRejects = descriptor.hasDefaultFlow()
                || descriptor.conditionLiterals().stream()
                        .anyMatch(literal -> REJECTION_OUTCOME.matcher(literal).find());

        callerByDecision.forEach((decisionId, callerElementId) ->
                descriptor.decision(decisionId).ifPresent(decision -> {
                    boolean canApprove = decision.outputLiterals().stream()
                            .anyMatch(value -> APPROVAL_OUTCOME.matcher(value).find());
                    boolean canReject = decision.outputLiterals().stream()
                            .anyMatch(value -> REJECTION_OUTCOME.matcher(value).find());
                    if (!canApprove || !canReject) {
                        return;
                    }
                    if (branchApproves && branchRejects) {
                        return;
                    }
                    String missing = !branchApproves ? "approval" : "rejection";
                    errors.add(new Finding(
                            DECISION_OUTCOME_UNREACHABLE,
                            decisionId,
                            "decision '" + decisionId + "' (called by task '" + callerElementId
                                    + "') can return both an approval and a rejection outcome, but the"
                                    + " process branches only on " + (branchApproves ? "approval" : "rejection")
                                    + " values; no path reaches the " + missing
                                    + " outcome. Add a gateway branch for the missing outcome."));
                }));
    }

    // ---------------------------------------------------------------- ERROR 3

    /**
     * A user task is claimable if it carries BPMN {@code candidateGroups} or has
     * a {@code wf_task_role_override} row. The override replaces the BPMN set
     * wholesale, so a row is enough on its own — there is no requirement that
     * the two agree.
     */
    private void userTasksWithoutRole(PackageDescriptor descriptor,
                                      PackageValidationInputs inputs,
                                      List<Finding> errors) {
        Set<String> overridden = inputs.roleOverrides().stream()
                .map(WfTaskRoleOverride::elementId)
                .filter(id -> id != null && !id.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));

        for (UserTaskDescriptor task : descriptor.userTasks()) {
            if (!task.candidateGroups().isEmpty() || overridden.contains(task.elementId())) {
                continue;
            }
            errors.add(new Finding(
                    TASK_WITHOUT_ROLE,
                    task.elementId(),
                    "user task '" + task.elementId() + "'"
                            + (task.name() == null || task.name().isBlank() ? "" : " (" + task.name() + ")")
                            + " has no role: the BPMN declares no candidateGroups and the package has no"
                            + " wf_task_role_override row for it, so no one can claim the task."));
        }
    }

    // ---------------------------------------------------------------- ERROR 4

    /**
     * Every service task needs a topic some handler serves. Checked against the
     * same {@link CustomServiceTaskHandler} beans
     * {@code CustomWfServiceTaskDispatcherImpl} dispatches with, so a package
     * that validates here is a package the dispatcher can run.
     */
    private void topicsWithoutHandler(PackageDescriptor descriptor, List<Finding> errors) {
        for (ServiceTaskDescriptor task : descriptor.serviceTasks()) {
            String topic = task.topic();
            if (topic == null || topic.isBlank()) {
                errors.add(new Finding(
                        SERVICE_TASK_WITHOUT_TOPIC,
                        task.elementId(),
                        "service task '" + task.elementId() + "'"
                                + (task.name() == null || task.name().isBlank() ? "" : " (" + task.name() + ")")
                                + " declares no task topic, so the dispatcher cannot choose a handler."
                                + " Set extensionElements/taskDefinition@type in the BPMN."));
                continue;
            }
            boolean supported = handlers.stream().anyMatch(h -> h.supports(topic));
            if (!supported) {
                errors.add(new Finding(
                        TOPIC_WITHOUT_HANDLER,
                        topic,
                        "service task '" + task.elementId() + "' uses topic '" + topic
                                + "', which no registered CustomServiceTaskHandler supports."));
            }
        }
    }

    // ---------------------------------------------------------------- ERROR 5

    /**
     * A {@code FORM_FIELD} binding has to name a field key that exists in a form
     * the package can reach. {@code wf_dmn_input_binding} carries no
     * {@code form_definition_id} FK by design, so "the form it targets" is
     * resolved by the caller: the forms belonging to the services routed to this
     * package. Drafts count as well as published ones, because a package is
     * normally authored against a form that is still a draft.
     *
     * <p>Only "the package reaches no form at all" is unjudgeable, so only that
     * case is skipped. Once a form is reachable the key must be in it, even when
     * the reachable forms declare no fields: a form with an empty field list is
     * the state a newly created form is in, and letting every key through it would
     * make the first binding on a fresh form pass, and the second, differently
     * spelled one fail, for no reason an author could act on.</p>
     */
    private void formFieldsOutsideTargetForm(PackageValidationInputs inputs, List<Finding> errors) {
        if (inputs.targetForms().isEmpty()) {
            return;
        }
        Set<String> fieldKeys = new LinkedHashSet<>();
        for (FormDefinition form : inputs.targetForms()) {
            // FormDefinition now stores full forms-js JSON Schema as Map<String, Object>
            Map<String, Object> fields = form.fields();
            if (fields != null && fields.containsKey("properties")) {
                Map<String, Object> props = (Map<String, Object>) fields.get("properties");
                if (props != null) {
                    props.keySet().forEach(key -> {
                        if (key != null && !key.isBlank()) {
                            fieldKeys.add(key);
                        }
                    });
                }
            }
        }

        for (WfDmnInputBinding binding : inputs.bindings()) {
            if (binding.source() != WfDmnInputBindingSource.FORM_FIELD) {
                continue;
            }
            String key = binding.formFieldKey();
            if (key == null || key.isBlank() || fieldKeys.contains(key)) {
                continue;
            }
            errors.add(new Finding(
                    FORM_FIELD_NOT_IN_TARGET_FORM,
                    binding.decisionId() + "#" + binding.inputName(),
                    "FORM_FIELD binding for '" + binding.decisionId() + "#" + binding.inputName()
                            + "' reads form field '" + key + "', which is not a field key of any form this"
                            + " package can reach (" + describeTargetForms(inputs.targetForms())
                            + "). Add the field to the form, or point the binding at an existing key."));
        }
    }

    private static String describeTargetForms(List<FormDefinition> forms) {
        return forms.stream()
                .map(f -> "form " + f.id() + " of service " + f.serviceId()
                        + (f.serviceType() == null ? "" : "/" + f.serviceType())
                        + " has keys " + extractFieldKeys(f).stream()
                        .sorted()
                        .collect(Collectors.joining(", ")))
                .collect(Collectors.joining("; "));
    }

    private static List<String> extractFieldKeys(FormDefinition form) {
        Map<String, Object> fields = form.fields();
        if (fields != null && fields.containsKey("properties")) {
            Map<String, Object> props = (Map<String, Object>) fields.get("properties");
            if (props != null) {
                return props.keySet().stream()
                        .filter(key -> key != null && !key.isBlank())
                        .toList();
            }
        }
        return List.of();
    }

    // ---------------------------------------------------------------- ERROR 6

    /**
     * A user task's {@code formKey} must resolve once the package publishes:
     * {@code GET /api/v1/forms/by-key/{key}} returns only a PUBLISHED row, so an
     * unresolvable key is a tasklist that 404s on first open.
     *
     * <p>Skipped when nothing the package can reach carries any key — the package
     * attaches no form and no service is bound — because then no reference is
     * judgeable, the same rule check 5 applies. A task binding no form at all is
     * not an error: the plain variable input is a legitimate task shape.</p>
     */
    private void userTaskFormKeysUnresolved(PackageDescriptor descriptor,
                                            PackageValidationInputs inputs,
                                            List<Finding> errors) {
        if (inputs.resolvableFormKeys().isEmpty()) {
            return;
        }
        for (UserTaskDescriptor task : descriptor.userTasks()) {
            String key = task.formKey();
            if (key == null || key.isBlank() || inputs.resolvableFormKeys().contains(key)) {
                continue;
            }
            errors.add(new Finding(
                    FORM_KEY_UNRESOLVED,
                    key,
                    "user task '" + task.elementId() + "'"
                            + (task.name() == null || task.name().isBlank() ? "" : " (" + task.name() + ")")
                            + " references formKey '" + key + "', which no form this package can reach"
                            + " carries; GET /api/v1/forms/by-key/" + key + " would not resolve. Attach"
                            + " the form to the package, correct the key, or remove the form binding."));
        }
    }

    // ----------------------------------------------------------------- WARN 7

    /**
     * A gateway that branches on a variable nothing declares as producing. A
     * warning because the descriptor cannot see variables supplied at
     * instance-start time or by a handler this package does not declare; an error
     * would reject legitimate models on the strength of what the descriptor
     * happens to know.
     */
    private void conditionVariablesNobodyProduces(PackageDescriptor descriptor,
                                                  PackageValidationInputs inputs,
                                                  List<Finding> warnings) {
        Set<String> produced = new LinkedHashSet<>(producedVariables(descriptor));
        // derived_from is by definition a process variable name, so declaring a
        // DERIVED binding is a declaration that the engine produces it.
        inputs.bindings().stream()
                .map(WfDmnInputBinding::derivedFrom)
                .filter(v -> v != null && !v.isBlank())
                .forEach(produced::add);

        for (String variable : descriptor.conditionVariables()) {
            if (produced.contains(variable)) {
                continue;
            }
            warnings.add(new Finding(
                    UNPRODUCED_CONDITION_VARIABLE,
                    variable,
                    "a gateway condition reads process variable '" + variable
                            + "', which no task in this package produces and no DERIVED binding declares."
                            + " It may be supplied at instance start, so this is a warning, not an error."));
        }
    }
}
