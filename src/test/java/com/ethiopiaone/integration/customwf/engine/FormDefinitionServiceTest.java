package com.ethiopiaone.integration.customwf.engine;

import com.ethiopiaone.integration.customwf.application.service.FormDefinitionService;
import com.ethiopiaone.integration.customwf.domain.enums.FormDefinitionStatus;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The retire use case, over the in-memory form store.
 *
 * <p>The scenario it exists for is the passport one: a legacy typed form
 * ({@code (service, RENEWAL)}) holding a {@code formKey} that a service-wide
 * replacement ({@code (service, NULL)}) needs. Publishing only retires the same
 * {@code (service_id, service_type)} incumbent, so the typed row must be retired
 * explicitly before the key is free.</p>
 */
class FormDefinitionServiceTest {

    private static final UUID SERVICE = UUID.fromString("bbbbbbb1-0000-0000-0000-000000000001");

    private InMemoryPackagePorts.Forms forms;
    private FormDefinitionService service;

    @BeforeEach
    void setUp() {
        forms = InMemoryPackagePorts.forms();
        InMemoryPackagePorts.CatalogServices catalogServices = InMemoryPackagePorts.catalogServices();
        catalogServices.seed(SERVICE);
        service = new FormDefinitionService(forms, catalogServices);
    }

    @Test
    void retiringTheLegacyTypedIncumbentFreesTheKeyForAServiceWideReplacement() {
        FormDefinition typed = forms.save(
                new FormDefinition(null, SERVICE, "RENEWAL", "PASSPORT_INTAKE", 1, "Passport",
                        schema("applicationType"), Map.of(), FormDefinitionStatus.PUBLISHED, null, null));
        FormDefinition wide = service.create(SERVICE, null, "Passport intake",
                schema("applicationType"), Map.of(), "passport_intake");

        // The key is global on PUBLISHED rows, so the service-wide replacement
        // collides with the typed lineage it exists to supersede.
        assertThatThrownBy(() -> service.publish(wide.id()))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("already PUBLISHED");

        FormDefinition retired = service.retire(typed.id());
        assertThat(retired.status()).isEqualTo(FormDefinitionStatus.RETIRED);
        assertThat(retired.serviceType())
                .as("retiring must not rewrite the row's lineage")
                .isEqualTo("RENEWAL");
        assertThatThrownBy(() -> service.getByKey("PASSPORT_INTAKE"))
                .as("a RETIRED row no longer resolves by key")
                .isInstanceOf(CustomWorkflowException.class);

        FormDefinition published = service.publish(wide.id());
        assertThat(published.status()).isEqualTo(FormDefinitionStatus.PUBLISHED);
        assertThat(service.getByKey("PASSPORT_INTAKE").id()).isEqualTo(wide.id());
    }

    @Test
    void aDraftCanBeRetiredAndThenCannotBePublished() {
        FormDefinition draft = service.create(SERVICE, "RENEWAL", "Passport",
                schema("applicationType"), Map.of(), "PASSPORT_INTAKE");

        assertThat(service.retire(draft.id()).status()).isEqualTo(FormDefinitionStatus.RETIRED);
        assertThatThrownBy(() -> service.publish(draft.id()))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("RETIRED");
    }

    @Test
    void retiringAnAlreadyRetiredFormIsRefused() {
        FormDefinition draft = service.create(SERVICE, "RENEWAL", "Passport",
                schema("applicationType"), Map.of(), "PASSPORT_INTAKE");
        service.retire(draft.id());

        assertThatThrownBy(() -> service.retire(draft.id()))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("already RETIRED");
    }

    @Test
    void retiringAnUnknownIdIsNotFound() {
        assertThatThrownBy(() -> service.retire(999L))
                .isInstanceOf(CustomWorkflowException.class)
                .hasMessageContaining("not found");
    }

    @Test
    void aRetiredFormStaysReadableByIdForInFlightReview() {
        // The in-flight contract: runtime resolves the LIVE version by key, but
        // an application that started on a now-RETIRED row must still open with
        // that row's schema (GET /api/v1/forms/{id}). This is the exact
        // production shape: v18 RETIRED pinned by the package, v21 PUBLISHED.
        FormDefinition published = forms.save(
                new FormDefinition(61L, SERVICE, "LOST", "PASSPORT_INTAKE", 21, "Passport v21",
                        schema("fullName"), Map.of(), FormDefinitionStatus.PUBLISHED, null, null));
        FormDefinition retiredPin = forms.save(
                new FormDefinition(58L, SERVICE, "LOST", "PASSPORT_INTAKE", 18, "Passport v18",
                        schema("fullName"), Map.of(), FormDefinitionStatus.RETIRED, null, null));

        assertThat(service.getByKey("PASSPORT_INTAKE").id())
                .as("new applications resolve the live row")
                .isEqualTo(published.id());

        FormDefinition forReview = service.get(retiredPin.id());
        assertThat(forReview.version()).isEqualTo(18);
        assertThat(forReview.status()).isEqualTo(FormDefinitionStatus.RETIRED);
        assertThat(forReview.fields()).containsKey("properties");
    }

    private static Map<String, Object> schema(String... keys) {
        Map<String, Object> properties = new LinkedHashMap<>();
        for (String key : keys) {
            properties.put(key, Map.of("label", key, "type", "string"));
        }
        return Map.of("type", "object", "properties", properties);
    }
}
