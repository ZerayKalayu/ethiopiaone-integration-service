package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.domain.exception.CitizenApplicationValidationException;
import com.ethiopiaone.integration.domain.model.form.FormFieldDefinition;
import com.ethiopiaone.integration.domain.model.form.FormFieldType;
import com.ethiopiaone.integration.domain.model.form.FormSchema;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
}
