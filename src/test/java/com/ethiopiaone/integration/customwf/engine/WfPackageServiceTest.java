package com.ethiopiaone.integration.customwf.engine;

import com.ethiopiaone.integration.customwf.application.port.out.CustomWfInstanceRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfDmnInputBindingRepository;
import com.ethiopiaone.integration.customwf.application.service.CustomWfDmnService;
import com.ethiopiaone.integration.customwf.application.service.CustomWorkflowEngineService;
import com.ethiopiaone.integration.customwf.application.service.DmnDecisionEvaluator;
import com.ethiopiaone.integration.customwf.application.service.FormDefinitionService;
import com.ethiopiaone.integration.customwf.application.service.PackageValidator;
import com.ethiopiaone.integration.customwf.application.service.WfPackageService;
import com.ethiopiaone.integration.customwf.application.service.dto.PackageFormDraft;
import com.ethiopiaone.integration.customwf.domain.enums.FormDefinitionStatus;
import com.ethiopiaone.integration.customwf.domain.enums.WfDmnInputBindingSource;
import com.ethiopiaone.integration.customwf.domain.enums.WfPackageStatus;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.exception.PackageValidationFailedException;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDmn;
import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.customwf.domain.model.ValidationReport;
import com.ethiopiaone.integration.customwf.domain.model.WfDmnInputBinding;
import com.ethiopiaone.integration.customwf.domain.model.WfPackage;
import com.ethiopiaone.integration.customwf.domain.model.WfPackageDmn;
import com.ethiopiaone.integration.customwf.domain.model.WfPackageForm;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
    static final String PASSPORT_SERVICE_ID = "11111111-1111-1111-1111-111111111111";

    private InMemoryPackagePorts.Packages packages;
    private InMemoryPackagePorts.PackageDmns packageDmns;
    private InMemoryPackagePorts.PackageForms packageForms;
    private InMemoryPackagePorts.Bindings bindings;
    private InMemoryPackagePorts.RoleOverrides roleOverrides;
    private InMemoryPackagePorts.Forms forms;
    private InMemoryPackagePorts.Dmns dmns;
    private InMemoryPackagePorts.ServiceBindings serviceBindings;
    private InMemoryPackagePorts.CatalogServices catalogServices;
    private InMemoryCustomWfPorts.Definitions definitions;
    private WfPackageService service;

    @BeforeEach
    void setUp() {
        packages = InMemoryPackagePorts.packages();
        packageDmns = InMemoryPackagePorts.packageDmns();
        packageForms = InMemoryPackagePorts.packageForms();
        bindings = InMemoryPackagePorts.bindings();
        roleOverrides = InMemoryPackagePorts.roleOverrides();
        forms = InMemoryPackagePorts.forms();
        dmns = InMemoryPackagePorts.dmns();
        serviceBindings = InMemoryPackagePorts.serviceBindings();
        definitions = new InMemoryCustomWfPorts.Definitions();
        catalogServices = InMemoryPackagePorts.catalogServices();
        catalogServices.seed(UUID.fromString(PASSPORT_SERVICE_ID));

        BpmnXmlParser bpmn = new BpmnXmlParser();
        DmnXmlParser dmnParser = new DmnXmlParser();
        PackageDescriptorParser descriptorParser = new PackageDescriptorParser(bpmn, dmnParser);

        service = new WfPackageService(
                packages,
                packageDmns,
                packageForms,
                bindings,
                roleOverrides,
                forms,
                definitions,
                dmns,
                serviceBindings,
                engine(definitions, bpmn),
                new CustomWfDmnService(dmns, dmnParser),
                new FormDefinitionService(forms, catalogServices),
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
        publishDmns(draft.id());

        WfPackage published = service.publish(draft.id());

        assertThat(published.status()).isEqualTo(WfPackageStatus.PUBLISHED);
        assertThat(published.publishedAt()).isNotNull();
        assertThat(service.get(draft.id()).status()).isEqualTo(WfPackageStatus.PUBLISHED);
    }

    @Test
    void publishingANewVersionRetiresTheIncumbentOfTheSameKey() {
        WfPackage v1 = passportDraft();
        bindAll(v1.id());
        publishDmns(v1.id());
        service.publish(v1.id());

        WfPackage v2 = service.createDraft(PACKAGE_KEY, "Passport", resource(PASSPORT_BPMN),
                List.of(resource(SERVICE_FEE_DMN)));
        bindAll(v2.id());
        publishDmns(v2.id());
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
        publishDmns(v1.id());
        service.publish(v1.id());
        WfPackage v2 = service.createDraft(PACKAGE_KEY, "Passport", resource(PASSPORT_BPMN),
                List.of(resource(SERVICE_FEE_DMN)));
        bindAll(v2.id());
        publishDmns(v2.id());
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
        seedPassportForm(draft.id(), "applicationType", "reason");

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

    // --------------------------------------------------- auto-bind (modeler flow)

    @Test
    void validatingADraftAutoBindsUnboundInputsMatchingAttachedFormFields() {
        // The modeler flow: a package whose intake form's field names ARE the
        // DMN input names, and no bindings editor call. Validation must bind
        // each unbound input to its same-named field instead of rejecting it.
        WfPackage draft = service.createDraft(PACKAGE_KEY, "Passport", resource(PASSPORT_BPMN),
                List.of(resource(SERVICE_FEE_DMN)), List.of(matchingIntakeForm()));

        assertThat(service.validate(draft.id()).errors())
                .as("every input now has a form-field source, so nothing is unbound")
                .isEmpty();

        List<WfDmnInputBinding> created = bindings.findByPackage(draft.id());
        assertThat(created).hasSize(3);
        assertThat(created).allSatisfy(binding -> {
            assertThat(binding.source()).isEqualTo(WfDmnInputBindingSource.FORM_FIELD);
            assertThat(binding.formFieldKey()).isEqualTo(binding.inputName());
        });

        // Idempotent: a second validation creates no duplicate rows.
        service.validate(draft.id());
        assertThat(bindings.findByPackage(draft.id())).hasSize(3);
    }

    @Test
    void validatingADraftLeavesInputsWithNoMatchingFieldUnbound() {
        // The attached form only carries 'applicationType'; reason and
        // processingOption have no same-named field, so they must stay unbound
        // errors — auto-binding must not invent sources that cannot be read.
        WfPackage draft = service.createDraft(PACKAGE_KEY, "Passport", resource(PASSPORT_BPMN),
                List.of(resource(SERVICE_FEE_DMN)), List.of(intakeForm()));

        ValidationReport report = service.validate(draft.id());

        assertThat(report.errors())
                .filteredOn(f -> f.code().equals(PackageValidator.DMN_INPUT_UNBOUND))
                .hasSize(2);
        assertThat(bindings.findByPackage(draft.id()))
                .singleElement()
                .satisfies(binding -> {
                    assertThat(binding.inputName()).isEqualTo("applicationType");
                    assertThat(binding.source()).isEqualTo(WfDmnInputBindingSource.FORM_FIELD);
                });
    }

    @Test
    void aDraftWithNoReachableFormAutoBindsNothing() {
        // No attached form and no service routed to the package: nothing to match
        // field keys against, so all three inputs stay unbound (the pre-change
        // behaviour, preserved for the standalone-BPMN authoring path).
        WfPackage draft = passportDraft();

        assertThat(service.validate(draft.id()).errors())
                .filteredOn(f -> f.code().equals(PackageValidator.DMN_INPUT_UNBOUND))
                .hasSize(3);
        assertThat(bindings.findByPackage(draft.id())).isEmpty();
    }

    // ---------------------------------------------- publish-time lifecycle gate

    @Test
    void publishingIsRejectedWhileTheRoutedServicesOnlyHaveDraftForms() {
        WfPackage draft = passportDraft();
        seedPassportForm(draft.id(), "applicationType");
        bindAllReadingAFormField(draft.id());

        assertThatThrownBy(() -> service.publish(draft.id()))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("no PUBLISHED form");

        assertThat(service.get(draft.id()).status())
                .as("a rejected publish must not write")
                .isEqualTo(WfPackageStatus.DRAFT);
    }

    @Test
    void publishingSucceedsOnceTheFormIsPublished() {
        WfPackage draft = passportDraft();
        FormDefinition seeded = seedPassportForm(draft.id(), "applicationType");
        bindAllReadingAFormField(draft.id());

        publishForm(seeded);
        publishDmns(draft.id());

        WfPackage published = service.publish(draft.id());
        assertThat(published.status()).isEqualTo(WfPackageStatus.PUBLISHED);
    }

    @Test
    void publishingIsRejectedWhenAnAttachedDmnIsNoLongerActive() {
        WfPackage draft = passportDraft();
        bindAll(draft.id());

        // The graph was deactivated after the draft was authored.
        CustomWfDmn attached = dmns.findAll().get(0);
        dmns.save(new CustomWfDmn(
                attached.id(), attached.dmnKey(), attached.name(), attached.namespace(),
                attached.version(), attached.dmnXml(), attached.decisionIds(),
                "RETIRED", false, attached.deployedAt()));

        assertThatThrownBy(() -> service.publish(draft.id()))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("is not published");

        assertThat(service.get(draft.id()).status()).isEqualTo(WfPackageStatus.DRAFT);
    }

    @Test
    void theGateReportsEveryUnpublishedReferenceAtOnce() {
        WfPackage draft = passportDraft();
        seedPassportForm(draft.id(), "applicationType");
        bindAllReadingAFormField(draft.id());
        CustomWfDmn attached = dmns.findAll().get(0);
        dmns.save(new CustomWfDmn(
                attached.id(), attached.dmnKey(), attached.name(), attached.namespace(),
                attached.version(), attached.dmnXml(), attached.decisionIds(),
                "RETIRED", false, attached.deployedAt()));

        // One round trip reports both problems, not one per attempt.
        assertThatThrownBy(() -> service.publish(draft.id()))
                .hasMessageContaining("no PUBLISHED form")
                .hasMessageContaining("is not published");
    }

    // -------------------------------------------------- package forms (V45)

    @Test
    void aPackageUploadCreatesItsFormsAsDraftsAndPublishingPromotesThem() {
        WfPackage draft = service.createDraft(PACKAGE_KEY, "Passport", resource(PASSPORT_BPMN),
                List.of(resource(SERVICE_FEE_DMN)), List.of(intakeForm()));

        List<WfPackageForm> attached = packageForms.findByPackage(draft.id());
        assertThat(attached).hasSize(1);
        FormDefinition created = requireForm(attached.get(0).formId());
        assertThat(created.status()).isEqualTo(FormDefinitionStatus.DRAFT);
        assertThat(created.formKey())
                .as("the authored key is normalised to upper case on write")
                .isEqualTo("PASSPORT_INTAKE");
        assertThat(created.version()).isEqualTo(1);

        bindAll(draft.id());
        publishDmns(draft.id());
        service.publish(draft.id());

        assertThat(requireForm(attached.get(0).formId()).status())
                .as("publishing the package publishes its forms in the same transaction")
                .isEqualTo(FormDefinitionStatus.PUBLISHED);
    }

    @Test
    void publishingASecondVersionPromotesItsFormAndRetiresThePriorLineage() {
        WfPackage v1 = service.createDraft(PACKAGE_KEY, "Passport", resource(PASSPORT_BPMN),
                List.of(resource(SERVICE_FEE_DMN)), List.of(intakeForm()));
        Long firstFormId = packageForms.findByPackage(v1.id()).get(0).formId();
        bindAll(v1.id());
        publishDmns(v1.id());
        service.publish(v1.id());

        WfPackage v2 = service.createDraft(PACKAGE_KEY, "Passport", resource(PASSPORT_BPMN),
                List.of(resource(SERVICE_FEE_DMN)), List.of(intakeForm()));
        Long secondFormId = packageForms.findByPackage(v2.id()).get(0).formId();
        assertThat(secondFormId).isNotEqualTo(firstFormId);
        assertThat(requireForm(secondFormId).version())
                .as("one more version of the same (service, type), not a replacement")
                .isEqualTo(2);
        bindAll(v2.id());
        publishDmns(v2.id());
        service.publish(v2.id());

        assertThat(requireForm(firstFormId).status())
                .as("uq_form_definition_published admits one live row per (service, type)")
                .isEqualTo(FormDefinitionStatus.RETIRED);
        assertThat(requireForm(secondFormId).status()).isEqualTo(FormDefinitionStatus.PUBLISHED);
    }

    @Test
    void publishingIsRejectedWhenAnAttachedFormIsRetired() {
        WfPackage draft = service.createDraft(PACKAGE_KEY, "Passport", resource(PASSPORT_BPMN),
                List.of(resource(SERVICE_FEE_DMN)), List.of(intakeForm()));
        FormDefinition form = requireForm(packageForms.findByPackage(draft.id()).get(0).formId());
        forms.save(new FormDefinition(
                form.id(), form.serviceId(), form.serviceType(), form.formKey(), form.version(),
                form.title(), form.fields(), form.variableMapping(),
                FormDefinitionStatus.RETIRED, form.createdAt(), form.updatedAt()));
        bindAll(draft.id());

        assertThatThrownBy(() -> service.publish(draft.id()))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("RETIRED");
        assertThat(service.get(draft.id()).status()).isEqualTo(WfPackageStatus.DRAFT);
    }

    @Test
    void publishingIsRejectedWhenAnotherServiceAlreadyOwnsTheKey() {
        WfPackage draft = service.createDraft(PACKAGE_KEY, "Passport", resource(PASSPORT_BPMN),
                List.of(resource(SERVICE_FEE_DMN)), List.of(intakeForm()));
        bindAll(draft.id());

        // A different lineage published the same key first: uq_form_definition_key_published
        // allows it, so the clash must surface as a 400 naming both owners.
        UUID otherService = UUID.nameUUIDFromBytes("business-registration".getBytes(StandardCharsets.UTF_8));
        catalogServices.seed(otherService);
        forms.save(new FormDefinition(
                null, otherService, null, "PASSPORT_INTAKE", 1, "Business registration",
                Map.of(), null, FormDefinitionStatus.PUBLISHED, null, null));

        assertThatThrownBy(() -> service.publish(draft.id()))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("already PUBLISHED");
        assertThat(service.get(draft.id()).status()).isEqualTo(WfPackageStatus.DRAFT);
    }

    // ------------------------------------------- publish gate: key-level (P7)

    @Test
    void publishingRepointsADraftDmnReferenceToThePublishedVersionOfItsKey() {
        // v1 of the decision graph is live; the package is authored against a
        // newer DRAFT v2. The gate is on the dmn_key, not the pinned row id:
        // the reference is repointed at the PUBLISHED row instead of refusing.
        CustomWfDmnService dmnService = new CustomWfDmnService(dmns, new DmnXmlParser());
        CustomWfDmn v1 = dmnService.saveDraft(null, null, resource(SERVICE_FEE_DMN));
        dmnService.publish(v1.id());
        CustomWfDmn v2 = dmnService.saveDraft(null, null, resource(SERVICE_FEE_DMN));
        assertThat(v2.version()).isEqualTo(2);
        assertThat(v2.status()).isEqualTo("DRAFT");

        WfPackage draft = passportDraft();
        assertThat(packageDmns.findByPackage(draft.id()))
                .extracting(com.ethiopiaone.integration.customwf.domain.model.WfPackageDmn::dmnId)
                .containsExactly(v2.id());

        bindAll(draft.id());
        WfPackage published = service.publish(draft.id());

        assertThat(published.status()).isEqualTo(WfPackageStatus.PUBLISHED);
        assertThat(packageDmns.findByPackage(draft.id()))
                .extracting(com.ethiopiaone.integration.customwf.domain.model.WfPackageDmn::dmnId)
                .as("the published package pins the PUBLISHED row of the key, not the draft it was authored on")
                .containsExactly(v1.id());
        assertThat(dmns.findById(v2.id()).orElseThrow().status()).isEqualTo("DRAFT");
    }

    @Test
    void publishingIsRejectedWhenNoVersionOfTheReferencedDmnKeyIsPublished() {
        CustomWfDmnService dmnService = new CustomWfDmnService(dmns, new DmnXmlParser());
        CustomWfDmn v1 = dmnService.saveDraft(null, null, resource(SERVICE_FEE_DMN));
        dmnService.deactivate(v1.id());

        WfPackage draft = passportDraft();
        bindAll(draft.id());

        assertThatThrownBy(() -> service.publish(draft.id()))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("is not published");
    }

    @Test
    void publishingSucceedsWhenTheReferencedFormKeyAlreadyHasAPublishedVersion() {
        // v1 of the intake form is live; v2 is the DRAFT the author is shipping
        // with this package version. The key is resolvable, so the package is
        // publishable — publishing promotes v2 and retires v1.
        WfPackage v1Package = service.createDraft(PACKAGE_KEY, "Passport", resource(PASSPORT_BPMN),
                List.of(resource(SERVICE_FEE_DMN)), List.of(intakeForm()));
        Long v1FormId = packageForms.findByPackage(v1Package.id()).get(0).formId();
        bindAll(v1Package.id());
        publishDmns(v1Package.id());
        service.publish(v1Package.id());
        assertThat(requireForm(v1FormId).status()).isEqualTo(FormDefinitionStatus.PUBLISHED);

        WfPackage v2Package = service.createDraft(PACKAGE_KEY, "Passport", resource(PASSPORT_BPMN),
                List.of(resource(SERVICE_FEE_DMN)), List.of(intakeForm()));
        Long v2FormId = packageForms.findByPackage(v2Package.id()).get(0).formId();
        FormDefinition v2Form = requireForm(v2FormId);
        assertThat(v2Form.status()).isEqualTo(FormDefinitionStatus.DRAFT);
        assertThat(v2Form.formKey()).isEqualTo("PASSPORT_INTAKE");

        bindAll(v2Package.id());
        publishDmns(v2Package.id());
        WfPackage published = service.publish(v2Package.id());

        assertThat(published.status()).isEqualTo(WfPackageStatus.PUBLISHED);
        assertThat(requireForm(v2FormId).status()).isEqualTo(FormDefinitionStatus.PUBLISHED);
        assertThat(requireForm(v1FormId).status()).isEqualTo(FormDefinitionStatus.RETIRED);
    }

    @Test
    void aUserTaskNamingAFormKeyNothingCanResolveFailsValidation() {
        // The package ships a form, so there IS something to resolve against -
        // the task's key simply is not it.
        WfPackage draft = service.createDraft(PACKAGE_KEY, "Passport", formKeyBpmn(), List.of(),
                List.of(intakeForm()));

        ValidationReport report = service.validate(draft.id());

        assertThat(report.errors())
                .filteredOn(f -> f.code().equals(PackageValidator.FORM_KEY_UNRESOLVED))
                .singleElement()
                .satisfies(f -> assertThat(f.subject()).isEqualTo("TYPOED_KEY"));
    }

    // ------------------------------------------------------------------ helpers

    /**
     * Promotes the package's attached DRAFT DMN rows to PUBLISHED, as the DMN
     * API would. Since the publish gate is key-level (P7), a package whose DMN
     * has never been published is refused; these fixtures publish it first.
     */
    private void publishDmns(Long packageId) {
        CustomWfDmnService dmnService = new CustomWfDmnService(dmns, new DmnXmlParser());
        for (WfPackageDmn link : packageDmns.findByPackage(packageId)) {
            CustomWfDmn dmn = dmns.findById(link.dmnId()).orElseThrow();
            if (!"PUBLISHED".equals(dmn.status())) {
                dmnService.publish(dmn.id());
            }
        }
    }

    /** Promotes a seeded DRAFT form to PUBLISHED, as the forms API would. */
    private void publishForm(FormDefinition form) {
        forms.save(new FormDefinition(
                form.id(), form.serviceId(), form.serviceType(), form.formKey(), form.version(), form.title(),
                form.fields(), form.variableMapping(), FormDefinitionStatus.PUBLISHED,
                form.createdAt(), form.updatedAt()));
    }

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

    /** Every input bound, with one of them read from the citizen's form. */
    private void bindAllReadingAFormField(Long packageId) {
        service.replaceBindings(packageId, List.of(
                formField("applicationType", "applicationType"),
                binding("reason", "reasonVar"),
                binding("processingOption", "processingOptionVar")));
    }

    /**
     * Routes a service to the package and gives it a form, as cataloguing would.
     * {@code fields} is a forms-js JSON Schema: the field keys the validator
     * binds against live under {@code properties}.
     */
    private FormDefinition seedPassportForm(Long packageId, String... fieldKeys) {
        UUID serviceId = UUID.fromString(PASSPORT_SERVICE_ID);
        serviceBindings.seed(ServiceWorkflowBinding.builder()
                .id(UUID.randomUUID())
                .serviceId(serviceId)
                .serviceName("Passport")
                .serviceCategory("PASSPORT")
                .packageId(packageId)
                .active(true)
                .build());
        Map<String, Object> properties = new LinkedHashMap<>();
        for (String key : fieldKeys) {
            properties.put(key, Map.of("label", key, "type", "string"));
        }
        return forms.save(new FormDefinition(
                null, serviceId, "PASSPORT", null, 1, "Passport",
                Map.of("type", "object", "properties", properties),
                null,
                FormDefinitionStatus.DRAFT, null, null));
    }

    private static WfDmnInputBinding binding(String input, String derivedFrom) {
        return new WfDmnInputBinding(null, null, DECISION, input, WfDmnInputBindingSource.DERIVED,
                null, derivedFrom, Map.of(), null);
    }

    /** The one form every package-form test attaches: keyed, against Passport. */
    private static PackageFormDraft intakeForm() {
        return new PackageFormDraft(
                UUID.fromString(PASSPORT_SERVICE_ID), "PASSPORT", "passport_intake", "Passport intake",
                Map.of("type", "object",
                        "properties", Map.of("applicationType", Map.of("label", "Type", "type", "string"))),
                Map.of());
    }

    /**
     * The modeler-shaped intake form: service-wide (no type), and one field per
     * {@code Decision_ServiceFee} input, named exactly as the input.
     */
    private static PackageFormDraft matchingIntakeForm() {
        Map<String, Object> properties = new LinkedHashMap<>();
        for (String key : List.of("applicationType", "reason", "processingOption")) {
            properties.put(key, Map.of("label", key, "type", "string"));
        }
        return new PackageFormDraft(
                UUID.fromString(PASSPORT_SERVICE_ID), null, "PASSPORT_INTAKE", "Passport intake",
                Map.of("type", "object", "properties", properties), Map.of());
    }

    private FormDefinition requireForm(Long formId) {
        return forms.list().stream()
                .filter(f -> Objects.equals(f.id(), formId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No form " + formId + " in the store"));
    }

    /**
     * A one-user-task process whose task asks for a key no form carries. The
     * package attaches {@link #intakeForm()} instead, so
     * {@code resolvableFormKeys} is non-empty and the check can judge.
     */
    private static String formKeyBpmn() {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                                  xmlns:ethio="https://ethiopiaone.io/schema/1.0/bpmn"
                                  id="Defs_FormKey" targetNamespace="http://bpmn.io/schema/bpmn">
                  <bpmn:process id="form-key" isExecutable="true">
                    <bpmn:startEvent id="Start" />
                    <bpmn:sequenceFlow id="Flow_1" sourceRef="Start" targetRef="UserTask_Intake" />
                    <bpmn:userTask id="UserTask_Intake" name="Intake">
                      <bpmn:extensionElements>
                        <ethio:userTask candidateGroups="RECEPTIONIST" />
                        <ethio:formDefinition formKey="typoed_key" />
                      </bpmn:extensionElements>
                    </bpmn:userTask>
                  </bpmn:process>
                </bpmn:definitions>
                """;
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
