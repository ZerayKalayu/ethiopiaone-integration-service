package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.customwf.domain.enums.FormDefinitionStatus;
import com.ethiopiaone.integration.customwf.domain.enums.WfPackageStatus;
import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.customwf.domain.model.WfPackage;
import com.ethiopiaone.integration.domain.exception.CitizenApplicationValidationException;
import com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding;
import com.ethiopiaone.integration.domain.model.form.FormFieldDefinition;
import com.ethiopiaone.integration.domain.model.form.FormFieldType;
import com.ethiopiaone.integration.domain.model.form.FormSchema;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FormSchemaServiceTest {

    private final UUID businessServiceId = UUID.randomUUID();

    private FormSchemaService service() {
        WorkflowProperties props = new WorkflowProperties();

        FormFieldDefinition type = new FormFieldDefinition();
        type.setKey("businessType");
        type.setType(FormFieldType.ENUM);
        type.setRequired(true);
        type.setAllowedValues(List.of("sole_proprietorship", "corporation", "partnership"));

        FormFieldDefinition name = new FormFieldDefinition();
        name.setKey("companyName");
        name.setType(FormFieldType.TEXT);
        name.setRequired(true);
        name.setMaxLength(120);

        FormFieldDefinition capital = new FormFieldDefinition();
        capital.setKey("shareCapital");
        capital.setType(FormFieldType.NUMBER);
        capital.setMin(0.0);

        FormSchema schema = new FormSchema();
        schema.setTitle("Business Registration");
        schema.setFields(List.of(type, name, capital));
        schema.setVariableMapping(new LinkedHashMap<>(Map.of(
                "businessType", "businessType",
                "companyName", "companyName",
                "shareCapital", "shareCapital"
        )));

        WorkflowProperties.ProcessDefinition def = new WorkflowProperties.ProcessDefinition();
        def.setServiceId(businessServiceId);
        def.setServiceCategory("Business");
        def.setBpmnProcessId("BusinessRegistration");
        def.setFormSchema(schema);
        props.setProcessDefinitions(List.of(def));
        return new FormSchemaService(props,
                org.mockito.Mockito.mock(com.ethiopiaone.integration.customwf.application.port.out.FormDefinitionRepository.class),
                org.mockito.Mockito.mock(com.ethiopiaone.integration.application.port.out.ServiceWorkflowBindingRepository.class),
                org.mockito.Mockito.mock(com.ethiopiaone.integration.customwf.application.port.out.WfPackageRepository.class));
    }

    @Test
    void acceptsValidFormData() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("businessType", "corporation");
        data.put("companyName", "Acme Corp");
        data.put("shareCapital", 100_000);

        service().validateServiceFormData(businessServiceId, "Business", data);
    }

    @Test
    void rejectsMissingRequiredField() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("businessType", "corporation");

        assertThatThrownBy(() ->
                service().validateServiceFormData(businessServiceId, "Business", data))
                .isInstanceOf(CitizenApplicationValidationException.class)
                .satisfies(ex -> assertThat(
                        ((CitizenApplicationValidationException) ex).getViolations())
                        .anyMatch(v -> v.contains("companyName")));
    }

    @Test
    void rejectsInvalidEnumValue() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("businessType", "llc");
        data.put("companyName", "Acme Corp");

        assertThatThrownBy(() ->
                service().validateServiceFormData(businessServiceId, "Business", data))
                .isInstanceOf(CitizenApplicationValidationException.class)
                .satisfies(ex -> assertThat(
                        ((CitizenApplicationValidationException) ex).getViolations())
                        .anyMatch(v -> v.contains("businessType")));
    }

    @Test
    void rejectsWrongType() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("businessType", "corporation");
        data.put("companyName", "Acme Corp");
        data.put("shareCapital", "not-a-number");

        assertThatThrownBy(() ->
                service().validateServiceFormData(businessServiceId, "Business", data))
                .isInstanceOf(CitizenApplicationValidationException.class)
                .satisfies(ex -> assertThat(
                        ((CitizenApplicationValidationException) ex).getViolations())
                        .anyMatch(v -> v.contains("shareCapital")));
    }

    @Test
    void expandsFormDataToTypedProcessVariables() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("businessType", "corporation");
        data.put("companyName", "Acme Corp");
        data.put("shareCapital", "250000");

        Map<String, Object> vars = service()
                .buildServiceVariables(businessServiceId, "Business", data);

        assertThat(vars).containsEntry("businessType", "corporation");
        assertThat(vars).containsEntry("companyName", "Acme Corp");
        assertThat(vars.get("shareCapital")).isInstanceOf(Long.class);
        assertThat(vars.get("shareCapital")).isEqualTo(250000L);
    }

    @Test
    void relaxedModePassesDataThroughWhenNoSchema() {
        Map<String, Object> data = Map.of("someField", "x");

        Map<String, Object> vars = service().buildServiceVariables(UUID.randomUUID(), "Unknown", data);

        assertThat(vars).containsEntry("someField", "x");
    }

    // ── Per-service-type form schemas ──────────────────────────────────────

    private FormSchemaService typedService() {
        FormSchema schema = new FormSchema();
        schema.setTitle("Passport");

        WorkflowProperties.ProcessDefinition def = new WorkflowProperties.ProcessDefinition();
        def.setServiceId(businessServiceId);
        def.setServiceCategory("Custom Passport");
        def.setBpmnProcessId("custom-passport-process-new");
        def.setFormSchema(schema);

        FormFieldDefinition prev = new FormFieldDefinition();
        prev.setKey("previousPassportNumber");
        prev.setType(FormFieldType.TEXT);
        prev.setRequired(true);

        FormFieldDefinition expiry = new FormFieldDefinition();
        expiry.setKey("previousPassportExpiry");
        expiry.setType(FormFieldType.DATE);
        expiry.setRequired(true);

        FormSchema renewal = new FormSchema();
        renewal.setTitle("Passport Renewal");
        renewal.setFields(List.of(prev, expiry));

        def.setTypeFormSchemas(new LinkedHashMap<>(Map.of("RENEWAL", renewal)));

        WorkflowProperties props = new WorkflowProperties();
        props.setProcessDefinitions(List.of(def));
        return new FormSchemaService(props,
                org.mockito.Mockito.mock(com.ethiopiaone.integration.customwf.application.port.out.FormDefinitionRepository.class),
                org.mockito.Mockito.mock(com.ethiopiaone.integration.application.port.out.ServiceWorkflowBindingRepository.class),
                org.mockito.Mockito.mock(com.ethiopiaone.integration.customwf.application.port.out.WfPackageRepository.class));
    }

    @Test
    void resolvesTypeSchemaWhenServiceTypeMatches() {
        FormSchemaService service = typedService();

        // RENEWAL schema requires previousPassportNumber/previousPassportExpiry.
        service.validateServiceFormData(
                "custom-passport-process-new", businessServiceId, "Custom Passport", "renewal",
                Map.of("previousPassportNumber", "P123", "previousPassportExpiry", "2025-01-01"));

        assertThatThrownBy(() -> service.validateServiceFormData(
                "custom-passport-process-new", businessServiceId, "Custom Passport", "RENEWAL",
                Map.of("previousPassportNumber", "P123")))
                .isInstanceOf(CitizenApplicationValidationException.class)
                .satisfies(ex -> assertThat(
                        ((CitizenApplicationValidationException) ex).getViolations())
                        .anyMatch(v -> v.contains("previousPassportExpiry")));
    }

    @Test
    void fallsBackToBaseSchemaForUnknownServiceType() {
        FormSchemaService service = typedService();

        // Base schema has no required fields → validation is a no-op.
        service.validateServiceFormData(
                "custom-passport-process-new", businessServiceId, "Custom Passport", "DIPLOMATIC",
                Map.of("placeOfBirth", "Addis Ababa"));
    }

    @Test
    void relaxesWhenNoTypeSchemaAndNoBaseSchema() {
        FormSchemaService service = typedService();

        // Service without any configured schema → data passes through verbatim.
        Map<String, Object> vars = service.buildServiceVariables(
                "process-trade-license", UUID.randomUUID(), "Trade License", "NEW",
                Map.of("shareCapital", 100_000));

        assertThat(vars).containsEntry("shareCapital", 100_000);
    }

    // ── P4: raw PUBLISHED package form for the citizen /apply renderer ─────

    private static final long PUBLISHED_PACKAGE_ID = 42L;

    /**
     * Service wired only to the DB path: a binding (optionally with a
     * package_id), a package row, and a published form definition. No YAML
     * process definitions, so anything the DB misses comes back empty.
     */
    private FormSchemaService packageFormService(Long packageId, WfPackageStatus packageStatus,
                                                  FormDefinition formDef) {
        var bindings = org.mockito.Mockito.mock(
                com.ethiopiaone.integration.application.port.out.ServiceWorkflowBindingRepository.class);
        org.mockito.Mockito.when(bindings.findByServiceId(businessServiceId))
                .thenReturn(Optional.of(ServiceWorkflowBinding.builder()
                        .id(UUID.randomUUID())
                        .serviceId(businessServiceId)
                        .serviceName("Business Registration")
                        .bpmnProcessId("BusinessRegistration")
                        .packageId(packageId)
                        .active(true)
                        .build()));

        var packages = org.mockito.Mockito.mock(
                com.ethiopiaone.integration.customwf.application.port.out.WfPackageRepository.class);
        org.mockito.Mockito.when(packages.findById(PUBLISHED_PACKAGE_ID))
                .thenReturn(Optional.of(new WfPackage(PUBLISHED_PACKAGE_ID,
                        "business-registration", "Business Registration", 1,
                        packageStatus, 7L, null, null, null)));

        var forms = org.mockito.Mockito.mock(
                com.ethiopiaone.integration.customwf.application.port.out.FormDefinitionRepository.class);
        org.mockito.Mockito.when(forms.findPublishedForService(businessServiceId, null))
                .thenReturn(Optional.ofNullable(formDef));

        return new FormSchemaService(new WorkflowProperties(), forms, bindings, packages);
    }

    /**
     * A form-js JSON Schema document — `type`/`properties`/`required`, which
     * `toFormSchema`'s TEXT-only flattening cannot represent but the citizen
     * renderer needs verbatim.
     */
    private FormDefinition publishedIntakeForm() {
        Map<String, Object> businessType = new LinkedHashMap<>();
        businessType.put("title", "Business type");
        businessType.put("type", "string");
        businessType.put("enum", List.of("sole_proprietorship", "corporation"));

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("businessType", businessType);

        Map<String, Object> raw = new LinkedHashMap<>();
        raw.put("type", "object");
        raw.put("properties", properties);
        raw.put("required", List.of("businessType"));

        return new FormDefinition(1L, businessServiceId, null, "BUSINESS_INTAKE", 1,
                "Business Registration", raw, Map.of("businessType", "businessTypeVar"),
                FormDefinitionStatus.PUBLISHED, null, null);
    }

    @Test
    void resolvesRawPublishedPackageFormUntouched() {
        FormSchemaService service = packageFormService(
                PUBLISHED_PACKAGE_ID, WfPackageStatus.PUBLISHED, publishedIntakeForm());

        Optional<FormDefinition> raw = service.resolvePublishedForm(businessServiceId, null);

        assertThat(raw).isPresent();
        assertThat(raw.get().formKey()).isEqualTo("BUSINESS_INTAKE");
        assertThat(raw.get().title()).isEqualTo("Business Registration");
        assertThat(raw.get().fields())
                .as("enum/required/properties survive - this is what form-js renders")
                .containsEntry("required", List.of("businessType"));
        Map<String, Object> properties = (Map<String, Object>) raw.get().fields().get("properties");
        assertThat(properties).containsKey("businessType");
        assertThat(raw.get().variableMapping()).containsEntry("businessType", "businessTypeVar");
    }

    @Test
    void flattenedViewKeepsWorkingAlongsideTheRawForm() {
        FormSchemaService service = packageFormService(
                PUBLISHED_PACKAGE_ID, WfPackageStatus.PUBLISHED, publishedIntakeForm());

        FormSchema flattened = service.resolveFor(businessServiceId, "Business").orElseThrow();

        assertThat(flattened.getFields())
                .as("catalog fallback path is unchanged by the raw exposure")
                .extracting(FormFieldDefinition::getKey)
                .containsExactly("businessType");
        assertThat(flattened.getFields().get(0).getType())
                .as("flattening stays lossy (TEXT-only) - form-js consumes the raw form instead")
                .isEqualTo(FormFieldType.TEXT);
        assertThat(service.resolvePublishedForm(businessServiceId, null)).isPresent();
    }

    @Test
    void rawFormDoesNotResolveForALegacyBindingWithoutPackageId() {
        FormSchemaService service = packageFormService(null, WfPackageStatus.PUBLISHED, publishedIntakeForm());

        assertThat(service.resolvePublishedForm(businessServiceId, null)).isEmpty();
        assertThat(service.resolveFor(businessServiceId, "Business")).isEmpty();
    }

    @Test
    void rawFormDoesNotResolveWhileThePackageIsNotPublished() {
        FormSchemaService service = packageFormService(
                PUBLISHED_PACKAGE_ID, WfPackageStatus.DRAFT, publishedIntakeForm());

        assertThat(service.resolvePublishedForm(businessServiceId, null)).isEmpty();
        assertThat(service.resolveFor(businessServiceId, "Business")).isEmpty();
    }
}
