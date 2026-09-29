package com.ethiopiaone.integration.customwf.engine;

import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfDmnInputBindingRepository;
import com.ethiopiaone.integration.customwf.application.service.CustomWfDmnService;
import com.ethiopiaone.integration.customwf.application.service.CustomWorkflowEngineService;
import com.ethiopiaone.integration.customwf.application.service.DmnDecisionEvaluator;
import com.ethiopiaone.integration.customwf.application.service.PackageValidator;
import com.ethiopiaone.integration.customwf.application.service.WfPackageService;
import com.ethiopiaone.integration.customwf.domain.enums.FormDefinitionStatus;
import com.ethiopiaone.integration.customwf.domain.enums.WfDmnInputBindingSource;
import com.ethiopiaone.integration.customwf.domain.enums.WfPackageStatus;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.exception.PackageValidationFailedException;
import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.customwf.domain.model.ValidationReport;
import com.ethiopiaone.integration.customwf.domain.model.WfDmnInputBinding;
import com.ethiopiaone.integration.customwf.domain.model.WfPackage;
import com.ethiopiaone.integration.customwf.infrastructure.engine.dmn.FeelScalaEvaluator;
import com.ethiopiaone.integration.customwf.infrastructure.engine.dmn.parser.DmnXmlParser;
import com.ethiopiaone.integration.customwf.infrastructure.engine.handler.CustomDecisionEvalHandler;
import com.ethiopiaone.integration.customwf.infrastructure.engine.handler.CustomSendApplicationEmailHandler;
import com.ethiopiaone.integration.customwf.infrastructure.engine.handler.CustomSimulationServiceTaskHandler;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.BpmnDiagramLayoutEngine;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.BpmnXmlParser;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.CustomWfModelParserAdapter;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser;
import com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding;
import com.ethiopiaone.integration.domain.model.form.FormFieldDefinition;
import com.ethiopiaone.integration.domain.model.form.FormFieldType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The package use case end to end over the real canonical Passport models, with
 * only the persistence and the engine's unrelated collaborators stubbed.
 *
 * <p>Deploy is genuinely exercised: the BPMN goes through the same
 * {@code diagramLayoutEngine.ensureDiagram} and version numbering production uses,
 * so "the package points at a definition that can be re-parsed" is an observed
 * fact here rather than an assumption.</p>
 */
class WfPackageServiceTest {

    private static final String PASSPORT_BPMN = "custom-passport-process-with-dmn.bpmn";
    private static final String SERVICE_FEE_DMN = "Passport_Service_Fee.dmn";
    private static final String DECISION = "Decision_ServiceFee";
    private static final String PACKAGE_KEY = "passport-application";
    private static final String PASSPORT_SERVICE_ID = "11111111-1111-1111-1111-111111111111";

    private InMemoryPackagePorts.Packages packages;
    private InMemoryPackagePorts.PackageDmns packageDmns;
    private InMemoryPackagePorts.Bindings bindings;
    private InMemoryPackagePorts.RoleOverrides roleOverrides;
    private InMemoryPackagePorts.Forms forms;
    private InMemoryPackagePorts.Dmns dmns;
    private InMemoryPackagePorts.ServiceBindings serviceBindings;
    private InMemoryCustomWfPorts.Definitions definitions;
    private WfPackageService service;

    @BeforeEach
    void setUp() {
        packages = InMemoryPackagePorts.packages();
        packageDmns = InMemoryPackagePorts.packageDmns();
        bindings = InMemoryPackagePorts.bindings();
        roleOverrides = InMemoryPackagePorts.roleOverrides();
        forms = InMemoryPackagePorts.forms();
        dmns = InMemoryPackagePorts.dmns();
        serviceBindings = InMemoryPackagePorts.serviceBindings();
        definitions = new InMemoryCustomWfPorts.Definitions();

        BpmnXmlParser bpmn = new BpmnXmlParser();
        DmnXmlParser dmnParser = new DmnXmlParser();
        PackageDescriptorParser descriptorParser = new PackageDescriptorParser(bpmn, dmnParser);

        service = new WfPackageService(
                packages,
                packageDmns,
                bindings,
                roleOverrides,
                forms,
                definitions,
                dmns,
                serviceBindings,
                engine(definitions, bpmn),
                new CustomWfDmnService(dmns, dmnParser),
                descriptorParser,
                new PackageValidator(List.of(
                        new CustomDecisionEvalHandler(
                                new CustomWfDmnService(InMemoryPackagePorts.dmns(), new DmnXmlParser()),
                                new DmnDecisionEvaluator(new FeelScalaEvaluator()),
                                org.mockito.Mockito.mock(com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository.class),
                                org.mockito.Mockito.mock(com.ethiopiaone.integration.customwf.application.port.out.WfDmnInputBindingRepository.class)),
                        new CustomSendApplicationEmailHandler(null, null),
                        new CustomSimulationServiceTaskHandler())));
    }

    // ------------------------------------------------------------------- draft

    @Test
    void aCreatedDraftIsNotPublishableYetAndCarriesTheDecision() {
        WfPackage draft = passportDraft();

        assertThat(draft.status()).isEqualTo(WfPackageStatus.DRAFT);
        assertThat(draft.version()).isEqualTo(1);
        assertThat(draft.publishedAt()).isNull();
        assertThat(draft.definitionId()).isNotNull();

        // The decision is attached, so check 2 passes; the three inputs are not
        // bound, so publishing is refused.
        ValidationReport report = service.validate(draft.id());
        assertThat(report.errors())
                .filteredOn(f -> f.code().equals(PackageValidator.DMN_INPUT_UNBOUND))
                .hasSize(3);
        assertThat(report.errors())
                .noneMatch(f -> f.code().equals(PackageValidator.DECISION_NOT_ATTACHED));
    }

    @Test
    void aSecondDraftOfTheSameKeyTakesTheNextVersion() {
        service.createDraft(PACKAGE_KEY, "Passport", resource(PASSPORT_BPMN), List.of(resource(SERVICE_FEE_DMN)));
        WfPackage second = service.createDraft(PACKAGE_KEY, "Passport", resource(PASSPORT_BPMN),
                List.of(resource(SERVICE_FEE_DMN)));

        assertThat(second.version()).isEqualTo(2);
        assertThat(second.id()).isNotEqualTo(service.list().get(0).id());
    }

    @Test
    void aDraftWithNoDmnDeclaresNoDecisionsAndIsUnpublishable() {
        // The HTTP layer demands at least one 'dmn' part; the use case does not, so
        // the shape stays representable for a caller assembling a package by hand.
        WfPackage draft = service.createDraft("no-decision", "No DMN", resource(PASSPORT_BPMN), List.of());

        assertThat(service.descriptor(draft.id()).decisions()).isEmpty();

        // The BPMN still calls Decision_ServiceFee, and nothing declares it, so
        // check 2 fires from the task side. A package whose process reaches for a
        // decision it does not ship is exactly the case this gate exists for.
        ValidationReport report = service.validate(draft.id());
        assertThat(report.errors())
                .filteredOn(f -> f.code().equals(PackageValidator.DECISION_NOT_ATTACHED))
                .singleElement()
                .satisfies(f -> assertThat(f.subject()).isEqualTo("Decision_ServiceFee"));
        assertThat(report.errors())
                .noneMatch(f -> f.code().equals(PackageValidator.DMN_INPUT_UNBOUND));
    }

    // ------------------------------------------------------------------ publish

    @Test
    void publishingAPackageWithErrorsLeavesTheStatusUntouched() {
        WfPackage draft = passportDraft();

        assertThatThrownBy(() -> service.publish(draft.id()))
                .isInstanceOf(PackageValidationFailedException.class)
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.type(PackageValidationFailedException.class))
                .satisfies(failure -> {
                    assertThat(failure.getReport().hasErrors()).isTrue();
                    assertThat(failure.getReport().errors())
                            .anyMatch(f -> f.subject().equals(DECISION + "#applicationType"));
                });

        // Re-read from the store: not a snapshot of an in-memory object, the row.
        WfPackage reloaded = service.get(draft.id());
        assertThat(reloaded.status())
                .as("a rejected publish never writes, so no rollback has to undo anything")
                .isEqualTo(WfPackageStatus.DRAFT);
        assertThat(reloaded.publishedAt()).isNull();
    }

    @Test
    void aFullyBoundPackagePublishesAndStaysPublished() {
        WfPackage draft = passportDraft();
        service.replaceBindings(draft.id(), List.of(
                binding("applicationType", "applicationTypeVar"),
                binding("reason", "reasonVar"),
                binding("processingOption", "processingOptionVar")));

        WfPackage published = service.publish(draft.id());

        assertThat(published.status()).isEqualTo(WfPackageStatus.PUBLISHED);
        assertThat(published.publishedAt()).isNotNull();
        assertThat(service.get(draft.id()).status()).isEqualTo(WfPackageStatus.PUBLISHED);
    }

    @Test
    void publishingANewVersionRetiresTheIncumbentOfTheSameKey() {
        WfPackage v1 = passportDraft();
        bindAll(v1.id());
        service.publish(v1.id());

        WfPackage v2 = service.createDraft(PACKAGE_KEY, "Passport", resource(PASSPORT_BPMN),
                List.of(resource(SERVICE_FEE_DMN)));
        bindAll(v2.id());
        service.publish(v2.id());

        // uq_wf_package_published admits one live row per key, so the retirement is
        // part of publishing, not a separate cleanup.
        assertThat(service.get(v1.id()).status()).isEqualTo(WfPackageStatus.RETIRED);
        assertThat(service.get(v2.id()).status()).isEqualTo(WfPackageStatus.PUBLISHED);
        assertThat(packages.findPublishedByKey(PACKAGE_KEY)).map(WfPackage::id).contains(v2.id());
    }

    @Test
    void aRetiredPackageCanNeitherBePublishedNorHaveItsBindingsChanged() {
        WfPackage v1 = passportDraft();
        bindAll(v1.id());
        service.publish(v1.id());
        WfPackage v2 = service.createDraft(PACKAGE_KEY, "Passport", resource(PASSPORT_BPMN),
                List.of(resource(SERVICE_FEE_DMN)));
        bindAll(v2.id());
        service.publish(v2.id());

        assertThatThrownBy(() -> service.publish(v1.id()))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("RETIRED");
        assertThatThrownBy(() -> service.replaceBindings(v1.id(), List.of()))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("RETIRED");
    }

    // ----------------------------------------------------------------- bindings

    @Test
    void replacingBindingsIsReplaceNotMerge() {
        WfPackage draft = passportDraft();
        service.replaceBindings(draft.id(), List.of(
                binding("applicationType", "applicationTypeVar"),
                binding("reason", "reasonVar"),
                binding("processingOption", "processingOptionVar")));

        // The caller drops 'reason': the stored row must go, not linger and keep
        // satisfying check 1 for an input the author no longer sources.
        List<WfDmnInputBinding> after = service.replaceBindings(draft.id(), List.of(
                binding("applicationType", "applicationTypeVar"),
                binding("processingOption", "processingOptionVar")));

        assertThat(after).extracting(WfDmnInputBinding::inputName)
                .containsExactly("applicationType", "processingOption");
        assertThat(bindings.findByPackage(draft.id())).hasSize(2);
    }

    @Test
    void rebindingAnExistingRowKeepsItsIdentity() {
        WfPackage draft = passportDraft();
        WfDmnInputBinding first = service.replaceBindings(draft.id(),
                List.of(binding("reason", "reasonVar"))).get(0);

        WfDmnInputBinding second = service.replaceBindings(draft.id(),
                List.of(binding("reason", "someOtherVar"))).get(0);

        assertThat(second.id())
                .as("a (decisionId, inputName) already present is an UPDATE, not an INSERT")
                .isEqualTo(first.id());
        assertThat(second.derivedFrom()).isEqualTo("someOtherVar");
    }

    @Test
    void aFormFieldBindingNamingAKeyTheServiceFormLacksIsAnError() {
        WfPackage draft = passportDraft();
        seedPassportForm(draft.id(), field("applicationType"), field("reason"));

        service.replaceBindings(draft.id(), List.of(
                formField("applicationType", "applicationType"),
                formField("reason", "reason"),
                formField("processingOption", "typoedField")));

        ValidationReport report = service.validate(draft.id());

        assertThat(report.errors())
                .filteredOn(f -> f.code().equals(PackageValidator.FORM_FIELD_NOT_IN_TARGET_FORM))
                .singleElement()
                .satisfies(f -> {
                    assertThat(f.subject()).isEqualTo("Decision_ServiceFee#processingOption");
                    assertThat(f.message()).contains("typoedField");
                });
    }

    @Test
    void aReachableFormThatDeclaresNoFieldsYetRejectsEveryKey() {
        WfPackage draft = passportDraft();
        seedPassportForm(draft.id());

        service.replaceBindings(draft.id(), List.of(
                formField("applicationType", "applicationType"),
                formField("reason", "reason"),
                formField("processingOption", "processingOption")));

        // An author who has created the form but not yet its fields gets told so,
        // rather than a green publish that will fail at runtime on a missing key.
        assertThat(service.validate(draft.id()).errors())
                .filteredOn(f -> f.code().equals(PackageValidator.FORM_FIELD_NOT_IN_TARGET_FORM))
                .hasSize(3);
    }

    @Test
    void formFieldKeysAreNotJudgedWhileNoServiceReachesThePackage() {
        WfPackage draft = passportDraft();
        service.replaceBindings(draft.id(), List.of(
                formField("applicationType", "applicationType"),
                formField("reason", "reason"),
                formField("processingOption", "processingOption")));

        // The package is not routed to any service, so there is no form to check
        // against. Reporting an error here would make every package that is
        // authored before it is catalogued permanently unpublishable.
        assertThat(service.validate(draft.id()).errors()).isEmpty();
    }

    @Test
    void aBindingThatBreaksTheSourceShapeIsRejectedByName() {
        WfPackage draft = passportDraft();

        assertThatThrownBy(() -> service.replaceBindings(draft.id(), List.of(
                new WfDmnInputBinding(null, null, DECISION, "applicationType", WfDmnInputBindingSource.FORM_FIELD,
                        "applicationType", "alsoDerived", Map.of(), null))))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("Decision_ServiceFee#applicationType");

        assertThatThrownBy(() -> service.replaceBindings(draft.id(), List.of(
                new WfDmnInputBinding(null, null, DECISION, "reason", WfDmnInputBindingSource.DERIVED,
                        null, "reasonVar", null, null))))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("derivedMap");

        assertThatThrownBy(() -> service.replaceBindings(draft.id(), List.of(
                new WfDmnInputBinding(null, null, DECISION, "processingOption", null, null, null, null, null))))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("source");

        assertThat(bindings.findByPackage(draft.id())).isEmpty();
    }

    @Test
    void theSameInputCannotBeBoundTwiceInOneRequest() {
        WfPackage draft = passportDraft();

        assertThatThrownBy(() -> service.replaceBindings(draft.id(), List.of(
                binding("reason", "reasonVar"), binding("reason", "anotherVar"))))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("Duplicate binding");
    }

    // ------------------------------------------------------------------ helpers

    private WfPackage passportDraft() {
        return service.createDraft(PACKAGE_KEY, "Passport", resource(PASSPORT_BPMN),
                List.of(resource(SERVICE_FEE_DMN)));
    }

    private void bindAll(Long packageId) {
        service.replaceBindings(packageId, List.of(
                binding("applicationType", "applicationTypeVar"),
                binding("reason", "reasonVar"),
                binding("processingOption", "processingOptionVar")));
    }

    /** Routes a service to the package and gives it a form, as cataloguing would. */
    private void seedPassportForm(Long packageId, FormFieldDefinition... fields) {
        UUID serviceId = UUID.fromString(PASSPORT_SERVICE_ID);
        serviceBindings.seed(ServiceWorkflowBinding.builder()
                .id(UUID.randomUUID())
                .serviceId(serviceId)
                .serviceName("Passport")
                .serviceCategory("PASSPORT")
                .packageId(packageId)
                .active(true)
                .build());
        forms.save(new FormDefinition(
                null, serviceId, "PASSPORT", 1, "Passport", List.of(fields),
                null,
                FormDefinitionStatus.DRAFT, null, null));
    }

    private static FormFieldDefinition field(String key) {
        FormFieldDefinition field = new FormFieldDefinition();
        field.setKey(key);
        field.setLabel(key);
        field.setType(FormFieldType.TEXT);
        return field;
    }

    private static WfDmnInputBinding binding(String input, String derivedFrom) {
        return new WfDmnInputBinding(null, null, DECISION, input, WfDmnInputBindingSource.DERIVED,
                null, derivedFrom, Map.of(), null);
    }

    private static WfDmnInputBinding formField(String input, String fieldKey) {
        return new WfDmnInputBinding(null, null, DECISION, input, WfDmnInputBindingSource.FORM_FIELD,
                fieldKey, null, null, null);
    }

    /**
     * The real engine service, with the collaborators {@code deploy} never
     * touches left null. Deploy is the only method this test calls, and it uses
     * the definition repository, the layout engine and the model parser.
     */
    private static CustomWorkflowEngineService engine(InMemoryCustomWfPorts.Definitions definitions, BpmnXmlParser bpmn) {
        return new CustomWorkflowEngineService(
                definitions, null, null, null, null, null,
                new CustomWfModelParserAdapter(bpmn),
                null, new BpmnDiagramLayoutEngine(bpmn), null, null);
    }

    private static String resource(String name) {
        try (InputStream in = WfPackageServiceTest.class.getClassLoader().getResourceAsStream(name)) {
            assertThat(in).as("classpath resource " + name).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + name, e);
        }
    }
}
