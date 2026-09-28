package com.ethiopiaone.integration.customwf.dmn;

import com.ethiopiaone.integration.customwf.application.port.out.FeelEvaluator;
import com.ethiopiaone.integration.customwf.application.service.DmnDecisionEvaluator;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnDecisionRequirements;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnEvaluationException;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnEvaluationResult;
import com.ethiopiaone.integration.customwf.infrastructure.engine.dmn.FeelScalaEvaluator;
import com.ethiopiaone.integration.customwf.infrastructure.engine.dmn.parser.DmnXmlParser;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Evaluates the real DMN files shipped in {@code src/main/resources} through the
 * kernel. These are the tables the engine actually has to get right, so they are
 * pinned as regression tests rather than re-typed as fixtures.
 */
class DmnKernelResourceTest {

    private static final FeelEvaluator FEEL = new FeelScalaEvaluator();
    private static final DmnXmlParser PARSER = new DmnXmlParser();
    private static final DmnDecisionEvaluator KERNEL = new DmnDecisionEvaluator(FEEL);

    private static DmnDecisionRequirements businessEligibility;
    private static DmnDecisionRequirements passportGraph;

    @BeforeAll
    static void loadRealDecisions() {
        businessEligibility = PARSER.parse(resource("business-registration-eligibility.dmn"));
        passportGraph = PARSER.parse(resource("passport-eligibility-fee.dmn"));
    }

    @Nested
    @DisplayName("business-registration-eligibility.dmn (FIRST)")
    class BusinessEligibility {

        private DmnEvaluationResult decide(Object businessType, Object capital, Object tax, Object background) {
            Map<String, Object> vars = new HashMap<>();
            vars.put("businessType", businessType);
            vars.put("shareCapital", capital);
            vars.put("taxCleared", tax);
            vars.put("backgroundCleared", background);
            return KERNEL.evaluate("businessEligibility", businessEligibility, vars);
        }

        @Test
        void approvesHealthyCorporationAboveMinimumCapital() {
            DmnEvaluationResult r = decide("corporation", 250000, true, true);
            assertThat(r.value("decision")).isEqualTo("approved");
            assertThat(r.matchedRuleIds()).containsExactly("Rule_approved");
        }

        @Test
        void rejectsCorporationBelowMinimumCapital() {
            DmnEvaluationResult r = decide("corporation", 99999, true, true);
            assertThat(r.value("decision")).isEqualTo("rejected");
            assertThat(r.matchedRuleIds()).containsExactly("Rule_corporation_low_capital");
        }

        @Test
        void usesPerTypeCapitalThresholds() {
            assertThat(decide("partnership", 49999, true, true).value("decision")).isEqualTo("rejected");
            assertThat(decide("partnership", 50000, true, true).value("decision")).isEqualTo("approved");
            assertThat(decide("sole_proprietorship", 9999, true, true).value("decision")).isEqualTo("rejected");
            assertThat(decide("sole_proprietorship", 10000, true, true).value("decision")).isEqualTo("approved");
        }

        @Test
        void firstHitPolicyMeansCheckOrderDecidesTheReason() {
            // tax failure and low capital both apply; the tax rule is listed first.
            DmnEvaluationResult r = decide("corporation", 10, false, false);
            assertThat(r.value("decision")).isEqualTo("rejected");
            assertThat(r.matchedRuleIds()).containsExactly("Rule_tax_failed");
        }

        @Test
        void rejectsOnFailedClearanceChecks() {
            assertThat(decide("corporation", 500000, false, true).matchedRuleIds())
                    .containsExactly("Rule_tax_failed");
            assertThat(decide("corporation", 500000, true, false).matchedRuleIds())
                    .containsExactly("Rule_background_failed");
        }

        @Test
        void dontCareCellsMatchAnyInput() {
            assertThat(decide("cooperative", 1, true, true).value("decision")).isEqualTo("approved");
            assertThat(decide(null, null, true, true).value("decision")).isEqualTo("approved");
        }

        @Test
        void coercesJsonStringNumbersPerDeclaredTypeRef() {
            // A form field submitted as text must still match a number testRef.
            assertThat(decide("sole_proprietorship", "9999", true, true).value("decision")).isEqualTo("rejected");
            assertThat(decide("sole_proprietorship", "10000", true, true).value("decision")).isEqualTo("approved");
            assertThat(decide("partnership", 50000.0, true, true).value("decision")).isEqualTo("approved");
        }

        @Test
        void unparseableNumberIsANonMatchNotAnError() {
            assertThat(decide("partnership", "not-a-number", true, true).value("decision"))
                    .isEqualTo("approved");
        }

        @Test
        void coercesStringBooleans() {
            assertThat(decide("corporation", 250000, "false", "true").matchedRuleIds())
                    .containsExactly("Rule_tax_failed");
        }
    }

    @Nested
    @DisplayName("passport-eligibility-fee.dmn (5-decision DRG, UNIQUE + COLLECT)")
    class PassportGraph {

        private Map<String, Object> vars(Object... kv) {
            Map<String, Object> m = new LinkedHashMap<>();
            for (int i = 0; i + 1 < kv.length; i += 2) {
                m.put(String.valueOf(kv[i]), kv[i + 1]);
            }
            return m;
        }

        @Test
        void parsesAllFiveDecisionsWithTheirHitPolicies() {
            assertThat(passportGraph.decisions()).extracting("id").containsExactly(
                    "Decision_ApplicantCategory", "Decision_PassportService",
                    "Decision_PassportEligibility", "Decision_RequiredDocuments",
                    "Decision_PassportServiceFee");
            assertThat(passportGraph.decisions()).extracting("table.hitPolicy").containsExactly(
                    com.ethiopiaone.integration.customwf.domain.dmn.DmnHitPolicy.UNIQUE,
                    com.ethiopiaone.integration.customwf.domain.dmn.DmnHitPolicy.UNIQUE,
                    com.ethiopiaone.integration.customwf.domain.dmn.DmnHitPolicy.UNIQUE,
                    com.ethiopiaone.integration.customwf.domain.dmn.DmnHitPolicy.COLLECT,
                    com.ethiopiaone.integration.customwf.domain.dmn.DmnHitPolicy.UNIQUE);
        }

        @Test
        void resolvesRequiredDecisionsIntoTheContext() {
            DmnEvaluationResult r = KERNEL.evaluate("Decision_ApplicantCategory", passportGraph,
                    vars("ApplicantAge", 30, "PassportStatus", "EXPIRED"));
            assertThat(r.variableName()).isEqualTo("ApplicantCategory");
            assertThat(r.value("ApplicantCategory")).isEqualTo("ADULT");
        }

        @Test
        void readsSiblingDecisionOutputInAMultiDecisionChain() {
            // Decision_PassportEligibility has no input for age or passport status: it reads
            // ApplicantCategory and PassportService, which it pulls in via requiredDecision.
            DmnEvaluationResult r = KERNEL.evaluate("Decision_PassportEligibility", passportGraph,
                    vars("ApplicantAge", 30, "PassportStatus", "EXPIRED",
                            "RequiredDocumentsValid", true, "ParentPresent", false));
            assertThat(r.value("Eligible")).isEqualTo(Boolean.TRUE);
            assertThat(r.value("EligibilityReason")).isEqualTo("Eligible adult applicant with valid required documents.");
        }

        @Test
        void requiredDecisionChainFeedsTheCollectedTable() {
            // MINOR + EXPIRED + NameChanged: rules 0-2 (expired docs), 10-11 (minor) and 12.
            DmnEvaluationResult r = KERNEL.evaluate("Decision_RequiredDocuments", passportGraph,
                    vars("ApplicantAge", 16, "PassportStatus", "EXPIRED", "NameChanged", true));
            assertThat(r.matchedRuleIds()).hasSize(6);
            // BIRTH_CERTIFICATE legitimately appears twice: rules 2 and 11 both emit it.
            assertThat((List<Object>) r.value("RequiredDocument")).containsExactlyInAnyOrder(
                    "NATIONAL_ID", "EXPIRED_PASSPORT", "BIRTH_CERTIFICATE",
                    "PARENT_PRESENT_IN_PERSON", "BIRTH_CERTIFICATE", "NAME_CHANGE_COURT_LETTER");
        }

        @Test
        void collectHitPolicyGathersEveryMatch() {
            DmnEvaluationResult r = KERNEL.evaluate("Decision_RequiredDocuments", passportGraph,
                    vars("ApplicantAge", 30, "PassportStatus", "EXPIRED", "NameChanged", false));
            assertThat(r.matchedRuleIds()).hasSize(3);
            assertThat((List<Object>) r.value("RequiredDocument")).containsExactly(
                    "NATIONAL_ID", "EXPIRED_PASSPORT", "BIRTH_CERTIFICATE");
        }

        @Test
        void evaluatesNumericFeeTable() {
            DmnEvaluationResult r = KERNEL.evaluate("Decision_PassportServiceFee", passportGraph,
                    vars("PassportType", "RENEWAL", "Reason", "EXPIRED", "ProcessingOption", "2_DAYS"));
            assertThat(r.value("ServiceFee")).isEqualTo(new java.math.BigDecimal("25000"));
        }

        @Test
        void uniqueHitPolicyYieldsNoResultWhenNothingMatches() {
            DmnEvaluationResult r = KERNEL.evaluate("Decision_PassportServiceFee", passportGraph,
                    vars("PassportType", "NONSENSE", "Reason", "NONSENSE", "ProcessingOption", "NONSENSE"));
            assertThat(r.matchedRuleIds()).isEmpty();
            assertThat(r.value("ServiceFee")).isNull();
        }

        @Test
        void detectsCyclicRequiredDecisions() {
            String cyclic = """
                    <definitions xmlns="https://www.omg.org/spec/DMN/20191111/MODEL/" id="cyclic">
                      <decision id="A" name="A">
                        <informationRequirement><requiredDecision href="#B"/></informationRequirement>
                        <decisionTable id="ta" hitPolicy="UNIQUE">
                          <input id="ia"><inputExpression id="ea" typeRef="string"><text>businessType</text></inputExpression></input>
                          <output id="oa" name="oa" typeRef="string"/>
                          <rule id="ra"><inputEntry><text>"corporation"</text></inputEntry><outputEntry><text>"a"</text></outputEntry></rule>
                        </decisionTable>
                      </decision>
                      <decision id="B" name="B">
                        <informationRequirement><requiredDecision href="#A"/></informationRequirement>
                        <decisionTable id="tb" hitPolicy="UNIQUE">
                          <input id="ib"><inputExpression id="eb" typeRef="string"><text>businessType</text></inputExpression></input>
                          <output id="ob" name="ob" typeRef="string"/>
                          <rule id="rb"><inputEntry><text>-</text></inputEntry><outputEntry><text>"b"</text></outputEntry></rule>
                        </decisionTable>
                      </decision>
                    </definitions>
                    """;
            DmnDecisionRequirements graph = PARSER.parse(cyclic);
            assertThatThrownBy(() -> KERNEL.evaluate("A", graph, Map.of("businessType", "corporation")))
                    .isInstanceOf(DmnEvaluationException.class)
                    .hasMessageContaining("Cyclic");
        }
    }

    @Nested
    @DisplayName("other shipped DMN files parse")
    class OtherResources {

        @Test
        void parsesServiceFeeAndPassportEligibilityFiles() {
            for (String name : List.of("Passport_Service_Fee.dmn", "Passport Eligibility.dmn")) {
                DmnDecisionRequirements graph = PARSER.parse(resource(name));
                assertThat(graph.decisions()).as(name).isNotEmpty();
            }
        }
    }

    private static String resource(String name) {
        try (InputStream in = DmnKernelResourceTest.class.getClassLoader().getResourceAsStream(name)) {
            assertThat(in).as("classpath resource " + name).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + name, e);
        }
    }
}
