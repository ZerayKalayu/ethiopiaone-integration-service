package com.ethiopiaone.integration.customwf.infrastructure.engine.parser;

import com.ethiopiaone.integration.customwf.domain.enums.CustomWfElementType;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfFlowNode;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfProcessModel;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfSequenceFlow;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Thread-safe DOM parser for the v1 BPMN subset. Only interested in the
 * control-flow structure: events, tasks, exclusive/parallel gateways and their
 * sequence flows + condition expressions. Namespace-agnostic (matches elements
 * by local name), mirroring the approach in {@code BpmnModelParser} but for the
 * custom engine's own canonical model.
 */
@Component
public class BpmnXmlParser {

    private static final Map<String, CustomWfElementType> NODE_TYPES = Map.ofEntries(
            Map.entry("startEvent", CustomWfElementType.START_EVENT),
            Map.entry("endEvent", CustomWfElementType.END_EVENT),
            Map.entry("userTask", CustomWfElementType.USER_TASK),
            Map.entry("serviceTask", CustomWfElementType.SERVICE_TASK),
            Map.entry("sendTask", CustomWfElementType.SERVICE_TASK),
            Map.entry("businessRuleTask", CustomWfElementType.SERVICE_TASK),
            Map.entry("exclusiveGateway", CustomWfElementType.EXCLUSIVE_GATEWAY),
            Map.entry("parallelGateway", CustomWfElementType.PARALLEL_GATEWAY)
    );

    private static final String DECISION_EVAL_TOPIC = "decision-eval";

    private final DocumentBuilder builder;

    public BpmnXmlParser() {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            builder = f.newDocumentBuilder();
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException("Could not create BPMN parser", e);
        }
    }

    public CustomWfProcessModel parse(String definitionKey, String bpmnXml) {
        try {
            Document doc = builder.parse(new ByteArrayInputStream(bpmnXml.getBytes(StandardCharsets.UTF_8)));
            Element process = firstChild(doc.getDocumentElement(), "process");
            if (process == null) {
                throw new IllegalArgumentException("BPMN document has no <process> element");
            }

            List<Element> elements = childElements(process);
            String processId = attr(process, "id");
            String processName = attr(process, "name") != null ? attr(process, "name") : processId;

            List<CustomWfFlowNode> nodes = new ArrayList<>();
            List<CustomWfSequenceFlow> flows = new ArrayList<>();
            String startElementId = null;

            Map<String, Element> defaultFlowByGateway = elements.stream()
                    .filter(e -> NODE_TYPES.containsKey(localName(e)) && isGatewayNode(NODE_TYPES.get(localName(e))))
                    .filter(e -> attr(e, "default") != null)
                    .collect(Collectors.toMap(e -> attr(e, "id"), e -> e, (a, b) -> a));

            for (Element e : elements) {
                String local = localName(e);
                if (local.equals("sequenceFlow")) {
                    String id = attr(e, "id");
                    String source = attr(e, "sourceRef");
                    String target = attr(e, "targetRef");
                    boolean isDefault = defaultFlowByGateway.values().stream()
                            .anyMatch(gw -> id.equals(attr(gw, "default")));
                    flows.add(new CustomWfSequenceFlow(id, source, target, conditionText(e), isDefault));
                } else if (NODE_TYPES.containsKey(local)) {
                    String id = attr(e, "id");
                    CustomWfElementType type = NODE_TYPES.get(local);
                    if (type == CustomWfElementType.START_EVENT && startElementId == null) {
                        startElementId = id;
                    }
                    List<String> incoming = childTexts(e, "incoming");
                    List<String> outgoing = childTexts(e, "outgoing");
                    String topic = taskTopic(e);
                    String candidateGroups = candidateGroups(e);
                    Map<String, String> customHeaders = new LinkedHashMap<>(taskHeaders(e));
                    if (local.equals("businessRuleTask")) {
                        calledDecision(e, customHeaders);
                        if (topic == null) {
                            topic = DECISION_EVAL_TOPIC;
                        }
                    }
                    nodes.add(new CustomWfFlowNode(id, attr(e, "name"), type, topic, candidateGroups,
                            formId(e), formKey(e), incoming, outgoing, customHeaders, attr(e, "default")));
                }
            }

            if (startElementId == null) {
                throw new IllegalArgumentException("BPMN document has no start event");
            }

            return new CustomWfProcessModel(definitionKey, processId, processName, nodes, flows, startElementId);
        } catch (SAXException | IOException e) {
            throw new IllegalArgumentException("Invalid BPMN XML: " + e.getMessage(), e);
        }
    }

    private boolean isGatewayNode(CustomWfElementType t) {
        return t == CustomWfElementType.EXCLUSIVE_GATEWAY || t == CustomWfElementType.PARALLEL_GATEWAY;
    }

    private String taskTopic(Element e) {
        // <extensionElements><zeebe:taskDefinition type="..."/></extensionElements>
        Element ext = firstChild(e, "extensionElements");
        if (ext != null) {
            Element def = firstChild(ext, "taskDefinition");
            if (def != null && attr(def, "type") != null) {
                return attr(def, "type");
            }
        }
        // fallback: <bpmn:serviceTask camunda:type="...">
        String typeAttr = e.getAttribute("type");
        return typeAttr.isEmpty() ? null : typeAttr;
    }

    private String candidateGroups(Element e) {
        Element ext = firstChild(e, "extensionElements");
        if (ext == null) {
            return null;
        }
        // <zeebe:userTask candidateGroups="RECEPTIONIST"/>
        Element userTask = firstChild(ext, "userTask");
        if (userTask != null && attr(userTask, "candidateGroups") != null) {
            return attr(userTask, "candidateGroups");
        }
        return null;
    }

    private String formId(Element e) {
        return formRef(e, "formId");
    }

    /**
     * The stable authored key of the bound form (V45):
     * {@code <ethio:formDefinition formKey="PATIENT_INTAKE"/>}, same element and
     * same placement rules as {@link #formId(Element)}. Both may be present on
     * one element during migration off the numeric id; the engine snapshots each
     * separately and resolves formKey first at read time.
     *
     * <p>Uppercased here to match {@code chk_form_definition_form_key_upper}:
     * the read path compares case-sensitively, so a lower-case key authored in
     * a foreign tool would otherwise never resolve.</p>
     */
    private String formKey(Element e) {
        String v = formRef(e, "formKey");
        return v == null ? null : v.toUpperCase(java.util.Locale.ROOT);
    }

    /**
     * Reads one attribute off the {@code <ethio:formDefinition>} element, which
     * is accepted as a direct child of the task or inside
     * {@code <extensionElements>} — matching BpmnModelParser so both see the
     * same binding.
     *
     * <p>Deliberately NOT read from an attribute on the bpmn element itself or
     * on {@code <ethio:userTask>}: those round-trip through the modeler but the
     * engine has never consumed them, so a form set that way was silently not
     * served.</p>
     */
    private String formRef(Element e, String attribute) {
        Element fd = firstChild(e, "formDefinition");
        if (fd == null) {
            Element ext = firstChild(e, "extensionElements");
            fd = ext == null ? null : firstChild(ext, "formDefinition");
        }
        if (fd == null) {
            return null;
        }
        String v = attr(fd, attribute);
        return v == null || v.isBlank() ? null : v.trim();
    }

    private void calledDecision(Element e, Map<String, String> headers) {
        // <extensionElements><zeebe:calledDecision decisionId="..." resultVariable="..."/></extensionElements>
        Element ext = firstChild(e, "extensionElements");
        if (ext == null) {
            return;
        }
        Element called = firstChild(ext, "calledDecision");
        if (called == null) {
            return;
        }
        String decisionId = attr(called, "decisionId");
        String resultVariable = attr(called, "resultVariable");
        if (decisionId != null) {
            headers.putIfAbsent("decisionId", decisionId);
        }
        if (resultVariable != null) {
            headers.putIfAbsent("resultVariable", resultVariable);
        }
    }

    private Map<String, String> taskHeaders(Element e) {
        // Two accepted placements for <...:taskHeaders>: the Zeebe shape makes it a
        // sibling of taskDefinition under <extensionElements>, but the modeler's moddle
        // (TaskDefinition.taskHeaders) serialises it nested INSIDE <ethio:taskDefinition>.
        // Read both so a modeler-authored email task keeps its emailType header at runtime.
        Element ext = firstChild(e, "extensionElements");
        if (ext == null) {
            return Map.of();
        }
        Element headers = firstChild(ext, "taskHeaders");
        if (headers == null) {
            Element def = firstChild(ext, "taskDefinition");
            headers = def == null ? null : firstChild(def, "taskHeaders");
        }
        if (headers == null) {
            return Map.of();
        }
        Map<String, String> result = new LinkedHashMap<>();
        for (Element header : childElements(headers)) {
            if (localName(header).equals("header")) {
                String key = attr(header, "key");
                String value = attr(header, "value");
                if (key != null) {
                    result.put(key, value != null ? value : "");
                }
            }
        }
        return result;
    }

    private String conditionText(Element flow) {
        Element cond = firstChild(flow, "conditionExpression");
        if (cond != null) {
            return cond.getTextContent() == null ? null : cond.getTextContent().trim();
        }
        return null;
    }

    private static Element firstChild(Element parent, String localName) {
        NodeList nl = parent.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            Node n = nl.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE && localName(n).equals(localName)) {
                return (Element) n;
            }
        }
        return null;
    }

    private static List<Element> childElements(Element parent) {
        List<Element> out = new ArrayList<>();
        NodeList nl = parent.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            Node n = nl.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE) {
                out.add((Element) n);
            }
        }
        return out;
    }

    private static List<String> childTexts(Element parent, String localName) {
        List<String> out = new ArrayList<>();
        NodeList nl = parent.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            Node n = nl.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE && localName(n).equals(localName)) {
                String t = n.getTextContent();
                if (t != null && !t.isBlank()) {
                    out.add(t.trim());
                }
            }
        }
        return out;
    }

    private static String attr(Element e, String name) {
        String v = e.getAttribute(name);
        return (v == null || v.isEmpty()) ? null : v;
    }

    private static String localName(Node n) {
        String ln = n.getLocalName();
        return ln == null ? n.getNodeName() : ln;
    }
}