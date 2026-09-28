package com.ethiopiaone.integration.customwf.infrastructure.engine.dmn.parser;

import com.ethiopiaone.integration.customwf.domain.dmn.DmnAggregation;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnDecision;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnDecisionRequirements;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnDecisionTable;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnEvaluationException;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnHitPolicy;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnInputClause;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnOutputClause;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnRequirement;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnRule;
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
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Parses a DMN {@code <definitions>} document into the pure
 * {@link DmnDecisionRequirements} model. Namespace-agnostic (matches on local
 * name), the same approach as {@code BpmnXmlParser}, so DMN files authored by the
 * Camunda Modeler, dmn-js or hand-edited all parse identically. {@code dmndi}
 * diagram interchange is ignored.
 */
@Component
public class DmnXmlParser {

    private final DocumentBuilderFactory factory;

    public DmnXmlParser() {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setXIncludeAware(false);
            f.setExpandEntityReferences(false);
            this.factory = f;
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException("Could not create DMN parser", e);
        }
    }

    public DmnDecisionRequirements parse(String dmnXml) {
        if (dmnXml == null || dmnXml.isBlank()) {
            throw new DmnEvaluationException("DMN document is empty");
        }
        Document doc;
        // A fresh builder per parse: DocumentBuilder is not thread-safe.
        try {
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setEntityResolver((publicId, systemId) ->
                    new org.xml.sax.InputSource(new java.io.StringReader("")));
            doc = builder.parse(new ByteArrayInputStream(dmnXml.getBytes(StandardCharsets.UTF_8)));
        } catch (ParserConfigurationException | SAXException | java.io.IOException e) {
            throw new DmnEvaluationException("DMN document is not well-formed XML: " + e.getMessage(), e);
        }

        Element definitions = doc.getDocumentElement();
        if (definitions == null || !"definitions".equals(localName(definitions))) {
            throw new DmnEvaluationException("DMN root element must be <definitions>");
        }

        List<DmnDecision> decisions = new ArrayList<>();
        for (Element child : childElements(definitions)) {
            if ("decision".equals(localName(child))) {
                decisions.add(parseDecision(child));
            }
        }
        if (decisions.isEmpty()) {
            throw new DmnEvaluationException("DMN document contains no <decision>");
        }
        return new DmnDecisionRequirements(
                attrOr(definitions, "id", "dmn"),
                attrOr(definitions, "name", attrOr(definitions, "id", "dmn")),
                attr(definitions, "namespace"),
                decisions);
    }

    private DmnDecision parseDecision(Element decision) {
        String id = attr(decision, "id");
        if (id == null) {
            throw new DmnEvaluationException("<decision> has no id");
        }
        String name = attr(decision, "name");

        String variableName = name;
        String variableTypeRef = null;
        for (Element child : childElements(decision)) {
            if ("variable".equals(localName(child))) {
                variableName = attrOr(child, "name", name);
                variableTypeRef = attr(child, "typeRef");
                break;
            }
        }

        List<DmnRequirement> requirements = new ArrayList<>();
        for (Element child : childElements(decision)) {
            if (!"informationRequirement".equals(localName(child))) {
                continue;
            }
            for (Element ir : childElements(child)) {
                String ref = attr(ir, "href");
                if (ref == null) {
                    continue;
                }
                requirements.add("requiredInput".equals(localName(ir))
                        ? DmnRequirement.input(ref)
                        : DmnRequirement.decision(ref));
            }
        }

        DmnDecisionTable table = null;
        for (Element child : childElements(decision)) {
            if ("decisionTable".equals(localName(child))) {
                if (table != null) {
                    throw new DmnEvaluationException(
                            "Decision '" + id + "' has more than one <decisionTable>; "
                                    + "only single-table decisions are supported");
                }
                table = parseTable(child, id);
            }
        }
        if (table == null) {
            throw new DmnEvaluationException("Decision '" + id + "' has no <decisionTable> "
                    + "(literal-expression decisions are not supported)");
        }
        return new DmnDecision(id, name, variableName, variableTypeRef, requirements, table);
    }

    private DmnDecisionTable parseTable(Element table, String decisionId) {
        String tableId = attrOr(table, "id", decisionId + "_table");
        DmnHitPolicy hitPolicy = DmnHitPolicy.from(attr(table, "hitPolicy"));
        DmnAggregation aggregation = DmnAggregation.from(attr(table, "aggregation"));

        List<DmnInputClause> inputs = new ArrayList<>();
        List<DmnOutputClause> outputs = new ArrayList<>();
        List<DmnRule> rules = new ArrayList<>();

        for (Element child : childElements(table)) {
            switch (localName(child)) {
                case "input" -> inputs.add(parseInput(child, tableId));
                case "output" -> outputs.add(parseOutput(child));
                case "rule" -> rules.add(parseRule(child, tableId));
                default -> {
                    // layout/annotation elements are irrelevant to evaluation
                }
            }
        }
        if (inputs.isEmpty()) {
            throw new DmnEvaluationException("Decision table '" + tableId + "' has no <input>");
        }
        if (outputs.isEmpty()) {
            throw new DmnEvaluationException("Decision table '" + tableId + "' has no <output>");
        }
        for (DmnRule rule : rules) {
            if (rule.inputEntries().size() != inputs.size()) {
                throw new DmnEvaluationException("Rule '" + rule.id() + "' in table '" + tableId
                        + "' has " + rule.inputEntries().size() + " input entries but the table has "
                        + inputs.size() + " inputs");
            }
        }
        return new DmnDecisionTable(tableId, hitPolicy, aggregation, inputs, outputs, rules);
    }

    private DmnInputClause parseInput(Element input, String tableId) {
        String id = attrOr(input, "id", tableId + "_input");
        String label = attr(input, "label");
        String typeRef = attr(input, "typeRef");
        String expression = null;
        for (Element child : childElements(input)) {
            if ("inputExpression".equals(localName(child))) {
                if (typeRef == null) {
                    typeRef = attr(child, "typeRef");
                }
                expression = textOf(child);
                break;
            }
        }
        if (expression == null) {
            throw new DmnEvaluationException("Input '" + id + "' in table '" + tableId
                    + "' has no <inputExpression>");
        }
        return new DmnInputClause(id, label, expression, typeRef);
    }

    private DmnOutputClause parseOutput(Element output) {
        String id = attrOr(output, "id", null);
        String name = attr(output, "name");
        if (name == null) {
            throw new DmnEvaluationException("<output> " + (id == null ? "" : id + " ") + "has no name attribute");
        }
        return new DmnOutputClause(id, name, attr(output, "label"), attr(output, "typeRef"));
    }

    private DmnRule parseRule(Element rule, String tableId) {
        String id = attrOr(rule, "id", tableId + "_rule");
        List<String> inputEntries = new ArrayList<>();
        List<String> outputEntries = new ArrayList<>();
        for (Element child : childElements(rule)) {
            switch (localName(child)) {
                case "inputEntry" -> inputEntries.add(textOf(child));
                case "outputEntry" -> outputEntries.add(textOf(child));
                default -> {
                    // description annotations
                }
            }
        }
        return new DmnRule(id, inputEntries, outputEntries);
    }

    /** Reads the {@code <text>} body (or the element's own text) of a cell. */
    private String textOf(Element cell) {
        for (Element child : childElements(cell)) {
            if ("text".equals(localName(child))) {
                return child.getTextContent() == null ? "" : child.getTextContent().trim();
            }
        }
        return cell.getTextContent() == null ? "" : cell.getTextContent().trim();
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

    private static String attr(Element e, String name) {
        if (!e.hasAttribute(name)) {
            return null;
        }
        String v = e.getAttribute(name);
        return v == null || v.isBlank() ? null : v.trim();
    }

    private static String attrOr(Element e, String name, String fallback) {
        String v = attr(e, name);
        return v != null ? v : fallback;
    }

    private static String localName(Node n) {
        String ln = n.getLocalName();
        return ln == null ? n.getNodeName() : ln;
    }
}
