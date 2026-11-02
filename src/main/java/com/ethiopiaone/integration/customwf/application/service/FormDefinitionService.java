package com.ethiopiaone.integration.customwf.application.service;

import com.ethiopiaone.integration.application.port.out.PublicServiceRepository;
import com.ethiopiaone.integration.customwf.application.port.out.FormDefinitionRepository;
import com.ethiopiaone.integration.customwf.domain.enums.FormDefinitionStatus;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.domain.model.form.FormFieldDefinition;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The form catalog for the V40 {@code form_definition} table: author a form
 * against a real catalog service, then publish it.
 *
 * <p>Deliberately does <em>not</em> touch {@code FormSchemaService} or the
 * {@code GET /api/v1/catalog/services/{id}/form-schema} read path. Those still
 * resolve forms from YAML; switching the runtime read path onto this table is
 * P6a, and doing it here would change what a live citizen application sees in
 * the same commit that adds a write API.</p>
 *
 * <p>Every write here goes to a new DRAFT row rather than editing a live one.
 * A published form is what running applications are validated against, so a
 * change to it is a new version, not an in-place edit — the same rule
 * {@code wf_package} follows.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FormDefinitionService {

    private final FormDefinitionRepository formRepository;
    private final PublicServiceRepository serviceRepository;

    /**
     * Creates a new DRAFT form version for a service.
     *
     * <p>The service is checked up front even though {@code fk_form_definition_service}
     * would reject an unknown id anyway: an {@code fk} violation is a 500 in
     * this codebase's error mapping, and A1's point — that a form can never
     * exist without a service behind it — deserves a 400 that says which id
     * was not found.</p>
     *
     * @param serviceType optional type <em>code</em> ({@code NEW}, {@code RENEWAL});
     *                    {@code null} means the form applies to every type of
     *                    the service, which is the Business Registration case
     * @param formKey     optional stable key (V45) a BPMN user task names in
     *                    {@code <ethio:formDefinition formKey="..."/>}; normalised
     *                    to upper case here because matching is case-sensitive
     */
    @Transactional
    public synchronized FormDefinition create(UUID serviceId, String serviceType, String title,
                                 Map<String, Object> schema,
                                 Map<String, String> variableMapping,
                                 String formKey) {
        if (serviceId == null) {
            throw new CustomWorkflowException("serviceId is required; a form is anchored on its catalog"
                    + " service so no orphan form can exist");
        }
        serviceRepository.findById(serviceId).orElseThrow(() -> new CustomWorkflowException(
                "No public_service row for " + serviceId + ". Create the catalog service first with"
                        + " POST /api/v1/catalog/services, then attach the form to it."));

        String type = normaliseType(serviceType);
        String key = normaliseKey(formKey);

        List<FormDefinition> existingDrafts = formRepository.list().stream()
                .filter(f -> f.serviceId().equals(serviceId) && Objects.equals(f.serviceType(), type)
                        && f.status() == FormDefinitionStatus.DRAFT)
                .toList();
        if (!existingDrafts.isEmpty()) {
            FormDefinition d = existingDrafts.stream()
                    .max(java.util.Comparator.comparing(FormDefinition::version))
                    .orElse(existingDrafts.get(0));
            FormDefinition updated = formRepository.save(new FormDefinition(
                    d.id(), serviceId, type, key, d.version(), title, schema, variableMapping,
                    FormDefinitionStatus.DRAFT, d.createdAt(), LocalDateTime.now(), d.fieldOrder()));
            log.info("Updated DRAFT form v{} for service {}{}", updated.version(), serviceId,
                    type == null ? "" : "/" + type);
            return updated;
        }

        int version = formRepository.list().stream()
                .filter(f -> f.serviceId().equals(serviceId) && Objects.equals(f.serviceType(), type))
                .mapToInt(FormDefinition::version)
                .max()
                .orElse(0) + 1;

        FormDefinition saved = formRepository.save(new FormDefinition(
                null, serviceId, type, key, version, title, schema,
                variableMapping,
                FormDefinitionStatus.DRAFT, null, null, null));
        log.info("Created DRAFT form v{} for service {}{} ({})",
                saved.version(), serviceId,
                type == null ? "" : "/" + type, schema != null ? schema.size() + " fields" : "empty");
        return saved;
    }

    /**
     * Publishes a form, retiring the incumbent of the same {@code (service_id,
     * service_type)} first.
     *
     * <p>{@code uq_form_definition_published} is a {@code NULLS NOT DISTINCT}
     * unique index on exactly that pair where {@code status = 'PUBLISHED'}, so
     * a second live form for the same service is refused by the database. The
     * endpoint has to pick which row to demote, and the answer is always the one
     * currently published.</p>
     */
    @Transactional
    public synchronized FormDefinition publish(Long id) {
        FormDefinition form = get(id);
        if (form.status() == FormDefinitionStatus.RETIRED) {
            throw new CustomWorkflowException("Form " + id + " is RETIRED; create a new DRAFT version"
                    + " instead of re-publishing it");
        }

        LocalDateTime now = LocalDateTime.now();
        formRepository.findPublishedForService(form.serviceId(), form.serviceType())
                .filter(incumbent -> !Objects.equals(incumbent.id(), form.id()))
                .ifPresent(incumbent -> {
                    formRepository.save(new FormDefinition(
                            incumbent.id(), incumbent.serviceId(), incumbent.serviceType(),
                            incumbent.formKey(),
                            incumbent.version(), incumbent.title(), incumbent.fields(),
                            incumbent.variableMapping(),
                            FormDefinitionStatus.RETIRED, incumbent.createdAt(), now,
                            incumbent.fieldOrder()));
                    log.info("Form {} of service {} retired by the publication of v{}",
                            incumbent.id(), incumbent.serviceId(), form.version());
                });

        // uq_form_definition_key_published refuses a second PUBLISHED row for one
        // key across *services*, and the retire above only covers this form's own
        // (service_id, service_type). Catching it here keeps a cross-service key
        // clash a 400 naming both owners instead of a database violation.
        if (form.formKey() != null) {
            formRepository.findPublishedForKey(form.formKey())
                    .filter(other -> !Objects.equals(other.id(), form.id()))
                    .ifPresent(other -> {
                        throw new CustomWorkflowException("formKey '" + form.formKey() + "' is already"
                                + " PUBLISHED by form " + other.id() + " for service " + other.serviceId()
                                + "; one PUBLISHED row per key. Choose another key for this service.");
                    });
        }

        FormDefinition published = formRepository.save(new FormDefinition(
                form.id(), form.serviceId(), form.serviceType(), form.formKey(), form.version(), form.title(),
                form.fields(), form.variableMapping(), FormDefinitionStatus.PUBLISHED, form.createdAt(), now,
                form.fieldOrder()));
        log.info("Form {} of service {} published at v{}", id, form.serviceId(), form.version());
        return published;
    }

    /**
     * Retires a form version, freeing its {@code formKey} for a replacement.
     *
     * <p>{@link #publish(Long)} only retires the incumbent of the <em>same</em>
     * {@code (service_id, service_type)} lineage. When the replacement is
     * service-wide ({@code serviceType = null}) it does not overlap the legacy
     * typed row it must supersede, yet {@code uq_form_definition_key_published}
     * is global on {@code form_key} — so the typed row has to be retired
     * explicitly before the replacement can claim the key. This is that call.</p>
     *
     * <p>A DRAFT may be retired too (an abandoned authoring attempt), but a row
     * already RETIRED is refused: retirement is terminal, matching
     * {@code WfPackageStatus}.</p>
     */
    @Transactional
    public FormDefinition retire(Long id) {
        FormDefinition form = get(id);
        if (form.status() == FormDefinitionStatus.RETIRED) {
            throw new CustomWorkflowException("Form " + id + " is already RETIRED; retirement is terminal");
        }

        FormDefinition retired = formRepository.save(new FormDefinition(
                form.id(), form.serviceId(), form.serviceType(), form.formKey(), form.version(), form.title(),
                form.fields(), form.variableMapping(), FormDefinitionStatus.RETIRED,
                form.createdAt(), LocalDateTime.now(), form.fieldOrder()));
        log.info("Form {} of service {}{} retired", id, form.serviceId(),
                form.serviceType() == null ? "" : "/" + form.serviceType());
        return retired;
    }

    /**
     * Looks a form up by id.
     *
     * <p>{@code FormDefinitionRepository} has no {@code findById} — the V40 step
     * only ever needed "the live form for a service", which is what the runtime
     * read path asks for. Scanning {@code list()} is right for an authoring API
     * addressed by id, and is preferable here to widening a port that the
     * non-package read paths share.</p>
     */
    @Transactional(readOnly = true)
    public FormDefinition get(Long id) {
        return formRepository.list().stream()
                .filter(f -> Objects.equals(f.id(), id))
                .findFirst()
                .orElseThrow(() -> new CustomWorkflowException("Form not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<FormDefinition> list() {
        return formRepository.list();
    }

    /**
     * The PUBLISHED form carrying a {@code formKey} (V45), the lookup a tasklist
     * or intake page performs for {@code <ethio:formDefinition formKey="..."/>}.
     * 404-shaped as a "not found" exception: an unresolved key is a stale or
     * mis-authored reference, and the caller needs to know which key failed.
     */
    @Transactional(readOnly = true)
    public FormDefinition getByKey(String formKey) {
        return formRepository.findPublishedForKey(normaliseKey(formKey))
                .orElseThrow(() -> new CustomWorkflowException(
                        "No PUBLISHED form with formKey '" + formKey + "'. The key must match a published"
                                + " row (GET /api/v1/forms/by-key/{key}); pre-V45 forms have no key."));
    }

    /**
     * Case canonical and trimmed, matching {@code chk_form_definition_form_key_upper}:
     * the comparison at read time is case-sensitive, so accepting a lower-case key
     * here would only fail later as a never-resolving reference.
     */
    private static String normaliseKey(String formKey) {
        if (formKey == null || formKey.isBlank()) {
            return null;
        }
        String key = formKey.trim().toUpperCase(Locale.ROOT);
        if (key.length() > 255) {
            throw new CustomWorkflowException("formKey '" + key + "' exceeds 255 characters, the declared"
                    + " width of form_definition.form_key");
        }
        return key;
    }

    /**
     * Upper-cases the type code, because {@code chk_form_definition_type_upper}
     * makes the case canonical and matching is case-sensitive — accepting
     * {@code "new"} here would only fail later, at the database, as a constraint
     * violation instead of a corrected request.
     */
    private static String normaliseType(String serviceType) {
        if (serviceType == null || serviceType.isBlank()) {
            return null;
        }
        String type = serviceType.trim().toUpperCase(Locale.ROOT);
        if (type.length() > 50) {
            throw new CustomWorkflowException("serviceType '" + type + "' exceeds 50 characters, the declared"
                    + " width of public_service_type.type_code");
        }
        return type;
    }
}
