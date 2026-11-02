package com.ethiopiaone.integration.customwf.infrastructure.engine.parser;

import com.ethiopiaone.integration.customwf.domain.dmn.DmnDecision;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnDecisionRequirements;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnDecisionTable;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnHitPolicy;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnInputClause;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnOutputClause;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnRule;
import com.ethiopiaone.integration.customwf.domain.enums.CustomWfElementType;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfFlowNode;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfProcessModel;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfSequenceFlow;
import com.ethiopiaone.integration.customwf.infrastructure.engine.dmn.parser.DmnXmlParser;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Read-only description of a workflow package: one BPMN plus the DMN documents it
 * depends on, turned into the task/role/decision surface a package row has to
 * declare. Nothing here touches the database - the descriptor is computed from
 * the XML on every call, which is what Platform Rule 2 requires (the models are
 * the source of truth for task names, roles and decision references).
 *
 * <p>The BPMN side deliberately does not re-implement any extraction. It calls
 * {@link BpmnXmlParser#parse(String, String)} and reads the canonical model, so
 * {@code candidateGroups} comes from the single read at
 * {@code BpmnXmlParser.java:150} and {@code calledDecision} from
 * {@code BpmnXmlParser.java:156-174} (which publishes {@code decisionId} and
 * {@code resultVariable} as task headers). The DMN side calls
 * {@link DmnXmlParser#parse(String)} for the same reason.
 *
 * <p>Two deliberate limits:
 * <ul>
 *   <li>{@code businessRuleTask} is folded into {@link CustomWfElementType#SERVICE_TASK}
 *       by {@code BpmnXmlParser.NODE_TYPES} (line 43), so a business-rule task is
 *       not distinguishable from a service task in the canonical model. Both land
 *       in {@code serviceTasks}; a decision call is identified by its
 *       {@code decisionId} header, not by element type.</li>
 *   <li>Candidate values are the distinct unary-test literals of an input column.
 *       They are the vocabulary the table accepts, not a rule dump: which
 *       combination prices which amount is deliberately not reproduced here.</li>
 * </ul>
 */
@Component
public class PackageDescriptorParser {

    private static final String HEADER_DECISION_ID = "decisionId";
    private static final String HEADER_RESULT_VARIABLE = "resultVariable";

    private static final Pattern QUOTED_LITERAL = Pattern.compile("\"[^\"]*\"");
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Set<String> FEEL_KEYWORDS =
            Set.of("and", "or", "not", "true", "false", "null");

    private final BpmnXmlParser bpmnXmlParser;
    private final DmnXmlParser dmnXmlParser;

    public PackageDescriptorParser(BpmnXmlParser bpmnXmlParser, DmnXmlParser dmnXmlParser) {
        this.bpmnXmlParser = bpmnXmlParser;
        this.dmnXmlParser = dmnXmlParser;
    }

    /**
     * Describes one package. {@code dmnXmls} may be null or empty, in which case
     * the descriptor simply carries no decisions; a DMN that fails to parse is
     * propagated, never swallowed.
     */
    public PackageDescriptor parse(String definitionKey, String bpmnXml, List<String> dmnXmls) {
        CustomWfProcessModel model = bpmnXmlParser.parse(definitionKey, bpmnXml);

        List<UserTaskDescriptor> userTasks = new ArrayList<>();
        List<ServiceTaskDescriptor> serviceTasks = new ArrayList<>();
        for (CustomWfFlowNode node : model.nodes().values()) {
            if (node.type() == CustomWfElementType.USER_TASK) {
                userTasks.add(new UserTaskDescriptor(
                        node.id(), node.name(), candidateGroups(node.candidateGroups()), node.formKey()));
            } else if (node.type() == CustomWfElementType.SERVICE_TASK) {
                serviceTasks.add(new ServiceTaskDescriptor(
                        node.id(),
                        node.name(),
                        node.taskTopic(),
                        node.customHeaders().get(HEADER_DECISION_ID),
                        node.customHeaders().get(HEADER_RESULT_VARIABLE)));
            }
        }

        return new PackageDescriptor(
                definitionKey,
                model.processId(),
                model.processName(),
                sortedByElementId(userTasks, UserTaskDescriptor::elementId),
                sortedByElementId(serviceTasks, ServiceTaskDescriptor::elementId),
                conditionVariables(model),
                conditionLiterals(model),
                decisions(dmnXmls),
                model.flows().values().stream().anyMatch(CustomWfSequenceFlow::defaultFlow));
    }

    private static <T> List<T> sortedByElementId(List<T> tasks, Function<T, String> elementId) {
        return tasks.stream()
                .sorted(Comparator.comparing(elementId))
                .toList();
    }

    /**
     * Splits the raw {@code candidateGroups} attribute into individual roles.
     * The raw string is {@code "ROLE_A, ROLE_B"} on the {@code <ethio:userTask>}
     * element; a task claimable by several groups needs one value per group, not
     * one comma-joined string, so the split happens here and the attribute value
     * itself is not carried any further.
     */
    private static List<String> candidateGroups(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<String> roles = new ArrayList<>();
        for (String part : raw.split(",")) {
            String role = part.trim();
            if (!role.isEmpty()) {
                roles.add(role);
            }
        }
        return List.copyOf(roles);
    }

    /**
     * Every process variable the sequence-flow conditions reference. Quoted
     * literals are removed first so a gateway branch such as
     * {@code =rejectPermanently = false and returnTo = "REVIEW"} contributes
     * {@code rejectPermanently} and {@code returnTo} and not {@code REVIEW}.
     * FEEL keywords and the boolean/null literals are not variables.
     */
    private static List<String> conditionVariables(CustomWfProcessModel model) {
        Set<String> names = new TreeSet<>();
        for (CustomWfSequenceFlow flow : model.flows().values()) {
            collectIdentifiers(flow.condition(), names);
        }
        return List.copyOf(names);
    }

    /**
     * Every quoted string literal a sequence-flow condition compares against,
     * de-duplicated and sorted. This is the outcome vocabulary the process
     * branches on: {@code =decision = "approved"} contributes {@code approved}.
     * It is the opposite projection of {@link #conditionVariables}, which drops
     * exactly these literals so a variable name is never confused with a value.
     */
    private static List<String> conditionLiterals(CustomWfProcessModel model) {
        Set<String> literals = new TreeSet<>();
        for (CustomWfSequenceFlow flow : model.flows().values()) {
            String condition = flow.condition();
            if (condition == null || condition.isBlank()) {
                continue;
            }
            Matcher matcher = QUOTED_LITERAL.matcher(condition);
            while (matcher.find()) {
                String value = unquote(matcher.group());
                if (!value.isEmpty()) {
                    literals.add(value);
                }
            }
        }
        return List.copyOf(literals);
    }

    private static void collectIdentifiers(String condition, Set<String> into) {
        if (condition == null || condition.isBlank()) {
            return;
        }
        String withoutLiterals = QUOTED_LITERAL.matcher(condition).replaceAll(" ");
        Matcher matcher = IDENTIFIER.matcher(withoutLiterals);
        while (matcher.find()) {
            String token = matcher.group();
            if (!FEEL_KEYWORDS.contains(token.toLowerCase(Locale.ROOT))) {
                into.add(token);
            }
        }
    }

    private List<DecisionDescriptor> decisions(List<String> dmnXmls) {
        if (dmnXmls == null || dmnXmls.isEmpty()) {
            return List.of();
        }
        List<DecisionDescriptor> descriptors = new ArrayList<>();
        for (String dmnXml : dmnXmls) {
            if (dmnXml == null || dmnXml.isBlank()) {
                continue;
            }
            DmnDecisionRequirements graph = dmnXmlParser.parse(dmnXml);
            for (DmnDecision decision : graph.decisions()) {
                descriptors.add(describe(graph, decision));
            }
        }
        return List.copyOf(descriptors);
    }

    private static DecisionDescriptor describe(DmnDecisionRequirements graph, DmnDecision decision) {
        DmnDecisionTable table = decision.table();
        List<DecisionInputDescriptor> inputs = new ArrayList<>();
        for (int column = 0; column < table.inputs().size(); column++) {
            DmnInputClause input = table.inputs().get(column);
            inputs.add(new DecisionInputDescriptor(
                    input.expression(), input.typeRef(), candidateValues(table, column)));
        }
        List<DecisionOutputDescriptor> outputs = new ArrayList<>();
        for (DmnOutputClause output : table.outputs()) {
            outputs.add(new DecisionOutputDescriptor(output.name(), output.typeRef()));
        }
        return new DecisionDescriptor(
                decision.id(),
                decision.name(),
                graph.id(),
                table.hitPolicy(),
                List.copyOf(inputs),
                List.copyOf(outputs),
                outputLiterals(table));
    }

    /**
     * The distinct values the decision table can return, from the rules' output
     * entries (each the decision's result value, e.g. {@code "approved"} /
     * {@code "rejected"}). Used to check that a process which can be told
     * "approved" can also be told "rejected", and vice versa.
     */
    private static List<String> outputLiterals(DmnDecisionTable table) {
        Set<String> values = new LinkedHashSet<>();
        for (DmnRule rule : table.rules()) {
            for (String entry : rule.outputEntries()) {
                if (entry == null || entry.isBlank()) {
                    continue;
                }
                values.add(unquote(entry));
            }
        }
        return List.copyOf(values);
    }

    /**
     * The distinct literals one input column's rules are allowed to match, in
     * first-appearance order. A don't-care cell ({@code -}) and a blank cell
     * constrain nothing, so neither is a candidate value; a quoted FEEL string
     * contributes its contents rather than its quotes.
     */
    private static List<String> candidateValues(DmnDecisionTable table, int column) {
        Set<String> values = new LinkedHashSet<>();
        for (DmnRule rule : table.rules()) {
            if (rule.isDontCare(column) || column >= rule.inputEntries().size()) {
                continue;
            }
            values.add(unquote(rule.inputEntries().get(column)));
        }
        return List.copyOf(values);
    }

    private static String unquote(String cell) {
        String value = cell.trim();
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    /**
     * A task a citizen or an operator has to act on, and the groups allowed to.
     *
     * @param formKey the authored key of the form bound through
     *                {@code <ethio:formDefinition formKey="..."/>} (V45), or
     *                {@code null} when the task binds none (or only the legacy
     *                numeric {@code formId})
     */
    public record UserTaskDescriptor(String elementId,
                                     String name,
                                     List<String> candidateGroups,
                                     String formKey) {

        public UserTaskDescriptor {
            candidateGroups = candidateGroups == null ? List.of() : List.copyOf(candidateGroups);
        }
    }

    /**
     * A service or business-rule task. {@code decisionId} and
     * {@code resultVariable} are non-null exactly when the task calls a DMN
     * decision; {@code topic} is its job type, defaulted to
     * {@code decision-eval} by the BPMN parser for a decision call.
     */
    public record ServiceTaskDescriptor(String elementId,
                                        String name,
                                        String topic,
                                        String decisionId,
                                        String resultVariable) {
    }

    /**
     * One decision, as declared by one of the package's DMN documents.
     *
     * @param outputLiterals the distinct result values its rules can return
     *                       (e.g. {@code approved}, {@code rejected})
     */
    public record DecisionDescriptor(String decisionId,
                                     String name,
                                     String dmnId,
                                     DmnHitPolicy hitPolicy,
                                     List<DecisionInputDescriptor> inputs,
                                     List<DecisionOutputDescriptor> outputs,
                                     List<String> outputLiterals) {

        public DecisionDescriptor {
            inputs = inputs == null ? List.of() : List.copyOf(inputs);
            outputs = outputs == null ? List.of() : List.copyOf(outputs);
            outputLiterals = outputLiterals == null ? List.of() : List.copyOf(outputLiterals);
        }

        public Optional<DecisionInputDescriptor> input(String name) {
            return inputs.stream().filter(i -> i.name().equals(name)).findFirst();
        }

        public Optional<DecisionOutputDescriptor> output(String name) {
            return outputs.stream().filter(o -> o.name().equals(name)).findFirst();
        }
    }

    /**
     * One DMN input column: the variable it reads, the type it is coerced to, and
     * the distinct literals its rules accept as candidate allowed values.
     */
    public record DecisionInputDescriptor(String name,
                                          String typeRef,
                                          List<String> candidateValues) {

        public DecisionInputDescriptor {
            candidateValues = candidateValues == null ? List.of() : List.copyOf(candidateValues);
        }
    }

    /** One DMN output column: the variable the decision publishes its result under. */
    public record DecisionOutputDescriptor(String name, String typeRef) {
    }

    /**
     * The whole package: its process, its human tasks, and the decisions it calls.
     *
     * @param conditionLiterals the quoted outcome values the process's gateway
     *                          conditions compare against (e.g. {@code approved},
     *                          {@code rejected}); the vocabulary the process can
     *                          actually branch to
     */
    public record PackageDescriptor(String definitionKey,
                                    String processId,
                                    String processName,
                                    List<UserTaskDescriptor> userTasks,
                                    List<ServiceTaskDescriptor> serviceTasks,
                                    List<String> conditionVariables,
                                    List<String> conditionLiterals,
                                    List<DecisionDescriptor> decisions,
                                      boolean hasDefaultFlow) {

        public PackageDescriptor {
            userTasks = userTasks == null ? List.of() : List.copyOf(userTasks);
            serviceTasks = serviceTasks == null ? List.of() : List.copyOf(serviceTasks);
            conditionVariables = conditionVariables == null ? List.of() : List.copyOf(conditionVariables);
            conditionLiterals = conditionLiterals == null ? List.of() : List.copyOf(conditionLiterals);
            decisions = decisions == null ? List.of() : List.copyOf(decisions);
        }

        public Optional<UserTaskDescriptor> userTask(String elementId) {
            return userTasks.stream().filter(t -> t.elementId().equals(elementId)).findFirst();
        }

        public Optional<ServiceTaskDescriptor> serviceTask(String elementId) {
            return serviceTasks.stream().filter(t -> t.elementId().equals(elementId)).findFirst();
        }

        /** The first decision with this id, in the order the DMN documents were given. */
        public Optional<DecisionDescriptor> decision(String decisionId) {
            return decisions.stream().filter(d -> d.decisionId().equals(decisionId)).findFirst();
        }
    }
}
