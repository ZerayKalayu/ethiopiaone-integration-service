package com.ethiopiaone.integration.infrastructure.web.controller.catalog;

import com.ethiopiaone.integration.application.service.catalog.PublicServiceCategoryService;
import com.ethiopiaone.integration.application.service.catalog.PublicServiceService;
import com.ethiopiaone.integration.application.service.workflow.FormSchemaService;
import com.ethiopiaone.integration.customwf.domain.enums.FormDefinitionStatus;
import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.domain.model.PublicService;
import com.ethiopiaone.integration.domain.model.form.FormFieldDefinition;
import com.ethiopiaone.integration.domain.model.form.FormFieldType;
import com.ethiopiaone.integration.domain.model.form.FormSchema;
import com.ethiopiaone.integration.infrastructure.web.dto.catalog.ServiceFormSchemaResponse;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The /apply wiring surface (P4): the endpoint must hand the citizen renderer
 * the raw PUBLISHED package form (`formSchema` + `formKey`) whenever the DB
 * path resolves, keep the flattened `fields` as the YAML fallback, and only
 * claim `configured` when something is actually renderable — a form-js
 * `components` document flattens to zero fields yet is still valid.
 */
class PublicServiceControllerTest {

    private final UUID serviceId = UUID.randomUUID();
    private final PublicServiceService catalogService = mock(PublicServiceService.class);
    private final PublicServiceCategoryService categoryService = mock(PublicServiceCategoryService.class);
    private final FormSchemaService formSchemaService = mock(FormSchemaService.class);

    private PublicServiceController controller() {
        PublicService svc = PublicService.builder()
                .id(serviceId)
                .name("Business Registration")
                .bpmnProcessId("BusinessRegistration")
                .build();
        when(catalogService.get(serviceId)).thenReturn(svc);
        return new PublicServiceController(catalogService, categoryService, formSchemaService);
    }

    private FormSchema flattenedSchema() {
        FormFieldDefinition type = new FormFieldDefinition();
        type.setKey("businessType");
        type.setType(FormFieldType.ENUM);
        type.setRequired(true);
        type.setAllowedValues(List.of("sole_proprietorship", "corporation"));

        FormSchema schema = new FormSchema();
        schema.setTitle("Business Registration");
        schema.setFields(List.of(type));
        return schema;
    }

    private FormDefinition publishedForm() {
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

        return new FormDefinition(1L, serviceId, null, "BUSINESS_INTAKE", 1,
                "Business Registration", raw, Map.of("businessType", "businessTypeVar"),
                FormDefinitionStatus.PUBLISHED, null, null);
    }

    private ServiceFormSchemaResponse body() {
        return (ServiceFormSchemaResponse) controller().formSchema(serviceId, null).getBody();
    }

    @Test
    void exposesRawPublishedFormAlongsideFlattenedFields() {
        when(formSchemaService.resolveFor("BusinessRegistration", serviceId, "Business Registration", null))
                .thenReturn(Optional.of(flattenedSchema()));
        when(formSchemaService.resolvePublishedForm(serviceId, null))
                .thenReturn(Optional.of(publishedForm()));

        ServiceFormSchemaResponse res = body();

        assertThat(res.formSchema())
                .containsEntry("required", List.of("businessType"));
        Map<String, Object> properties = (Map<String, Object>) res.formSchema().get("properties");
        assertThat(properties).containsKey("businessType");
        assertThat(res.formKey()).isEqualTo("BUSINESS_INTAKE");
        assertThat(res.configured()).isTrue();
        assertThat(res.fields()).hasSize(1);
        assertThat(res.title()).isEqualTo("Business Registration");
    }

    @Test
    void yamlOnlyServiceHasNoRawSchemaButStaysConfigured() {
        when(formSchemaService.resolveFor("BusinessRegistration", serviceId, "Business Registration", null))
                .thenReturn(Optional.of(flattenedSchema()));
        when(formSchemaService.resolvePublishedForm(serviceId, null))
                .thenReturn(Optional.empty());

        ServiceFormSchemaResponse res = body();

        assertThat(res.formSchema()).isNull();
        assertThat(res.formKey()).isNull();
        assertThat(res.configured()).isTrue();
        assertThat(res.fields()).hasSize(1);
    }

    @Test
    void nothingToRenderIsUnconfiguredWithEmptyShape() {
        when(formSchemaService.resolveFor("BusinessRegistration", serviceId, "Business Registration", null))
                .thenReturn(Optional.empty());
        when(formSchemaService.resolvePublishedForm(serviceId, null))
                .thenReturn(Optional.empty());

        ResponseEntity<?> res = controller().formSchema(serviceId, null);

        assertThat(res.getStatusCode().value()).isEqualTo(404);
        assertThat(res.getHeaders().getCacheControl())
                .as("a stale 404 would keep /apply blank after the form is published")
                .contains("no-store");
        assertThat(res.getBody())
                .as("the body is the message /apply shows")
                .isInstanceOf(java.util.Map.class);
        assertThat(((java.util.Map<?, ?>) res.getBody()).get("error"))
                .isEqualTo("No published form for this service type");
    }

    @Test
    void aResolvedFormCarriesVersionAndStatusAndIsNotStored() {
        when(formSchemaService.resolveFor("BusinessRegistration", serviceId, "Business Registration", null))
                .thenReturn(Optional.of(flattenedSchema()));
        when(formSchemaService.resolvePublishedForm(serviceId, null))
                .thenReturn(Optional.of(publishedForm()));

        ResponseEntity<?> res = controller().formSchema(serviceId, null);
        ServiceFormSchemaResponse body = (ServiceFormSchemaResponse) res.getBody();

        assertThat(body.formVersion()).isEqualTo(1);
        assertThat(body.formStatus()).isEqualTo("PUBLISHED");
        assertThat(res.getHeaders().getCacheControl())
                .as("a cached schema would keep serving the retired version after a publish")
                .contains("no-store");
    }
}
