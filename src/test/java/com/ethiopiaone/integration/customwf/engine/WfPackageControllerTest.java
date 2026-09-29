package com.ethiopiaone.integration.customwf.engine;

import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfDmnInputBindingRepository;
import com.ethiopiaone.integration.customwf.application.service.CustomWfDmnService;
import com.ethiopiaone.integration.customwf.application.service.CustomWorkflowEngineService;
import com.ethiopiaone.integration.customwf.application.service.DmnDecisionEvaluator;
import com.ethiopiaone.integration.customwf.application.service.PackageValidator;
import com.ethiopiaone.integration.customwf.application.service.WfPackageService;
import com.ethiopiaone.integration.customwf.domain.enums.WfPackageStatus;
import com.ethiopiaone.integration.customwf.infrastructure.engine.dmn.FeelScalaEvaluator;
import com.ethiopiaone.integration.customwf.infrastructure.engine.dmn.parser.DmnXmlParser;
import com.ethiopiaone.integration.customwf.infrastructure.engine.handler.CustomDecisionEvalHandler;
import com.ethiopiaone.integration.customwf.infrastructure.engine.handler.CustomSendApplicationEmailHandler;
import com.ethiopiaone.integration.customwf.infrastructure.engine.handler.CustomSimulationServiceTaskHandler;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.BpmnDiagramLayoutEngine;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.BpmnXmlParser;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.CustomWfModelParserAdapter;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser;
import com.ethiopiaone.integration.customwf.infrastructure.web.controller.WfPackageController;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The package HTTP surface over the real Passport models, with the use case
 * wired to in-memory ports rather than a mock, so the status codes asserted here
 * are the ones the published behaviour actually produces.
 *
 * <p>Standalone MockMvc, not {@code @WebMvcTest}: the point of the publish test
 * is that the 422 comes from a real validation failure, not from a stubbed
 * service. Security annotations are not evaluated — no filter chain and no method
 * proxy in a standalone setup — and the same annotations are on the controller
 * for the real container to enforce.</p>
 */
class WfPackageControllerTest {

    private static final String PASSPORT_BPMN = "custom-passport-process-with-dmn.bpmn";
    private static final String SERVICE_FEE_DMN = "Passport_Service_Fee.dmn";
    private static final String DECISION = "Decision_ServiceFee";
    private static final String PACKAGE_KEY = "passport-application";

    private final ObjectMapper json = new ObjectMapper();

    private InMemoryPackagePorts.Packages packages;
    private InMemoryPackagePorts.Bindings bindings;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        packages = InMemoryPackagePorts.packages();
        InMemoryPackagePorts.PackageDmns packageDmns = InMemoryPackagePorts.packageDmns();
        bindings = InMemoryPackagePorts.bindings();
        InMemoryPackagePorts.Forms forms = InMemoryPackagePorts.forms();
        InMemoryPackagePorts.Dmns dmns = InMemoryPackagePorts.dmns();
        InMemoryCustomWfPorts.Definitions definitions = new InMemoryCustomWfPorts.Definitions();

        BpmnXmlParser bpmn = new BpmnXmlParser();
        DmnXmlParser dmnParser = new DmnXmlParser();

        WfPackageService service = new WfPackageService(
                packages,
                packageDmns,
                bindings,
                InMemoryPackagePorts.roleOverrides(),
                forms,
                definitions,
                dmns,
                InMemoryPackagePorts.serviceBindings(),
                new CustomWorkflowEngineService(
                        definitions, null, null, null, null, null,
                        new CustomWfModelParserAdapter(bpmn),
                        null, new BpmnDiagramLayoutEngine(bpmn), null, null),
                new CustomWfDmnService(dmns, dmnParser),
                new PackageDescriptorParser(bpmn, dmnParser),
                new PackageValidator(List.of(
                        new CustomDecisionEvalHandler(
                                new CustomWfDmnService(InMemoryPackagePorts.dmns(), new DmnXmlParser()),
                                new DmnDecisionEvaluator(new FeelScalaEvaluator()),
                                org.mockito.Mockito.mock(com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository.class),
                                org.mockito.Mockito.mock(com.ethiopiaone.integration.customwf.application.port.out.WfDmnInputBindingRepository.class)),
                        new CustomSendApplicationEmailHandler(null, null),
                        new CustomSimulationServiceTaskHandler())));

        mvc = MockMvcBuilders.standaloneSetup(new WfPackageController(service)).build();
    }

    // ------------------------------------------------------------------ create

    @Test
    void uploadingABpmnAndADmnCreatesADraft() throws Exception {
        mvc.perform(multipart("/api/v1/packages")
                        .file(new MockMultipartFile("bpmn", "passport.bpmn",
                                MediaType.APPLICATION_XML_VALUE, resource(PASSPORT_BPMN).getBytes(StandardCharsets.UTF_8)))
                        .file(new MockMultipartFile("dmn", "fee.dmn",
                                MediaType.APPLICATION_XML_VALUE, resource(SERVICE_FEE_DMN).getBytes(StandardCharsets.UTF_8)))
                        .param("packageKey", PACKAGE_KEY)
                        .param("name", "Passport Application"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.packageKey").value(PACKAGE_KEY))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.publishedAt").doesNotExist())
                .andExpect(jsonPath("$.definitionId").isNumber());

        assertThat(packages.list()).hasSize(1);
    }

    @Test
    void uploadingWithoutADmnPartIsRejected() throws Exception {
        mvc.perform(multipart("/api/v1/packages")
                        .file(new MockMultipartFile("bpmn", "passport.bpmn",
                                MediaType.APPLICATION_XML_VALUE, resource(PASSPORT_BPMN).getBytes(StandardCharsets.UTF_8)))
                        .param("packageKey", PACKAGE_KEY))
                .andExpect(status().is4xxClientError());

        assertThat(packages.list())
                .as("a rejected upload stores nothing")
                .isEmpty();
    }

    // ---------------------------------------------------------------- validate

    @Test
    void validatingAnUnboundPackageIsATwoHundredWithErrors() throws Exception {
        long id = createDraft();

        // A report full of errors is the successful answer to "is this
        // publishable", so it is not a 4xx.
        mvc.perform(post("/api/v1/packages/{id}/validate", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errors").isArray())
                .andExpect(jsonPath("$.errors[?(@.code=='DMN_INPUT_UNBOUND')]").isNotEmpty())
                .andExpect(jsonPath("$.warnings").isArray());
    }

    // ----------------------------------------------------------------- publish

    @Test
    void publishingAPackageWithErrorsIsFourTwentyTwoAndLeavesTheStatusAlone() throws Exception {
        long id = createDraft();

        mvc.perform(post("/api/v1/packages/{id}/publish", id))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors").isNotEmpty())
                .andExpect(jsonPath("$.errors[0].code").isString())
                .andExpect(jsonPath("$.errors[0].subject").isString())
                .andExpect(jsonPath("$.errors[0].message").isString());

        assertThat(packages.findById(id).orElseThrow().status())
                .as("the gate refuses before the first write")
                .isEqualTo(WfPackageStatus.DRAFT);
    }

    @Test
    void publishingAFullyBoundPackageSucceeds() throws Exception {
        long id = createDraft();

        mvc.perform(post("/api/v1/packages/{id}/bindings", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("bindings", List.of(
                                derivedBinding("applicationType", "applicationTypeVar"),
                                derivedBinding("reason", "reasonVar"),
                                derivedBinding("processingOption", "processingOptionVar"))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(3));

        mvc.perform(post("/api/v1/packages/{id}/publish", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.publishedAt").isNotEmpty());

        assertThat(packages.findById(id).orElseThrow().status()).isEqualTo(WfPackageStatus.PUBLISHED);
    }

    @Test
    void aBindingRequestThatBreaksTheSourceShapeIsFourHundred() throws Exception {
        long id = createDraft();

        mvc.perform(post("/api/v1/packages/{id}/bindings", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bindings":[{"decisionId":"%s","inputName":"reason","source":"DERIVED",
                                  "derivedFrom":"reasonVar"}]}""".formatted(DECISION)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(
                        org.hamcrest.Matchers.containsString("derivedMap")));

        assertThat(bindings.findByPackage(id))
                .as("a rejected request stores no row")
                .isEmpty();
    }

    // ----------------------------------------------------------------- helpers

    private long createDraft() throws Exception {
        String body = mvc.perform(multipart("/api/v1/packages")
                        .file(new MockMultipartFile("bpmn", "passport.bpmn",
                                MediaType.APPLICATION_XML_VALUE, resource(PASSPORT_BPMN).getBytes(StandardCharsets.UTF_8)))
                        .file(new MockMultipartFile("dmn", "fee.dmn",
                                MediaType.APPLICATION_XML_VALUE, resource(SERVICE_FEE_DMN).getBytes(StandardCharsets.UTF_8)))
                        .param("packageKey", PACKAGE_KEY))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asLong();
    }

    private static Map<String, Object> derivedBinding(String input, String derivedFrom) {
        return Map.of(
                "decisionId", DECISION,
                "inputName", input,
                "source", "DERIVED",
                "derivedFrom", derivedFrom,
                "derivedMap", Map.of());
    }

    private static String resource(String name) {
        try (InputStream in = WfPackageControllerTest.class.getClassLoader().getResourceAsStream(name)) {
            if (in == null) {
                throw new IllegalStateException("Missing classpath resource " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + name, e);
        }
    }
}
