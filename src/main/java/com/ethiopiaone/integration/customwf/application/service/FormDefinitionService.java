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
     */
    @Transactional
    public FormDefinition create(UUID serviceId, String serviceType, String title,
                                 List<FormFieldDefinition> fields,
                                 Map<String, String> variableMapping) {
        if (serviceId == null) {
            throw new CustomWorkflowException("serviceId is required; a form is anchored on its catalog"
                    + " service so no orphan form can exist");
        }
        serviceRepository.findById(serviceId).orElseThrow(() -> new CustomWorkflowException(
                "No public_service row for " + serviceId + ". Create the catalog service first with"
                        + " POST /api/v1/catalog/services, then attach the form to it."));

        String type = normaliseType(serviceType);
        int version = formRepository.list().stream()
                .filter(f -> f.serviceId().equals(serviceId) && Objects.equals(f.serviceType(), type))
                .mapToInt(FormDefinition::version)
                .max()
                .orElse(0) + 1;

        FormDefinition saved = formRepository.save(new FormDefinition(
                null, serviceId, type, version, title, fields,
                variableMapping,
                FormDefinitionStatus.DRAFT, null, null));
        log.info("Created DRAFT form v{} for service {}{} ({} field(s))",
                saved.version(), serviceId,
                type == null ? "" : "/" + type, saved.fields().size());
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
    public FormDefinition publish(Long id) {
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
                            incumbent.version(), incumbent.title(), incumbent.fields(),
                            incumbent.variableMapping(),
                            FormDefinitionStatus.RETIRED, incumbent.createdAt(), now));
                    log.info("Form {} of service {} retired by the publication of v{}",
                            incumbent.id(), incumbent.serviceId(), form.version());
                });

        FormDefinition published = formRepository.save(new FormDefinition(
                form.id(), form.serviceId(), form.serviceType(), form.version(), form.title(),
                form.fields(), form.variableMapping(), FormDefinitionStatus.PUBLISHED, form.createdAt(), now));
        log.info("Form {} of service {} published at v{}", id, form.serviceId(), form.version());
        return published;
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
