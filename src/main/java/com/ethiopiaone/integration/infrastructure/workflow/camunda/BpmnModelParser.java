package com.ethiopiaone.integration.infrastructure.workflow.camunda;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Parses a deployed BPMN model (raw XML) to discover, per user task, the
 * element id, task name, candidate groups (roles) and optional form id. This
 * makes task naming / role assignment driven by the process model itself at
 * deploy time, so a new process needs no YAML or code to expose its tasks.
 *
 * <p>The parsing is intentionally fault-tolerant: definitions that use a
 * different namespace or omit Zeebe extensions simply yield no metadata, and
 * the resolvers fall back to the existing YAML configuration.</p>
 */
@Component
public class BpmnModelParser {

    private static final Logger log = LoggerFactory.getLogger(BpmnModelParser.class);

    private static final String BPMN_NS = "http://www.omg.org/spec/BPMN/20100524/MODEL";
    private static final String ZEEBE_NS = "http://camunda.org/schema/zeebe/1.0";
    private static final String USER_TASK = "userTask";

    /**
     * Parses the given BPMN XML and returns the user-task metadata it declares.
     */
    public List<ParsedUserTask> parse(byte[] bpmnBytes) {
        List<ParsedUserTask> result = new ArrayList<>();
        if (bpmnBytes == null || bpmnBytes.length == 0) {
            return result;
        }
        try {
            Document doc = newDocument(bpmnBytes);
            NodeList userTasks = doc.getElementsByTagNameNS(BPMN_NS, USER_TASK);
            for (int i = 0; i < userTasks.getLength(); i++) {
                Element task = (Element) userTasks.item(i);
                ParsedUserTask parsed = extract(task);
                if (parsed != null) {
                    result.add(parsed);
                }
            }
        } catch (Exception ex) {
            log.warn("Could not parse BPMN metadata (will be ignored): {}", ex.getMessage());
        }
        return result;
    }

    private Document newDocument(byte[] bpmnBytes) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        DocumentBuilder builder = factory.newDocumentBuilder();
        return builder.parse(new ByteArrayInputStream(bpmnBytes));
    }

    private ParsedUserTask extract(Element task) {
        String elementId = task.getAttribute("id");
        String taskName = task.getAttribute("name");
        String candidateGroups = null;
        String formId = null;

        // Zeebe extension properties live under <extensionElements> rather than
        // as direct children of the user task, so scan both levels.
        for (Element el : directElementChildren(task)) {
            String localName = el.getLocalName();
            if ("extensionElements".equals(localName)) {
                for (Element ext : directElementChildren(el)) {
                    String extLocal = ext.getLocalName();
                    if ("assignmentDefinition".equals(extLocal)) {
                        String cg = ext.getAttribute("candidateGroups");
                        if (cg != null && !cg.isBlank()) {
                            candidateGroups = cg.trim();
                        }
                    } else if ("formDefinition".equals(extLocal)) {
                        String fid = ext.getAttribute("formId");
                        if (fid != null && !fid.isBlank()) {
                            formId = fid.trim();
                        }
                    }
                }
            } else if ("assignmentDefinition".equals(localName)) {
                String cg = el.getAttribute("candidateGroups");
                if (cg != null && !cg.isBlank()) {
                    candidateGroups = cg.trim();
                }
            } else if ("formDefinition".equals(localName)) {
                String fid = el.getAttribute("formId");
                if (fid != null && !fid.isBlank()) {
                    formId = fid.trim();
                }
            }
        }

        if (elementId == null || elementId.isBlank()) {
            return null;
        }
        return new ParsedUserTask(elementId, taskName, candidateGroups, formId);
    }

    private List<Element> directElementChildren(Element parent) {
        List<Element> result = new ArrayList<>();
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child.getNodeType() == Node.ELEMENT_NODE) {
                result.add((Element) child);
            }
        }
        return result;
    }

    /**
     * Metadata for a single BPMN user task.
     */
    public record ParsedUserTask(
            String elementId,
            String taskName,
            String candidateGroups,
            String formId
    ) {
    }
}
