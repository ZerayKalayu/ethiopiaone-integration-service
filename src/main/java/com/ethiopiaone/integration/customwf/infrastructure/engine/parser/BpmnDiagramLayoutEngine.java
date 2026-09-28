package com.ethiopiaone.integration.customwf.infrastructure.engine.parser;

import com.ethiopiaone.integration.customwf.domain.enums.CustomWfElementType;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfFlowNode;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfProcessModel;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfSequenceFlow;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Generates a bare-bones BPMN Diagram Interchange (BPMNDI) section for
 * hand-authored custom-engine BPMN documents that lack one. bpmn-js (used by
 * the Angular Operate-like views) refuses to render a diagram with no
 * {@code <bpmndi:BPMNDiagram>}: the engine's parser only needs the control-flow
 * structure, but the web viewer needs shape/edge coordinates. This component
 * lays flow nodes out in a simple left-to-right layered grid and appends a DI
 * block so every deployed definition is directly renderable.
 *
 * <p>If the input XML already contains a diagram, it is returned unchanged.</p>
 */
@Component
public class BpmnDiagramLayoutEngine {

    private static final int H_GAP = 120;
    private static final int V_GAP = 80;

    private final BpmnXmlParser parser;

    public BpmnDiagramLayoutEngine(BpmnXmlParser parser) {
        this.parser = parser;
    }

    /**
     * Returns the input {@code bpmnXml} unchanged when it already declares a
     * diagram, otherwise injects a generated {@code <bpmndi:BPMNDiagram>}
     * before the root end tag.
     */
    public String ensureDiagram(String definitionKey, String bpmnXml) {
        if (bpmnXml == null || bpmnXml.contains("BPMNDiagram") || bpmnXml.contains("BPMNShape")) {
            return bpmnXml;
        }
        try {
            CustomWfProcessModel model = parser.parse(definitionKey, bpmnXml);
            String di = buildDiagram(model);
            return injectBeforeRootEnd(bpmnXml, di);
        } catch (IllegalArgumentException e) {
            // Cannot parse -> best-effort: leave the XML as-is so deploy still works.
            return bpmnXml;
        }
    }

    private String buildDiagram(CustomWfProcessModel model) {
        Layout layout = layout(model);
        StringBuilder sb = new StringBuilder();
        // Declare every prefix used below on the injected element itself: the
        // source XML may have no DI section and therefore no xmlns:bpmndi
        // binding at the root, in which case an undeclared prefix would make
        // the whole document unparseable.
        sb.append("\n  <bpmndi:BPMNDiagram id=\"BPMNDiagram_1\" xmlns:bpmndi=\"http://www.omg.org/spec/BPMN/20100524/DI\" xmlns:dc=\"http://www.omg.org/spec/DD/20100524/DC\" xmlns:di=\"http://www.omg.org/spec/DD/20100524/DI\">\n");
        sb.append("    <bpmndi:BPMNPlane id=\"BPMNPlane_1\" bpmnElement=\"")
                .append(model.processId()).append("\">\n");

        for (CustomWfFlowNode node : model.nodes().values()) {
            Position p = layout.positions().get(node.id());
            if (p == null) {
                // Unreachable from start (or an orphan); drop it from the layout.
                continue;
            }
            double[] dims = dimensions(node.type());
            sb.append("      <bpmndi:BPMNShape id=\"").append(diId(node.id())).append("\" bpmnElement=\"")
                    .append(node.id()).append("\">\n");
            sb.append("        <dc:Bounds x=\"").append(round(p.x())).append("\" y=\"")
                    .append(round(p.y())).append("\" width=\"").append(round(dims[0]))
                    .append("\" height=\"").append(round(dims[1])).append("\" />\n");
            sb.append("      </bpmndi:BPMNShape>\n");
        }

        for (CustomWfSequenceFlow flow : model.flows().values()) {
            Position from = layout.positions().get(flow.sourceElementId());
            Position to = layout.positions().get(flow.targetElementId());
            if (from == null || to == null) {
                continue;
            }
            double[] ds = dimensions(model.nodes().get(flow.sourceElementId()) != null
                    ? model.nodes().get(flow.sourceElementId()).type() : CustomWfElementType.USER_TASK);
            double[] dt = dimensions(model.nodes().get(flow.targetElementId()) != null
                    ? model.nodes().get(flow.targetElementId()).type() : CustomWfElementType.USER_TASK);
            double sx = from.x() + ds[0] / 2;
            double sy = from.y() + ds[1] / 2;
            double tx = to.x() + dt[0] / 2;
            double ty = to.y() + dt[1] / 2;

            sb.append("      <bpmndi:BPMNEdge id=\"").append(diId(flow.id())).append("\" bpmnElement=\"")
                    .append(flow.id()).append("\">\n");
            sb.append("        <di:waypoint x=\"").append(round(sx)).append("\" y=\"").append(round(sy)).append("\" />\n");
            if (Math.abs(sx - tx) < 1 && Math.abs(sy - ty) < 1) {
                sb.append("        <di:waypoint x=\"").append(round(sx + 20)).append("\" y=\"").append(round(sy + 20)).append("\" />\n");
            } else {
                sb.append("        <di:waypoint x=\"").append(round(tx)).append("\" y=\"").append(round(ty)).append("\" />\n");
            }
            sb.append("      </bpmndi:BPMNEdge>\n");
        }

        sb.append("    </bpmndi:BPMNPlane>\n");
        sb.append("  </bpmndi:BPMNDiagram>\n");
        return sb.toString();
    }

    private Layout layout(CustomWfProcessModel model) {
        Map<String, Integer> layer = new LinkedHashMap<>();
        Deque<String> queue = new ArrayDeque<>();
        queue.add(model.startElementId());
        layer.put(model.startElementId(), 0);

        while (!queue.isEmpty()) {
            String id = queue.poll();
            int cur = layer.get(id);
            CustomWfFlowNode node = model.nodes().get(id);
            if (node == null) {
                continue;
            }
            for (String flowId : node.outgoingFlowIds()) {
                CustomWfSequenceFlow flow = model.flows().get(flowId);
                if (flow == null) {
                    continue;
                }
                String target = flow.targetElementId();
                int next = cur + 1;
                Integer existing = layer.get(target);
                if (existing == null || next > existing) {
                    layer.put(target, next);
                    queue.add(target);
                }
            }
        }

        int maxLayer = layer.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        Map<String, Integer> colIndex = new LinkedHashMap<>();
        for (String id : layer.keySet()) {
            int l = layer.get(id);
            colIndex.merge(Integer.toString(l), 1, Integer::sum);
        }
        // Recompute per-layer Y offsets deterministically.
        Map<Integer, Integer> layerCursor = new LinkedHashMap<>();
        for (int l = 0; l <= maxLayer; l++) {
            layerCursor.put(l, 0);
        }

        Map<String, Position> positions = new LinkedHashMap<>();
        for (String id : layer.keySet()) {
            int l = layer.get(id);
            int yIndex = layerCursor.get(l);
            layerCursor.put(l, yIndex + 1);
            double[] dims = dimensions(model.nodes().get(id).type());
            double x = l * (100 + H_GAP);
            double y = yIndex * (80 + V_GAP);
            positions.put(id, new Position(x, y));
        }
        return new Layout(positions);
    }

    private static double[] dimensions(CustomWfElementType type) {
        switch (type) {
            case START_EVENT:
            case END_EVENT:
                return new double[]{36, 36};
            case EXCLUSIVE_GATEWAY:
            case PARALLEL_GATEWAY:
                return new double[]{50, 50};
            default:
                return new double[]{100, 80};
        }
    }

    private static String diId(String elementId) {
        return elementId.replaceAll("[^A-Za-z0-9_.-]", "_") + "_di";
    }

    private static String injectBeforeRootEnd(String xml, String subtree) {
        int close = xml.indexOf("</bpmn:definitions>");
        if (close == -1) {
            close = xml.indexOf("</definitions>");
        }
        if (close == -1) {
            return xml + subtree;
        }
        return xml.substring(0, close) + subtree + xml.substring(close);
    }

    private static String round(double v) {
        long r = Math.round(v);
        return String.valueOf(r);
    }

    private record Position(double x, double y) {}

    private record Layout(Map<String, Position> positions) {}
}
