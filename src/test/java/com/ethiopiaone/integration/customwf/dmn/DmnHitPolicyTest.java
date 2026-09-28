package com.ethiopiaone.integration.customwf.dmn;

import com.ethiopiaone.integration.customwf.application.port.out.FeelEvaluator;
import com.ethiopiaone.integration.customwf.application.service.DmnDecisionEvaluator;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnAggregation;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnDecisionRequirements;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnEvaluationException;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnEvaluationResult;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnHitPolicy;
import com.ethiopiaone.integration.customwf.infrastructure.engine.dmn.FeelScalaEvaluator;
import com.ethiopiaone.integration.customwf.infrastructure.engine.dmn.parser.DmnXmlParser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Hit-policy semantics the DMN files in {@code src/main/resources} never
 * exercise: they only ship {@code FIRST} (business eligibility) and
 * {@code UNIQUE}/{@code COLLECT} (passport). The remaining policies are covered
 * here as small inline documents rather than as resource files, so nothing
 * test-only ships in the jar.
 */
class DmnHitPolicyTest {

    private static final FeelEvaluator FEEL = new FeelScalaEvaluator();
    private static final DmnXmlParser PARSER = new DmnXmlParser();
    private static final DmnDecisionEvaluator KERNEL = new DmnDecisionEvaluator(FEEL);

    @Nested
    @DisplayName("ANY")
    class Any {

        /**
         * For a well-funded corporation rows 1 and 2 both fire and agree. For a
         * well-funded partnership rows 2 and 3 both fire and disagree.
         */
        private DmnDecisionRequirements table() {
            return tableOf("ANY", null, "string", List.of(TYPE, CAPITAL), List.of(
                    rule("Rule_corp_funded", "\"approved\"", "\"corporation\"", ">= 100000"),
                    rule("Rule_any_funded", "\"approved\"", "-", ">= 100000"),
                    rule("Rule_partner_funded", "\"rejected\"", "\"partnership\"", ">= 50000"),
                    rule("Rule_thin", "\"rejected\"", "-", "< 1000")));
        }

        @Test
        void acceptsSeveralMatchesThatAgreeOnTheOutput() {
            DmnEvaluationResult r = KERNEL.evaluate("D", table(),
                    ctx("businessType", "corporation", "shareCapital", 250000));
            assertThat(r.value("outcome")).isEqualTo("approved");
            assertThat(r.matchedRuleIds()).containsExactly("Rule_corp_funded", "Rule_any_funded");
        }

        @Test
        void rejectsSeveralMatchesThatDisagreeOnTheOutput() {
            DmnDecisionRequirements graph = table();
            assertThatThrownBy(() -> KERNEL.evaluate("D", graph,
                    ctx("businessType", "partnership", "shareCapital", 250000)))
                    .isInstanceOf(DmnEvaluationException.class)
                    .hasMessageContaining("Hit policy ANY")
                    .hasMessageContaining("Rule_any_funded")
                    .hasMessageContaining("Rule_partner_funded");
        }

        @Test
        void noMatchYieldsNoResult() {
            DmnEvaluationResult r = KERNEL.evaluate("D", table(),
                    ctx("businessType", "partnership", "shareCapital", 10_000));
            assertThat(r.matchedRuleIds()).isEmpty();
            assertThat(r.value("outcome")).isNull();
        }
    }

    @Nested
    @DisplayName("UNIQUE")
    class Unique {

        private DmnDecisionRequirements table() {
            return tableOf("UNIQUE", null, "string", List.of(TYPE), List.of(
                    rule("Rule_named", "\"approved\"", "\"corporation\""),
                    rule("Rule_catch_all", "\"approved\"", "-")));
        }

        @Test
        void rejectsMoreThanOneMatch() {
            DmnDecisionRequirements graph = table();
            assertThatThrownBy(() -> KERNEL.evaluate("D", graph, ctx("businessType", "corporation")))
                    .isInstanceOf(DmnEvaluationException.class)
                    .hasMessageContaining("Hit policy UNIQUE")
                    .hasMessageContaining("Rule_named, Rule_catch_all");
        }

        @Test
        void singleMatchYieldsItsOutput() {
            DmnEvaluationResult r = KERNEL.evaluate("D", table(), ctx("businessType", "sole_proprietorship"));
            assertThat(r.value("outcome")).isEqualTo("approved");
            assertThat(r.matchedRuleIds()).containsExactly("Rule_catch_all");
        }
    }

    @Nested
    @DisplayName("PRIORITY and its legacy spellings")
    class Priority {

        private DmnDecisionRequirements table(String hitPolicy) {
            return tableOf(hitPolicy, null, "string", List.of(TYPE), List.of(
                    rule("Rule_corp", "\"corporation\"", "\"corporation\""),
                    rule("Rule_top_two", "\"corporation or partnership\"", "\"corporation\", \"partnership\""),
                    rule("Rule_any", "\"anything\"", "-")));
        }

        @Test
        void priorityStopsAtTheFirstMatchingRuleInDocumentOrder() {
            DmnEvaluationResult r = KERNEL.evaluate("D", table("PRIORITY"), ctx("businessType", "corporation"));
            assertThat(r.value("outcome")).isEqualTo("corporation");
            assertThat(r.matchedRuleIds()).containsExactly("Rule_corp");
        }

        @Test
        void priorityFallsThroughToLaterRulesWhenEarlierOnesDoNotMatch() {
            DmnEvaluationResult r = KERNEL.evaluate("D", table("PRIORITY"), ctx("businessType", "partnership"));
            assertThat(r.value("outcome")).isEqualTo("corporation or partnership");
            assertThat(r.matchedRuleIds()).containsExactly("Rule_top_two");
        }

        @Test
        void priorityIsRecordedOnTheResult() {
            assertThat(KERNEL.evaluate("D", table("PRIORITY"), ctx("businessType", "corporation")).hitPolicy())
                    .isEqualTo(DmnHitPolicy.PRIORITY);
        }

        @Test
        void legacyOrderedSpellingsAreParsedAsFirst() {
            for (String spelling : List.of("RULE ORDER", "ORDERED", "first", "  First  ")) {
                assertThat(tableOf(spelling, null, "string", List.of(TYPE), List.of(rule("r", "\"x\"", "-")))
                        .requireDecision("D").table().hitPolicy())
                        .as("hitPolicy '%s'", spelling)
                        .isEqualTo(DmnHitPolicy.FIRST);
            }
        }

        @Test
        void anOmittedHitPolicyDefaultsToUnique() {
            DmnDecisionRequirements graph = tableOf(null, null, "string", List.of(TYPE),
                    List.of(rule("Rule_any", "\"anything\"", "-")));
            assertThat(graph.requireDecision("D").table().hitPolicy()).isEqualTo(DmnHitPolicy.UNIQUE);
        }

        @Test
        void unknownHitPolicyIsRejectedWhenTheDocumentIsParsed() {
            assertThatThrownBy(() -> tableOf("FIRSTEST", null, "string", List.of(TYPE),
                    List.of(rule("r", "\"x\"", "-"))))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Unknown DMN hit policy");
            assertThatThrownBy(() -> tableOf("COLLECT MEDIAN", null, "string", List.of(TYPE),
                    List.of(rule("r", "\"x\"", "-"))))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Unknown DMN hit policy");
        }
    }

    @Nested
    @DisplayName("COLLECT aggregation")
    class Collect {

        /** A fee of 600 matches all three rows, which contribute 100, 250 and 1000. */
        private DmnDecisionRequirements feeTable(String hitPolicy, String aggregation) {
            return tableOf(hitPolicy, aggregation, "number", List.of(FEE), List.of(
                    rule("Rule_100", "100", ">= 100"),
                    rule("Rule_250", "250", ">= 200"),
                    rule("Rule_1000", "1000", ">= 500")));
        }

        private DmnEvaluationResult evaluateFee(String hitPolicy, String aggregation, Object fee) {
            return KERNEL.evaluate("D", feeTable(hitPolicy, aggregation), ctx("fee", fee));
        }

        @Test
        void plainCollectKeepsEveryMatchInOrder() {
            DmnEvaluationResult r = evaluateFee("COLLECT", null, 600);
            assertThat(r.value("outcome")).isEqualTo(List.of(
                    new BigDecimal("100"), new BigDecimal("250"), new BigDecimal("1000")));
            assertThat(r.matchedRuleIds()).containsExactly("Rule_100", "Rule_250", "Rule_1000");
        }

        @Test
        void collectCountCountsTheMatchedRules() {
            assertThat(evaluateFee("COLLECT_COUNT", null, 600).value("outcome"))
                    .isEqualTo(new BigDecimal("3"));
            assertThat(evaluateFee("COLLECT_COUNT", null, 150).value("outcome"))
                    .isEqualTo(new BigDecimal("1"));
        }

        @Test
        void collectSumAddsTheMatchedValues() {
            assertThat(evaluateFee("COLLECT SUM", null, 600).value("outcome"))
                    .isEqualTo(new BigDecimal("1350"));
            assertThat(evaluateFee("COLLECT_SUM", null, 600).value("outcome"))
                    .isEqualTo(new BigDecimal("1350"));
        }

        @Test
        void collectMinTakesTheSmallestMatchedValue() {
            assertThat(evaluateFee("COLLECT MIN", null, 600).value("outcome"))
                    .isEqualTo(new BigDecimal("100"));
        }

        @Test
        void collectMaxTakesTheLargestMatchedValue() {
            assertThat(evaluateFee("COLLECT MAX", null, 600).value("outcome"))
                    .isEqualTo(new BigDecimal("1000"));
        }

        @Test
        void declaredAggregationAttributeWinsOverTheHitPolicyDefault() {
            // A plain COLLECT table asked to aggregate sums its matches anyway...
            assertThat(evaluateFee("COLLECT", "SUM", 600).value("outcome"))
                    .isEqualTo(new BigDecimal("1350"));
            // ...and an explicit MIN narrows a COLLECT_SUM table.
            assertThat(evaluateFee("COLLECT_SUM", "MIN", 600).value("outcome"))
                    .isEqualTo(new BigDecimal("100"));
        }

        @Test
        void aggregationDefaultsToTheOneTheHitPolicyImplies() {
            assertThat(feeTable("COLLECT_SUM", null).requireDecision("D").table().effectiveAggregation())
                    .isEqualTo(DmnAggregation.SUM);
            assertThat(feeTable("COLLECT_COUNT", null).requireDecision("D").table().effectiveAggregation())
                    .isEqualTo(DmnAggregation.COUNT);
            assertThat(feeTable("COLLECT", null).requireDecision("D").table().effectiveAggregation())
                    .isEqualTo(DmnAggregation.NONE);
            assertThat(feeTable("FIRST", null).requireDecision("D").table().effectiveAggregation())
                    .isEqualTo(DmnAggregation.NONE);
        }

        @Test
        void unknownAggregationIsRejectedWhenTheDocumentIsParsed() {
            assertThatThrownBy(() -> feeTable("COLLECT", "AVERAGE"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Unknown DMN aggregation");
        }

        @Test
        void noMatchYieldsNoResultRatherThanAnEmptyCollection() {
            DmnEvaluationResult r = evaluateFee("COLLECT", null, 1);
            assertThat(r.matchedRuleIds()).isEmpty();
            assertThat(r.value("outcome")).isNull();
        }
    }

    @Nested
    @DisplayName("output entries")
    class OutputEntries {

        @Test
        void aDashOutputIsTreatedAsNoValue() {
            DmnDecisionRequirements graph = tableOf("UNIQUE", null, "string", List.of(TYPE), List.of(
                    rule("Rule_with_output", "\"approved\"", "\"corporation\""),
                    rule("Rule_without_output", "-", "\"partnership\"")));
            DmnEvaluationResult r = KERNEL.evaluate("D", graph, ctx("businessType", "partnership"));
            assertThat(r.matchedRuleIds()).containsExactly("Rule_without_output");
            assertThat(r.value("outcome")).isNull();
        }

        @Test
        void aDashOutputStaysNullInsideACollect() {
            DmnDecisionRequirements graph = tableOf("COLLECT", null, "string", List.of(TYPE), List.of(
                    rule("Rule_approved", "\"approved\"", "-"),
                    rule("Rule_na", "-", "-")));
            DmnEvaluationResult r = KERNEL.evaluate("D", graph, ctx("businessType", "corporation"));
            assertThat(r.value("outcome")).isEqualTo(Arrays.asList("approved", null));
        }
    }

    // --- fixture plumbing ------------------------------------------------------------

    private record Column(String name, String typeRef) {
    }

    private static final Column TYPE = new Column("businessType", "string");
    private static final Column CAPITAL = new Column("shareCapital", "number");
    private static final Column FEE = new Column("fee", "number");

    private record Rule(String id, List<String> inputs, String output) {
    }

    private static Rule rule(String id, String output, String... inputTests) {
        return new Rule(id, List.of(inputTests), output);
    }

    private static Map<String, Object> ctx(Object... keyValues) {
        Map<String, Object> vars = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            vars.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return vars;
    }

    /**
     * Builds a one-output, N-input document named {@code D}: every rule lists one
     * unary test per column and one output entry, and the columns are read from
     * the context by name.
     */
    private static DmnDecisionRequirements tableOf(String hitPolicy,
                                                 String aggregation,
                                                 String outputTypeRef,
                                                 List<Column> columns,
                                                 List<Rule> rules) {
        StringBuilder inputs = new StringBuilder();
        for (int i = 0; i < columns.size(); i++) {
            Column column = columns.get(i);
            inputs.append("<input id=\"i").append(i).append("\" label=\"").append(column.name()).append("\">")
                    .append("<inputExpression id=\"e").append(i).append("\" typeRef=\"").append(column.typeRef())
                    .append("\"><text>").append(column.name()).append("</text></inputExpression>")
                    .append("</input>");
        }
        StringBuilder ruleXml = new StringBuilder();
        for (Rule rule : rules) {
            if (rule.inputs().size() != columns.size()) {
                throw new IllegalArgumentException("rule " + rule.id() + " lists " + rule.inputs().size()
                        + " input entries but the table has " + columns.size() + " columns");
            }
            String entries = rule.inputs().stream()
                    .map(test -> "<inputEntry><text>" + esc(test) + "</text></inputEntry>")
                    .collect(Collectors.joining());
            ruleXml.append("<rule id=\"").append(esc(rule.id())).append("\">")
                    .append(entries)
                    .append("<outputEntry><text>").append(esc(rule.output())).append("</text></outputEntry>")
                    .append("</rule>");
        }
        String policy = hitPolicy == null ? "" : " hitPolicy=\"" + esc(hitPolicy) + "\"";
        String aggregate = aggregation == null ? "" : " aggregation=\"" + esc(aggregation) + "\"";
        String xml = """
                <definitions xmlns="https://www.omg.org/spec/DMN/20191111/MODEL/" id="HitPolicyFixtures">
                  <decision id="D" name="D">
                    <variable name="D" typeRef="string"/>
                    <decisionTable id="DT"%s%s>
                      %s
                      <output id="o1" name="outcome" typeRef="%s"/>
                      %s
                    </decisionTable>
                  </decision>
                </definitions>
                """.formatted(policy, aggregate, inputs, outputTypeRef, ruleXml);
        return PARSER.parse(xml);
    }

    private static String esc(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
