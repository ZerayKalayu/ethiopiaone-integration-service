package com.ethiopiaone.integration.customwf.application.service;

import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDefinitionRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfModelParser;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfTaskRepository;
import com.ethiopiaone.integration.customwf.application.service.dto.TasklistProcessRow;
import com.ethiopiaone.integration.customwf.application.service.dto.TasklistTaskRow;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDefinition;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfInstance;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfProcessModel;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfTask;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Read-only query surface for the Atlas Tasklist (a Camunda Tasklist twin
 * over the custom engine): the published-processes list for the Processes
 * tab, and the enriched open-task worklist for the Tasks tab. No writes —
 * start/claim/complete stay on the existing engine endpoints.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomWfTasklistQueryService {

    private final CustomWfDefinitionRepository definitionRepository;
    private final CustomWfInstanceRepository instanceRepository;
    private final CustomWfTaskRepository taskRepository;
    private final CustomWfModelParser modelParser;

    /**
     * Processes tab: one card per definitionKey — the highest version,
     * preferring an active row — with name fallback (BPMN process name ->
     * definition name -> key) and a hasStartForm flag used by the
     * "Requires form input" combo filter.
     */
    public List<TasklistProcessRow> listProcessCards() {
        Map<String, CustomWfDefinition> latestByKey = new HashMap<>();
        for (CustomWfDefinition def : definitionRepository.findAllDefinitions()) {
            latestByKey.merge(def.definitionKey(), def, (a, b) -> {
                if (b.active() != a.active()) {
                    return b.active() ? b : a;
                }
                return b.version() > a.version() ? b : a;
            });
        }
        Map<String, CustomWfProcessModel> modelCache = new HashMap<>();
        List<TasklistProcessRow> rows = new ArrayList<>();
        for (CustomWfDefinition def : latestByKey.values()) {
            rows.add(new TasklistProcessRow(
                    def.id(),
                    def.definitionKey(),
                    def.definitionKey(),
                    resolveProcessName(def, modelCache),
                    def.version(),
                    def.active(),
                    hasStartForm(def.bpmnXml())));
        }
        rows.sort(Comparator.comparing(TasklistProcessRow::name,
                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return rows;
    }

    /**
     * Tasks tab worklist: open tasks (CREATED + ASSIGNED), already ordered
     * priority DESC then createdAt ASC by the repository (FIFO tie-break),
     * enriched with instance UUID, business key and resolved process name.
     */
    public List<TasklistTaskRow> listOpenTasks() {
        Map<String, CustomWfProcessModel> modelCache = new HashMap<>();
        Map<Long, String> nameCache = new HashMap<>();
        List<TasklistTaskRow> rows = new ArrayList<>();
        for (CustomWfTask task : taskRepository.findOpen()) {
            CustomWfInstance instance = instanceRepository.findById(task.instanceId()).orElse(null);
            String definitionKey = instance == null ? "" : instance.definitionKey();
            String processName = "";
            if (instance != null) {
                processName = nameCache.computeIfAbsent(instance.definitionId(), id ->
                        definitionRepository.findById(id)
                                .map(def -> resolveProcessName(def, modelCache))
                                .orElse(definitionKey));
            }
            rows.add(new TasklistTaskRow(
                    task.id(),
                    instance == null ? "" : instance.instanceKey(),
                    definitionKey,
                    processName,
                    instance == null || instance.businessKey() == null ? "" : instance.businessKey(),
                    task.elementId(),
                    task.taskName() == null ? "" : task.taskName(),
                    task.assignee() == null ? "" : task.assignee(),
                    task.state().name(),
                    task.candidateGroups() == null ? "" : task.candidateGroups(),
                    task.formId() == null ? "" : task.formId(),
                    task.formKey() == null ? "" : task.formKey(),
                    task.priority(),
                    String.valueOf(task.createdAt())));
        }
        return rows;
    }

    /** True when the BPMN start event carries a zeebe:formDefinition (Camunda start form). */
    boolean hasStartForm(String bpmnXml) {
        if (bpmnXml == null || bpmnXml.isBlank()) {
            return false;
        }
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            Document doc = f.newDocumentBuilder()
                    .parse(new ByteArrayInputStream(bpmnXml.getBytes(StandardCharsets.UTF_8)));
            NodeList startEvents = doc.getElementsByTagNameNS("*", "startEvent");
            if (startEvents.getLength() == 0) {
                startEvents = doc.getElementsByTagName("startEvent");
            }
            for (int i = 0; i < startEvents.getLength(); i++) {
                Element start = (Element) startEvents.item(i);
                Element ext = firstChild(start, "extensionElements");
                if (ext != null && firstChild(ext, "formDefinition") != null) {
                    return true;
                }
            }
            return false;
        } catch (Exception e) {
            log.debug("hasStartForm check failed: {}", e.getMessage());
            return false;
        }
    }

    private static Element firstChild(Element parent, String localName) {
        NodeList nl = parent.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            Node n = nl.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE) {
                String ln = n.getLocalName() != null ? n.getLocalName() : n.getNodeName();
                if (ln.equals(localName)) {
                    return (Element) n;
                }
            }
        }
        return null;
    }

    private String resolveProcessName(CustomWfDefinition def, Map<String, CustomWfProcessModel> cache) {
        String cacheKey = def.definitionKey() + "#" + def.version();
        CustomWfProcessModel model = cache.get(cacheKey);
        if (model == null) {
            try {
                model = def.model() != null ? def.model()
                        : modelParser.parse(def.definitionKey(), def.bpmnXml());
            } catch (Exception e) {
                log.warn("Could not parse BPMN for '{}' v{}: {}", def.definitionKey(), def.version(), e.getMessage());
            }
            cache.put(cacheKey, model);
        }
        if (model != null && model.processName() != null && !model.processName().isBlank()) {
            return model.processName();
        }
        if (def.name() != null && !def.name().isBlank()) {
            return def.name();
        }
        return def.definitionKey();
    }
}
