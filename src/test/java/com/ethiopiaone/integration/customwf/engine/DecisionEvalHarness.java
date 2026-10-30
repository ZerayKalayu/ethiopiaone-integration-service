package com.ethiopiaone.integration.customwf.engine;

import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDmnRepository;
import com.ethiopiaone.integration.customwf.application.service.CustomWfDmnService;
import com.ethiopiaone.integration.customwf.application.service.DmnDecisionEvaluator;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDmn;
import com.ethiopiaone.integration.customwf.infrastructure.engine.dmn.FeelScalaEvaluator;
import com.ethiopiaone.integration.customwf.infrastructure.engine.dmn.parser.DmnXmlParser;
import com.ethiopiaone.integration.customwf.infrastructure.engine.handler.CustomDecisionEvalHandler;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Offline harness for the {@code decision-eval} handler: the real
 * {@link DmnXmlParser} and {@link DmnDecisionEvaluator} over an in-memory
 * {@link CustomWfDmnRepository}, so the DMN-store path is exercised with no
 * Spring, no database and no running service.
 */
final class DecisionEvalHarness {

    private final InMemoryDmnRepository repository = new InMemoryDmnRepository();
    private final CustomWfDmnService dmnService = new CustomWfDmnService(repository, new DmnXmlParser());
    private final CustomDecisionEvalHandler handler = new CustomDecisionEvalHandler(dmnService,
            new DmnDecisionEvaluator(new FeelScalaEvaluator()),
            org.mockito.Mockito.mock(com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository.class),
            org.mockito.Mockito.mock(com.ethiopiaone.integration.customwf.application.port.out.WfDmnInputBindingRepository.class));

    CustomDecisionEvalHandler handler() {
        return handler;
    }

    CustomWfDmnService dmnService() {
        return dmnService;
    }

    /**
     * Deploys <em>and publishes</em> a graph, which is the state a document must
     * be in to be reachable from a running instance: authoring is draft-first
     * ({@code saveDraft}/{@code deploy} create a DRAFT) and the runtime only
     * resolves the PUBLISHED version of a key.
     */
    CustomWfDmn deploy(String dmnXml) {
        CustomWfDmn draft = dmnService.deploy(null, null, dmnXml);
        return dmnService.publish(draft.id());
    }

    private static final class InMemoryDmnRepository implements CustomWfDmnRepository {

        private final List<CustomWfDmn> rows = new ArrayList<>();
        private long seq = 0;

        @Override
        public CustomWfDmn save(CustomWfDmn d) {
            LocalDateTime at = d.deployedAt() == null ? LocalDateTime.now() : d.deployedAt();
            // Upsert by id, like JPA: deactivating a graph must update its row,
            // not append a second one that still looks active.
            if (d.id() != null) {
                for (int i = 0; i < rows.size(); i++) {
                    if (d.id().equals(rows.get(i).id())) {
                        rows.set(i, d);
                        return d;
                    }
                }
            }
            rows.add(new CustomWfDmn(++seq, d.dmnKey(), d.name(), d.namespace(), d.version(),
                    d.dmnXml(), d.decisionIds(), d.status(), d.active(), at));
            return rows.get(rows.size() - 1);
        }

        @Override
        public Optional<CustomWfDmn> findById(Long id) {
            return rows.stream().filter(r -> r.id().equals(id)).findFirst();
        }

        @Override
        public List<CustomWfDmn> findAll() {
            return List.copyOf(rows);
        }

        @Override
        public void flush() {
            // no-op for in-memory
        }

        @Override
        public List<CustomWfDmn> lockByDmnKey(String dmnKey) {
            return findByDmnKey(dmnKey);
        }

        public List<CustomWfDmn> findByDmnKey(String dmnKey) {
            return rows.stream().filter(r -> r.dmnKey().equals(dmnKey)).toList();
        }

        @Override
        public Optional<CustomWfDmn> findLatestActiveByDecisionId(String decisionId) {
            return rows.stream()
                    .filter(CustomWfDmn::active)
                    .filter(r -> r.holdsDecision(decisionId))
                    .sorted(Comparator.comparing(CustomWfDmn::deployedAt).reversed())
                    .findFirst();
        }

        @Override
        public Optional<CustomWfDmn> findByDmnKeyAndStatus(String dmnKey, String status) {
            return rows.stream()
                    .filter(r -> Objects.equals(r.dmnKey(), dmnKey))
                    .filter(r -> Objects.equals(r.status(), status))
                    .sorted(Comparator.comparing(CustomWfDmn::deployedAt).reversed())
                    .findFirst();
        }
    }

    /**
     * A three-input fee table shaped like the real {@code Passport_Service_Fee.dmn}
     * (UNIQUE, one dont-care column) so the harness exercises the same hit policy
     * and output shape without depending on a resource file.
     */
    static String feeTableXml(String fee, String hitPolicy) {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <definitions xmlns="https://www.omg.org/spec/DMN/20191111/MODEL/"
                             id="Fee_Definitions" name="Fee Table" namespace="http://ethiopiaone.io/dmn">
                  <decision id="Decision_ServiceFee" name="Determine Service Fee">
                    <variable id="Var_ServiceFee" name="serviceFee" typeRef="number"/>
                    <decisionTable id="Table_ServiceFee" hitPolicy="%s">
                      <input id="In_ApplicationType" label="Application Type">
                        <inputExpression id="Expr_AppType" typeRef="string"><text>applicationType</text></inputExpression>
                      </input>
                      <input id="In_Processing" label="Processing Option">
                        <inputExpression id="Expr_Processing" typeRef="string"><text>processingOption</text></inputExpression>
                      </input>
                      <output id="Out_ServiceFee" name="serviceFee" typeRef="number"/>
                      <rule id="Rule_1">
                        <inputEntry id="In1"><text>"NEW PASSPORT"</text></inputEntry>
                        <inputEntry id="In2"><text>"NORMAL"</text></inputEntry>
                        <outputEntry id="Out1"><text>%s</text></outputEntry>
                      </rule>
                    </decisionTable>
                  </decision>
                </definitions>
                """.formatted(hitPolicy, fee);
    }

    /** Two outputs, so the single-value {@code resultVariable} alias does not apply. */
    static String twoOutputTableXml() {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <definitions xmlns="https://www.omg.org/spec/DMN/20191111/MODEL/"
                             id="Two_Definitions" name="Two Outputs" namespace="http://ethiopiaone.io/dmn">
                  <decision id="Decision_TwoOutputs" name="Two Outputs">
                    <variable id="Var_A" name="alpha" typeRef="string"/>
                    <variable id="Var_B" name="beta" typeRef="number"/>
                    <decisionTable id="Table_Two" hitPolicy="FIRST">
                      <input id="In_Flag" label="Flag">
                        <inputExpression id="Expr_Flag" typeRef="boolean"><text>flag</text></inputExpression>
                      </input>
                      <output id="Out_A" name="alpha" typeRef="string"/>
                      <output id="Out_B" name="beta" typeRef="number"/>
                      <rule id="Rule_Yes">
                        <inputEntry id="InYes"><text>true</text></inputEntry>
                        <outputEntry id="OutAYes"><text>"yes"</text></outputEntry>
                        <outputEntry id="OutBYes"><text>1</text></outputEntry>
                      </rule>
                    </decisionTable>
                  </decision>
                </definitions>
                """;
    }

    /**
     * A LinkedHashMap, not {@code Map.of}, so a test can pass the null option a
     * real form submission arrives with when the applicant left it blank.
     */
    static Map<String, Object> passportInputs(String applicationType, String processingOption) {
        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put("applicationType", applicationType);
        inputs.put("processingOption", processingOption);
        return inputs;
    }

    /**
     * The kernel coerces {@code typeRef="number"} to {@link java.math.BigDecimal},
     * which is what money wants and what JSONB round-trips as a JSON number. Tests
     * therefore compare numerically rather than by boxed type.
     */
    static Object numeric(Object value) {
        return value instanceof Number n ? n.doubleValue() : value;
    }
}
