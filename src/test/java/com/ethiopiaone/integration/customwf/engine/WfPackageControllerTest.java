package com.ethiopiaone.integration.customwf.engine;

import com.ethiopiaone.integration.application.port.out.WorkflowDefinitionRepository;
import com.ethiopiaone.integration.application.port.out.WorkflowEngine;
import com.ethiopiaone.integration.application.service.workflow.ProcessDefinitionMetadataService;
import com.ethiopiaone.integration.application.service.workflow.WorkflowBindingService;
import com.ethiopiaone.integration.application.service.workflow.WorkflowProperties;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
    private InMemoryPackagePorts.Forms forms;
    private InMemoryPackagePorts.ServiceBindings serviceBindings;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        packages = InMemoryPackagePorts.packages();
        InMemoryPackagePorts.PackageDmns packageDmns = InMemoryPackagePorts.packageDmns();
        InMemoryPackagePorts.PackageForms packageForms = InMemoryPackagePorts.packageForms();
        bindings = InMemoryPackagePorts.bindings();
        forms = InMemoryPackagePorts.forms();
        InMemoryPackagePorts.Dmns dmns = InMemoryPackagePorts.dmns();
        InMemoryCustomWfPorts.Definitions definitions = new InMemoryCustomWfPorts.Definitions();
        InMemoryPackagePorts.CatalogServices catalogServices = InMemoryPackagePorts.catalogServices();
        catalogServices.seed(java.util.UUID.fromString(WfPackageServiceTest.PASSPORT_SERVICE_ID));
        serviceBindings = InMemoryPackagePorts.serviceBindings();

        BpmnXmlParser bpmn = new BpmnXmlParser();
        DmnXmlParser dmnParser = new DmnXmlParser();

        WfPackageService service = new WfPackageService(
                packages,
                packageDmns,
                packageForms,
                bindings,
                InMemoryPackagePorts.roleOverrides(),
                forms,
                definitions,
                dmns,
                serviceBindings,
                new CustomWorkflowEngineService(
                        definitions, null, null, null, null, null,
                        new CustomWfModelParserAdapter(bpmn),
                        null, new BpmnDiagramLayoutEngine(bpmn), null, null),
                new CustomWfDmnService(dmns, dmnParser),
                new com.ethiopiaone.integration.customwf.application.service.FormDefinitionService(
                        forms, catalogServices),
                new PackageDescriptorParser(bpmn, dmnParser),
                new PackageValidator(List.of(
                        new CustomDecisionEvalHandler(
                                new CustomWfDmnService(InMemoryPackagePorts.dmns(), new DmnXmlParser()),
                                new DmnDecisionEvaluator(new FeelScalaEvaluator()),
                                org.mockito.Mockito.mock(com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository.class),
                                org.mockito.Mockito.mock(com.ethiopiaone.integration.customwf.application.port.out.WfDmnInputBindingRepository.class)),
                        new CustomSendApplicationEmailHandler(null, null),
                        new CustomSimulationServiceTaskHandler())));

        // The forms catalog rides along on the same in-memory store, so the
        // by-key assertions after a package publish read what publish actually
        // promoted rather than a separately seeded row. The binding service
        // shares serviceBindings with the use case so a P3 bind is visible to
        // both the endpoint's response and the publish-time binding lookups.
        mvc = MockMvcBuilders.standaloneSetup(
                new WfPackageController(service, new WorkflowBindingService(
                        serviceBindings,
                        Mockito.mock(WorkflowDefinitionRepository.class),
                        Mockito.mock(WorkflowEngine.class),
                        new WorkflowProperties(),
                        Mockito.mock(ProcessDefinitionMetadataService.class),
                        catalogServices),
                        json),
                new com.ethiopiaone.integration.customwf.infrastructure.web.controller.FormDefinitionController(
                        new com.ethiopiaone.integration.customwf.application.service.FormDefinitionService(
                                forms, catalogServices)))
                .build();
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
    void uploadingWithoutADmnPartCreatesABpmnOnlyDraft() throws Exception {
        mvc.perform(multipart("/api/v1/packages")
                        .file(new MockMultipartFile("bpmn", "passport.bpmn",
                                MediaType.APPLICATION_XML_VALUE, resource(PASSPORT_BPMN).getBytes(StandardCharsets.UTF_8)))
                        .param("packageKey", PACKAGE_KEY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.packageKey").value(PACKAGE_KEY))
                .andExpect(jsonPath("$.status").value("DRAFT"));

        assertThat(packages.list())
                .as("a BPMN-only package is stored as a DRAFT; the missing decision surfaces at /validate")
                .hasSize(1);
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

    // ----------------------------------------------------- forms (V45, part [])

    @Test
    void uploadingAFormPartAttachesItAndPublishingPromotesIt() throws Exception {
        long id = createDraftWithForm();

        mvc.perform(post("/api/v1/packages/{id}/bindings", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("bindings", List.of(
                                derivedBinding("applicationType", "applicationTypeVar"),
                                derivedBinding("reason", "reasonVar"),
                                derivedBinding("processingOption", "processingOptionVar"))))))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/packages/{id}/publish", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));

        // Lower case on the wire, upper case in the store: getByKey normalises
        // before it looks, which is what makes a hand-typed key still resolve.
        mvc.perform(get("/api/v1/forms/by-key/passport_intake"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formKey").value("PASSPORT_INTAKE"))
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.serviceId").value(WfPackageServiceTest.PASSPORT_SERVICE_ID));
    }

    @Test
    void byKeyIsFourHundredAndFourForAKeyNoPublishedFormCarries() throws Exception {
        mvc.perform(get("/api/v1/forms/by-key/NO_SUCH_KEY"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error")
                        .value(org.hamcrest.Matchers.containsString("NO_SUCH_KEY")));
    }

    @Test
    void aFormPartForAnUnknownServiceIsFourHundredAndCreatesNoPackage() throws Exception {
        mvc.perform(multipart("/api/v1/packages")
                        .file(new MockMultipartFile("bpmn", "passport.bpmn",
                                MediaType.APPLICATION_XML_VALUE, resource(PASSPORT_BPMN).getBytes(StandardCharsets.UTF_8)))
                        .file(new MockMultipartFile("dmn", "fee.dmn",
                                MediaType.APPLICATION_XML_VALUE, resource(SERVICE_FEE_DMN).getBytes(StandardCharsets.UTF_8)))
                        .file(new MockMultipartFile("form", "intake.json",
                                MediaType.APPLICATION_JSON_VALUE, json.writeValueAsString(Map.of(
                                        "serviceId", "99999999-9999-9999-9999-999999999999",
                                        "formKey", "ORPHAN_INTAKE",
                                        "title", "Orphan")).getBytes(StandardCharsets.UTF_8)))
                        .param("packageKey", PACKAGE_KEY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value(org.hamcrest.Matchers.containsString("public_service")));

        assertThat(packages.list())
                .as("A1: a form can never exist without a service behind it, so the package does not either")
                .isEmpty();
    }

    @Test
    void aFormPartThatIsNotJsonIsFourHundredNamingTheFile() throws Exception {
        mvc.perform(multipart("/api/v1/packages")
                        .file(new MockMultipartFile("bpmn", "passport.bpmn",
                                MediaType.APPLICATION_XML_VALUE, resource(PASSPORT_BPMN).getBytes(StandardCharsets.UTF_8)))
                        .file(new MockMultipartFile("dmn", "fee.dmn",
                                MediaType.APPLICATION_XML_VALUE, resource(SERVICE_FEE_DMN).getBytes(StandardCharsets.UTF_8)))
                        .file(new MockMultipartFile("form", "broken.json",
                                MediaType.APPLICATION_JSON_VALUE, "not json at all".getBytes(StandardCharsets.UTF_8)))
                        .param("packageKey", PACKAGE_KEY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value(org.hamcrest.Matchers.containsString("broken.json")));

        assertThat(packages.list()).isEmpty();
    }

    // --------------------------------------------------- service binding (P3)

    @Test
    void bindingAPublishedPackageStoresItsIdAndDefinitionKeyOnTheService() throws Exception {
        long id = publishPackageWithForm();

        mvc.perform(post("/api/v1/packages/{id}/service-binding", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(
                                Map.of("serviceId", WfPackageServiceTest.PASSPORT_SERVICE_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceId").value(WfPackageServiceTest.PASSPORT_SERVICE_ID))
                .andExpect(jsonPath("$.packageId").value(id))
                .andExpect(jsonPath("$.bpmnProcessId").value(PACKAGE_KEY))
                .andExpect(jsonPath("$.active").value(true));

        assertThat(serviceBindings.findByServiceId(java.util.UUID.fromString(WfPackageServiceTest.PASSPORT_SERVICE_ID)))
                .as("package_id is what FormSchemaService.resolveFromDb's package-scoped path reads")
                .hasValueSatisfying(binding -> {
                    assertThat(binding.getPackageId()).isEqualTo(id);
                    assertThat(binding.getBpmnProcessId()).isEqualTo(PACKAGE_KEY);
                });
    }

    @Test
    void bindingRepointsTheLegacyRowInsteadOfAddingASecond() throws Exception {
        java.util.UUID serviceId = java.util.UUID.fromString(WfPackageServiceTest.PASSPORT_SERVICE_ID);
        serviceBindings.seed(com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding.builder()
                .id(java.util.UUID.randomUUID())
                .serviceId(serviceId)
                .serviceName("Passport")
                .serviceCategory("PASSPORT")
                .bpmnProcessId("process-passport-application")
                .processDefinitionKey(2251799813712728L)
                .active(true)
                .lifecycleStatus("ACTIVE")
                .build());

        long id = publishPackageWithForm();
        mvc.perform(post("/api/v1/packages/{id}/service-binding", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("serviceId", serviceId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bpmnProcessId").value(PACKAGE_KEY));

        assertThat(serviceBindings.findAll())
                .as("the 21 legacy rows are repointed in place, never duplicated")
                .hasSize(1)
                .first().satisfies(binding -> {
                    assertThat(binding.getPackageId()).isEqualTo(id);
                    assertThat(binding.getBpmnProcessId()).isEqualTo(PACKAGE_KEY);
                    assertThat(binding.getProcessDefinitionKey()).isEqualTo(2251799813712728L);
                    assertThat(binding.getServiceName()).isEqualTo("Passport");
                });
    }

    @Test
    void bindingToAServiceTheCatalogDoesNotKnowIsFourHundred() throws Exception {
        long id = publishPackageWithForm();

        mvc.perform(post("/api/v1/packages/{id}/service-binding", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "serviceId", "99999999-9999-9999-9999-999999999999"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value(org.hamcrest.Matchers.containsString("public_service")));

        assertThat(serviceBindings.findAll()).isEmpty();
    }

    @Test
    void bindingADraftPackageIsFourHundredBecauseItCouldNeverResolve() throws Exception {
        long id = createDraftWithForm();

        mvc.perform(post("/api/v1/packages/{id}/service-binding", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(
                                Map.of("serviceId", WfPackageServiceTest.PASSPORT_SERVICE_ID))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value(org.hamcrest.Matchers.containsString("PUBLISHED")));

        assertThat(serviceBindings.findAll()).isEmpty();
    }

    @Test
    void bindingWithoutAServiceIdIsFourHundred() throws Exception {
        long id = publishPackageWithForm();

        mvc.perform(post("/api/v1/packages/{id}/service-binding", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        assertThat(serviceBindings.findAll()).isEmpty();
    }

    @Test
    void bindingAnUnknownPackageIsFourHundred() throws Exception {
        mvc.perform(post("/api/v1/packages/{id}/service-binding", 424242L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(
                                Map.of("serviceId", WfPackageServiceTest.PASSPORT_SERVICE_ID))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value(org.hamcrest.Matchers.containsString("Package not found")));
    }

    // ------------------------------------------- V47 service binding + draft save

    @Test
    void creatingAWorkflowBoundToAServiceRecordsTheServiceIdAndAZeroLock() throws Exception {
        mvc.perform(multipart("/api/v1/packages")
                        .file(new MockMultipartFile("bpmn", "passport.bpmn",
                                MediaType.APPLICATION_XML_VALUE, resource(PASSPORT_BPMN).getBytes(StandardCharsets.UTF_8)))
                        .file(new MockMultipartFile("dmn", "fee.dmn",
                                MediaType.APPLICATION_XML_VALUE, resource(SERVICE_FEE_DMN).getBytes(StandardCharsets.UTF_8)))
                        .param("packageKey", PACKAGE_KEY)
                        .param("serviceCatalogId", WfPackageServiceTest.PASSPORT_SERVICE_ID))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.serviceCatalogId").value(WfPackageServiceTest.PASSPORT_SERVICE_ID))
                .andExpect(jsonPath("$.lockVersion").value(0));
    }

    @Test
    void aSecondWorkflowForAServiceThatAlreadyHasOneIsFourHundredNamingTheIncumbent() throws Exception {
        createBoundDraft();

        mvc.perform(multipart("/api/v1/packages")
                        .file(new MockMultipartFile("bpmn", "passport.bpmn",
                                MediaType.APPLICATION_XML_VALUE, resource(PASSPORT_BPMN).getBytes(StandardCharsets.UTF_8)))
                        .file(new MockMultipartFile("dmn", "fee.dmn",
                                MediaType.APPLICATION_XML_VALUE, resource(SERVICE_FEE_DMN).getBytes(StandardCharsets.UTF_8)))
                        .param("packageKey", PACKAGE_KEY)
                        .param("serviceCatalogId", WfPackageServiceTest.PASSPORT_SERVICE_ID))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value(org.hamcrest.Matchers.containsString("already has an active workflow")));
    }

    @Test
    void activeServicesListsAServiceThatOwnsALiveWorkflow() throws Exception {
        long id = createBoundDraft();

        mvc.perform(get("/api/v1/packages/active-services"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].serviceId").value(WfPackageServiceTest.PASSPORT_SERVICE_ID))
                .andExpect(jsonPath("$[0].packageId").value(id))
                .andExpect(jsonPath("$[0].status").value("DRAFT"));
    }

    @Test
    void activeServicesOmitsPackagesWithNoServiceBound() throws Exception {
        createDraft();

        mvc.perform(get("/api/v1/packages/active-services"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void savingADraftInPlaceBumpsTheLockVersionAndKeepsTheService() throws Exception {
        long id = createBoundDraft();

        mvc.perform(saveDraft(id, 0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.serviceCatalogId").value(WfPackageServiceTest.PASSPORT_SERVICE_ID))
                .andExpect(jsonPath("$.lockVersion").value(1));

        assertThat(packages.findById(id).orElseThrow().lockVersion()).isEqualTo(1L);
    }

    @Test
    void savingWithAStaleLockVersionIsFourOhNineAndLeavesTheDraftAlone() throws Exception {
        long id = createBoundDraft();
        mvc.perform(saveDraft(id, 0)).andExpect(status().isOk());

        // The editor still holds lock 0; the stored row is now at 1.
        mvc.perform(saveDraft(id, 0))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.packageId").value(id))
                .andExpect(jsonPath("$.expectedLockVersion").value(0))
                .andExpect(jsonPath("$.actualLockVersion").value(1));

        assertThat(packages.findById(id).orElseThrow().lockVersion())
                .as("a refused save does not advance the lock")
                .isEqualTo(1L);
    }

    @Test
    void gettingAPackageByIdReturnsItsMetadata() throws Exception {
        long id = createBoundDraft();

        mvc.perform(get("/api/v1/packages/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.packageKey").value(PACKAGE_KEY))
                .andExpect(jsonPath("$.serviceCatalogId").value(WfPackageServiceTest.PASSPORT_SERVICE_ID));
    }

    // ----------------------------------------------------------------- helpers

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder saveDraft(
            long id, long expectedLockVersion) throws IOException {
        return multipart("/api/v1/packages/{id}", id)
                .file(new MockMultipartFile("bpmn", "passport.bpmn",
                        MediaType.APPLICATION_XML_VALUE, resource(PASSPORT_BPMN).getBytes(StandardCharsets.UTF_8)))
                .param("name", "Passport Application")
                .param("expectedLockVersion", Long.toString(expectedLockVersion))
                .with(request -> {
                    request.setMethod("PUT");
                    return request;
                });
    }

    private long createBoundDraft() throws Exception {
        String body = mvc.perform(multipart("/api/v1/packages")
                        .file(new MockMultipartFile("bpmn", "passport.bpmn",
                                MediaType.APPLICATION_XML_VALUE, resource(PASSPORT_BPMN).getBytes(StandardCharsets.UTF_8)))
                        .file(new MockMultipartFile("dmn", "fee.dmn",
                                MediaType.APPLICATION_XML_VALUE, resource(SERVICE_FEE_DMN).getBytes(StandardCharsets.UTF_8)))
                        .param("packageKey", PACKAGE_KEY)
                        .param("serviceCatalogId", WfPackageServiceTest.PASSPORT_SERVICE_ID))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asLong();
    }

    /** Form-attached draft, fully DMN-bound, published — the state the bind prompt appears in. */
    private long publishPackageWithForm() throws Exception {
        long id = createDraftWithForm();
        mvc.perform(post("/api/v1/packages/{id}/bindings", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("bindings", List.of(
                                derivedBinding("applicationType", "applicationTypeVar"),
                                derivedBinding("reason", "reasonVar"),
                                derivedBinding("processingOption", "processingOptionVar"))))))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/packages/{id}/publish", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
        return id;
    }

    private long createDraftWithForm() throws Exception {
        String body = mvc.perform(multipart("/api/v1/packages")
                        .file(new MockMultipartFile("bpmn", "passport.bpmn",
                                MediaType.APPLICATION_XML_VALUE, resource(PASSPORT_BPMN).getBytes(StandardCharsets.UTF_8)))
                        .file(new MockMultipartFile("dmn", "fee.dmn",
                                MediaType.APPLICATION_XML_VALUE, resource(SERVICE_FEE_DMN).getBytes(StandardCharsets.UTF_8)))
                        .file(new MockMultipartFile("form", "intake.json",
                                MediaType.APPLICATION_JSON_VALUE, json.writeValueAsString(Map.of(
                                        "serviceId", WfPackageServiceTest.PASSPORT_SERVICE_ID,
                                        "serviceType", "PASSPORT",
                                        "formKey", "passport_intake",
                                        "title", "Passport intake",
                                        "schema", Map.of(
                                                "type", "object",
                                                "properties", Map.of("applicationType", Map.of("type", "string"))),
                                        "variableMapping", Map.of())).getBytes(StandardCharsets.UTF_8)))
                        .param("packageKey", PACKAGE_KEY))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asLong();
    }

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
