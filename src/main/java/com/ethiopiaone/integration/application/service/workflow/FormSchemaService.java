// application/service/workflow/FormSchemaService.java
package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.customwf.application.port.out.FormDefinitionRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfPackageFormRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfPackageRepository;
import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.customwf.domain.model.WfPackageForm;
import com.ethiopiaone.integration.customwf.domain.enums.WfPackageStatus;
import com.ethiopiaone.integration.domain.exception.CitizenApplicationValidationException;
import com.ethiopiaone.integration.domain.exception.FormFieldError;
import com.ethiopiaone.integration.domain.exception.FormValidationException;
import com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding;
import com.ethiopiaone.integration.application.port.out.ServiceWorkflowBindingRepository;
import com.ethiopiaone.integration.domain.model.form.FormFieldDefinition;
import com.ethiopiaone.integration.domain.model.form.FormFieldType;
import com.ethiopiaone.integration.domain.model.form.FormSchema;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class FormSchemaService {

    private final WorkflowProperties workflowProperties;
    private final FormDefinitionRepository formDefinitionRepository;
    private final ServiceWorkflowBindingRepository bindingRepository;
    private final WfPackageRepository packageRepository;
    private final WfPackageFormRepository packageFormRepository;

    public FormSchemaService(WorkflowProperties workflowProperties,
                             FormDefinitionRepository formDefinitionRepository,
                             ServiceWorkflowBindingRepository bindingRepository,
                             WfPackageRepository packageRepository) {
        this(workflowProperties, formDefinitionRepository, bindingRepository, packageRepository, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public FormSchemaService(WorkflowProperties workflowProperties,
                             FormDefinitionRepository formDefinitionRepository,
                             ServiceWorkflowBindingRepository bindingRepository,
                             WfPackageRepository packageRepository,
                             WfPackageFormRepository packageFormRepository) {
        this.workflowProperties = workflowProperties;
        this.formDefinitionRepository = formDefinitionRepository;
        this.bindingRepository = bindingRepository;
        this.packageRepository = packageRepository;
        this.packageFormRepository = packageFormRepository;
    }

    public Optional<FormSchema> resolveFor(
            String bpmnProcessId,
            java.util.UUID serviceId,
            String serviceCategory,
            String serviceType
    ) {
        Optional<FormSchema> fromDb = resolveFromDb(serviceId, serviceType);
        if (fromDb.isPresent()) {
            return fromDb;
        }

        if (bpmnProcessId != null) {
            Optional<FormSchema> byProcess = workflowProperties.getProcessDefinitions().stream()
                    .filter(p -> bpmnProcessId.equalsIgnoreCase(p.getBpmnProcessId()))
                    .findFirst()
                    .flatMap(def -> schemaFor(def, serviceType));
            if (byProcess.isPresent()) {
                return byProcess;
            }
        }
        Optional<FormSchema> byService = workflowProperties.getProcessDefinitions().stream()
                .filter(p -> serviceId != null && serviceId.equals(p.getServiceId()))
                .findFirst()
                .flatMap(def -> schemaFor(def, serviceType));
        if (byService.isPresent()) {
            return byService;
        }
        return workflowProperties.getProcessDefinitions().stream()
                .filter(p -> serviceCategory != null
                        && serviceCategory.equalsIgnoreCase(p.getServiceCategory()))
                .findFirst()
                .flatMap(def -> schemaFor(def, serviceType));
    }

    public Optional<FormSchema> resolveFor(
            java.util.UUID serviceId,
            String serviceCategory
    ) {
        return resolveFor(null, serviceId, serviceCategory, null);
    }

    /**
     * The raw published form behind the package-scoped path (P4) — the same
     * binding&rarr;PUBLISHED package&rarr;{@code form_definition} gates as
     * {@link #resolveFor}, but returning the stored document untouched instead
     * of the lossy TEXT-only flattening {@link #toFormSchema} performs.
     *
     * <p>Citizens see enum/number/date/required only because the /apply page
     * renders this raw schema with form-js; the flattened view stays as the
     * fallback for YAML-configured services and for callers that want plain
     * fields. Empty whenever the DB path does not resolve (no binding, legacy
     * NULL package_id, package not PUBLISHED, no published form).</p>
     */
    public Optional<FormDefinition> resolvePublishedForm(UUID serviceId, String serviceType) {
        return resolvePublishedFormFromDb(serviceId, serviceType);
    }

    /**
     * Resolves the PUBLISHED form behind a task's {@code formKey} (V45) and
     * flattens it into a {@link FormSchema} used to validate task-completion
     * variables. Empty when the key has no published row.
     */
    public Optional<FormSchema> schemaForFormKey(String formKey) {
        if (formKey == null || formKey.isBlank()) {
            return Optional.empty();
        }
        return formDefinitionRepository.findPublishedForKey(formKey).map(this::toFormSchema);
    }

    private Optional<FormSchema> resolveFromDb(UUID serviceId, String serviceType) {
        return resolvePublishedFormFromDb(serviceId, serviceType).map(this::toFormSchema);
    }

    private Optional<FormDefinition> resolvePublishedFormFromDb(UUID serviceId, String serviceType) {
        if (serviceId == null) {
            return Optional.empty();
        }

        String typeCode = serviceType != null ? serviceType.trim().toUpperCase() : null;

        // Resolve the pinned form row (history) from the binding/package, if any.
        // The package status is deliberately NOT a gate here: a retired package
        // still records which form key it was published with, and runtime resolves
        // the LIVE (PUBLISHED) version of that key.
        Map<Long, FormDefinition> formsById = formDefinitionRepository.list().stream()
                .filter(f -> f.id() != null)
                .collect(Collectors.toMap(FormDefinition::id, f -> f, (a, b) -> a));

        Long pinnedFormId = null;
        Optional<ServiceWorkflowBinding> bindingOpt = bindingRepository.findByServiceId(serviceId);
        Long packageId = bindingOpt.map(ServiceWorkflowBinding::getPackageId).orElse(null);
        if (packageId == null) {
            Optional<com.ethiopiaone.integration.customwf.domain.model.WfPackage> activePkg =
                    packageRepository.findActiveByServiceCatalogId(serviceId);
            if (activePkg.isPresent()) {
                packageId = activePkg.get().id();
            }
        }
        if (packageId != null && packageFormRepository != null) {
            List<WfPackageForm> links = packageFormRepository.findByPackage(packageId);
            if (!links.isEmpty()) {
                // A package can carry several forms (one per service type); the
                // pinned row must be the one authored for the requested lineage.
                pinnedFormId = links.stream()
                        .map(link -> formsById.get(link.formId()))
                        .filter(java.util.Objects::nonNull)
                        .filter(f -> java.util.Objects.equals(f.serviceId(), serviceId)
                                && (typeCode == null || java.util.Objects.equals(f.serviceType(), typeCode)))
                        .map(FormDefinition::id)
                        .findFirst()
                        .orElse(links.get(0).formId());
            }
        }

        // Resolve by formKey of the pinned row: take its key, then return the
        // PUBLISHED row carrying that key (same service_id + service_type).
        FormDefinition pinned = pinnedFormId == null ? null : formsById.get(pinnedFormId);
        if (pinned != null) {
            String formKey = pinned.formKey();
            if (formKey != null && !formKey.isBlank()) {
                Optional<FormDefinition> publishedByKey =
                        formDefinitionRepository.findPublishedForKey(formKey);
                if (publishedByKey.isPresent()) {
                    FormDefinition cand = publishedByKey.get();
                    if (java.util.Objects.equals(cand.serviceId(), serviceId)
                            && java.util.Objects.equals(cand.serviceType(), typeCode)) {
                        return Optional.of(cand);
                    }
                }
            }
        }

        // Fallback (legacy rows without a pinned key): only when the bound
        // package itself is PUBLISHED, preserving the original gate. Retired
        // packages resolve solely through the pinned form's formKey above.
        if (packageId != null) {
            Optional<com.ethiopiaone.integration.customwf.domain.model.WfPackage> pkgOpt =
                    packageRepository.findById(packageId);
            if (pkgOpt.isPresent() && pkgOpt.get().status() == WfPackageStatus.PUBLISHED) {
                return formDefinitionRepository.findPublishedForService(serviceId, typeCode);
            }
        }
        return Optional.empty();
    }

    /**
     * Flattens a published forms-js JSON Schema into the legacy TEXT/number/... field list.
     *
     * <p>The flattening used to type every field {@link FormFieldType#TEXT}, which was safe
     * only while {@code form_definition} rows came from the YAML catalogue. A published
     * package form is authored in the modeler's form-js editor, so it carries real types —
     * {@code "type": "boolean"} for a checkbox, {@code enum} for a select — and hard-coding
     * TEXT made {@link #validateServiceFormData} reject the published form's own submissions
     * with "serviceFormData.docValid must be of type text". The types are therefore derived
     * from the stored document (see {@link #deriveType}); citizens still render the <em>raw</em>
     * schema with form-js, so this view only has to be faithful enough to validate and coerce.</p>
     */
    private FormSchema toFormSchema(FormDefinition formDef) {
        FormSchema schema = new FormSchema();
        schema.setTitle(formDef.title());
        Map<String, Object> fields = formDef.fields();
        if (fields != null && fields.get("properties") instanceof Map<?, ?> props) {
            Set<String> requiredKeys = requiredKeys(fields.get("required"));
            List<FormFieldDefinition> fieldList = new ArrayList<>();
            for (Map.Entry<?, ?> entry : props.entrySet()) {
                String key = String.valueOf(entry.getKey());
                Map<String, Object> raw = entry.getValue() instanceof Map<?, ?> m
                        ? castMap(m)
                        : Map.of();
                fieldList.add(fieldFromRawSchema(key, raw, requiredKeys.contains(key)));
            }
            schema.setFields(fieldList);
        } else {
            // A form-js authoring document ({type, components: [...]}) carries no JSON Schema
            // properties; nothing to validate against, same as a row with no fields at all.
            schema.setFields(List.of());
        }
        schema.setVariableMapping(formDef.variableMapping());
        return schema;
    }

    private static Map<String, Object> castMap(Map<?, ?> source) {
        Map<String, Object> copy = new LinkedHashMap<>();
        source.forEach((k, v) -> copy.put(String.valueOf(k), v));
        return copy;
    }

    private static Set<String> requiredKeys(Object rawRequired) {
        if (!(rawRequired instanceof List<?> list)) {
            return Set.of();
        }
        return list.stream().map(String::valueOf).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static FormFieldDefinition fieldFromRawSchema(String key, Map<String, Object> raw,
                                                          boolean required) {
        FormFieldDefinition fd = new FormFieldDefinition();
        fd.setKey(key);
        String title = raw.get("title") instanceof String t ? t : null;
        String description = raw.get("description") instanceof String d ? d : null;
        String dateLabel = raw.get("x-form-js-date-label") instanceof String dl ? dl
                : (raw.get("dateLabel") instanceof String dl2 ? dl2 : null);
        String label = title;
        if (label == null || label.isBlank() || label.equals(key)) {
            if (dateLabel != null && !dateLabel.isBlank()) {
                label = dateLabel;
            } else if (description != null && !description.isBlank()) {
                label = description;
            } else if (title != null && !title.isBlank()) {
                label = title;
            } else {
                label = key;
            }
        }
        fd.setLabel(label);
        fd.setType(deriveType(raw));
        fd.setRequired(required);
        if (raw.get("enum") instanceof List<?> choices) {
            fd.setAllowedValues(choices.stream().map(String::valueOf).toList());
        }
        if (raw.get("x-required-when") instanceof Map<?, ?> cond) {
            Map<String, Object> requiredWhen = new java.util.LinkedHashMap<>();
            cond.forEach((k, v) -> requiredWhen.put(String.valueOf(k), v));
            fd.setRequiredWhen(requiredWhen);
        }
        if (raw.get("maxLength") instanceof Number maxLength) {
            fd.setMaxLength(maxLength.intValue());
        }
        if (raw.get("minimum") instanceof Number min) {
            fd.setMin(min.doubleValue());
        }
        if (raw.get("maximum") instanceof Number max) {
            fd.setMax(max.doubleValue());
        }
        return fd;
    }

    /**
     * {@code x-form-js-type} first, because it names the actual control the citizen filled in;
     * JSON Schema {@code type} second; {@code enum} presence decides ENUM over TEXT. Unknown
     * shapes fall back to TEXT, which is what every YAML-configured field already was.
     */
    private static FormFieldType deriveType(Map<String, Object> raw) {
        boolean hasEnum = raw.get("enum") instanceof List<?>;
        String formJsType = raw.get("x-form-js-type") instanceof String s ? s : null;
        if (formJsType != null) {
            return switch (formJsType) {
                case "checkbox", "checklist" -> FormFieldType.BOOLEAN;
                case "number" -> FormFieldType.NUMBER;
                case "datetime" -> FormFieldType.DATE;
                case "select", "taglist" -> hasEnum ? FormFieldType.ENUM : FormFieldType.TEXT;
                case "filepicker" -> FormFieldType.FILE;
                default -> hasEnum ? FormFieldType.ENUM : FormFieldType.TEXT;
            };
        }
        Object jsonType = raw.get("type");
        if ("boolean".equals(jsonType)) {
            return FormFieldType.BOOLEAN;
        }
        if ("number".equals(jsonType) || "integer".equals(jsonType)) {
            return FormFieldType.NUMBER;
        }
        if (hasEnum) {
            return FormFieldType.ENUM;
        }
        return FormFieldType.TEXT;
    }

    private Optional<FormSchema> schemaFor(
            WorkflowProperties.ProcessDefinition definition,
            String serviceType
    ) {
        if (definition == null) {
            return Optional.empty();
        }
        if (serviceType != null && definition.getTypeFormSchemas() != null
                && !definition.getTypeFormSchemas().isEmpty()) {
            FormSchema typed = definition.getTypeFormSchemas()
                    .get(serviceType.trim().toUpperCase());
            if (typed != null) {
                return Optional.of(typed);
            }
        }
        return Optional.ofNullable(definition.getFormSchema());
    }

    public void validateServiceFormData(
            String bpmnProcessId,
            java.util.UUID serviceId,
            String serviceCategory,
            String serviceType,
            Map<String, Object> serviceFormData
    ) {
        Optional<FormSchema> schema = resolveFor(bpmnProcessId, serviceId, serviceCategory, serviceType);
        if (schema.isEmpty()) {
            return;
        }
        FormSchema formSchema = schema.get();
        List<String> violations = new ArrayList<>();

        for (FormFieldDefinition field : formSchema.getFields()) {
            Object value = serviceFormData == null ? null : serviceFormData.get(field.getKey());
            if ((value == null || (value instanceof String s && s.isBlank()))
                    && field.isRequired()) {
                violations.add("serviceFormData." + field.getKey() + " is required");
                continue;
            }
            if (value == null) {
                continue;
            }
            if (!isTypeValid(field, value)) {
                violations.add("serviceFormData." + field.getKey()
                        + " must be of type " + field.getType().name().toLowerCase());
            } else if (field.getType() == FormFieldType.ENUM
                    && !field.getAllowedValues().isEmpty()
                    && !field.getAllowedValues().contains(value.toString())) {
                violations.add("serviceFormData." + field.getKey()
                        + " must be one of " + field.getAllowedValues());
            } else if (field.getType() == FormFieldType.NUMBER) {
                validateNumber(field, value, violations);
            } else if (field.getType() == FormFieldType.TEXT
                    && field.getMaxLength() != null
                    && value.toString().length() > field.getMaxLength()) {
                violations.add("serviceFormData." + field.getKey()
                        + " must not exceed " + field.getMaxLength() + " characters");
            }
        }

        if (!violations.isEmpty()) {
            throw new CitizenApplicationValidationException(violations);
        }
    }

    public void validateServiceFormData(
            java.util.UUID serviceId,
            String serviceCategory,
            Map<String, Object> serviceFormData
    ) {
        validateServiceFormData(null, serviceId, serviceCategory, null, serviceFormData);
    }

    /**
     * Validates task-completion variables against a form schema and coerces them
     * into the typed values that should be stored as top-level process variables.
     *
     * <ul>
     *   <li>Keys not present in the schema are rejected (no overwriting of
     *       {@code applicationId}, {@code formData} or other process variables).</li>
     *   <li>Required fields must be present; a field carrying
     *       {@code x-required-when} is required only when all its condition
     *       entries match the current variables.</li>
     *   <li>Values are coerced per type: {@code "true"/"false"} strings become
     *       {@link Boolean} for checkbox/radio fields, numeric strings become
     *       {@link Number}.</li>
     * </ul>
     *
     * @return the coerced, schema-scoped variable map (top-level process
     *         variables). Never mutates the input.
     * @throws FormValidationException with field-level errors on any violation.
     */
    public Map<String, Object> validateTaskVariables(
            FormSchema schema,
            Map<String, Object> variables
    ) {
        java.util.List<FormFieldError> errors = new java.util.ArrayList<>();
        Map<String, Object> coerced = new java.util.LinkedHashMap<>();

        java.util.Set<String> schemaKeys = schema.getFields().stream()
                .map(FormFieldDefinition::getKey)
                .collect(java.util.stream.Collectors.toCollection(java.util.LinkedHashSet::new));

        // Reject keys that are not part of the form schema.
        if (variables != null) {
            for (String key : variables.keySet()) {
                if (!schemaKeys.contains(key)) {
                    errors.add(new FormFieldError(key,
                            "Field '" + key + "' is not part of the form schema"));
                }
            }
        }

        for (FormFieldDefinition field : schema.getFields()) {
            Object value = variables == null ? null : variables.get(field.getKey());

            boolean required = field.isRequired();
            if (field.getRequiredWhen() != null && !field.getRequiredWhen().isEmpty()) {
                boolean met = field.getRequiredWhen().entrySet().stream()
                        .allMatch(e -> java.util.Objects.deepEquals(
                                variables == null ? null : variables.get(e.getKey()), e.getValue()));
                if (met) {
                    required = true;
                }
            }

            if (required && isBlank(value)) {
                errors.add(new FormFieldError(field.getKey(),
                        "Required field '" + field.getKey() + "' is missing"));
                continue;
            }
            if (value == null) {
                continue;
            }

            Object cv = coerceField(field, value, errors);
            if (cv != null) {
                coerced.put(field.getKey(), cv);
            }
        }

        if (!errors.isEmpty()) {
            throw new FormValidationException(errors);
        }
        return coerced;
    }

    private static boolean isBlank(Object value) {
        if (value == null) {
            return true;
        }
        if (value instanceof String s) {
            return s.isBlank();
        }
        return false;
    }

    /**
     * Coerces a submitted value to the field's declared type, recording a
     * field-level error on failure and returning null so the value is not
     * stored.
     */
    private Object coerceField(
            FormFieldDefinition field,
            Object value,
            java.util.List<FormFieldError> errors
    ) {
        return switch (field.getType()) {
            case BOOLEAN -> {
                if (value instanceof Boolean) {
                    yield value;
                }
                if (value instanceof String s) {
                    if ("true".equalsIgnoreCase(s) || "false".equalsIgnoreCase(s)) {
                        yield Boolean.parseBoolean(s);
                    }
                    errors.add(new FormFieldError(field.getKey(),
                            "Field '" + field.getKey() + "' must be a boolean"));
                    yield null;
                }
                errors.add(new FormFieldError(field.getKey(),
                        "Field '" + field.getKey() + "' must be a boolean"));
                yield null;
            }
            case NUMBER -> {
                if (value instanceof Number) {
                    yield value;
                }
                if (value instanceof String s) {
                    try {
                        yield parseNumber(s);
                    } catch (NumberFormatException ex) {
                        errors.add(new FormFieldError(field.getKey(),
                                "Field '" + field.getKey() + "' must be a number"));
                        yield null;
                    }
                }
                errors.add(new FormFieldError(field.getKey(),
                        "Field '" + field.getKey() + "' must be a number"));
                yield null;
            }
            case TEXT, DATE -> {
                if (value instanceof String) {
                    yield value;
                }
                errors.add(new FormFieldError(field.getKey(),
                        "Field '" + field.getKey() + "' must be text"));
                yield null;
            }
            case ENUM -> {
                if (value instanceof String s) {
                    if (field.getAllowedValues().isEmpty()
                            || field.getAllowedValues().contains(s)) {
                        yield s;
                    }
                    errors.add(new FormFieldError(field.getKey(),
                            "Field '" + field.getKey() + "' must be one of "
                                    + field.getAllowedValues()));
                    yield null;
                }
                errors.add(new FormFieldError(field.getKey(),
                        "Field '" + field.getKey() + "' must be text"));
                yield null;
            }
            case FILE -> value;
        };
    }

    private static Number parseNumber(String s) {
        if (s.contains(".")) {
            return Double.parseDouble(s);
        }
        return Long.parseLong(s);
    }

    public Map<String, Object> expandToProcessVariables(
            String bpmnProcessId,
            java.util.UUID serviceId,
            String serviceCategory,
            String serviceType,
            Map<String, Object> serviceFormData
    ) {
        if (serviceFormData == null || serviceFormData.isEmpty()) {
            return new LinkedHashMap<>();
        }

        Optional<FormSchema> schema = resolveFor(bpmnProcessId, serviceId, serviceCategory, serviceType);
        if (schema.isEmpty()) {
            return new LinkedHashMap<>(serviceFormData);
        }

        FormSchema formSchema = schema.get();
        Map<String, Object> variables = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : serviceFormData.entrySet()) {
            String varName = formSchema.variableNameFor(entry.getKey())
                    .orElse(entry.getKey());
            FormFieldDefinition field = formSchema.field(entry.getKey()).orElse(null);
            variables.put(varName, field != null ? coerce(field, entry.getValue()) : entry.getValue());
        }
        return variables;
    }

    public Map<String, Object> buildServiceVariables(
            String bpmnProcessId,
            java.util.UUID serviceId,
            String serviceCategory,
            String serviceType,
            Map<String, Object> serviceFormData
    ) {
        return expandToProcessVariables(bpmnProcessId, serviceId, serviceCategory, serviceType, serviceFormData);
    }

    public Map<String, Object> buildServiceVariables(
            java.util.UUID serviceId,
            String serviceCategory,
            Map<String, Object> serviceFormData
    ) {
        return expandToProcessVariables(null, serviceId, serviceCategory, null, serviceFormData);
    }

    private boolean isTypeValid(FormFieldDefinition field, Object value) {
        return switch (field.getType()) {
            case TEXT, DATE, ENUM -> value instanceof String;
            case NUMBER -> value instanceof Number;
            case BOOLEAN -> value instanceof Boolean;
            case FILE -> value != null; // file upload reference object (Map or other)
        };
    }

    private void validateNumber(FormFieldDefinition field, Object value,
                                List<String> violations) {
        double num = ((Number) value).doubleValue();
        if (field.getMin() != null && num < field.getMin()) {
            violations.add("serviceFormData." + field.getKey()
                    + " must be at least " + field.getMin());
        }
        if (field.getMax() != null && num > field.getMax()) {
            violations.add("serviceFormData." + field.getKey()
                    + " must be at most " + field.getMax());
        }
    }

    private Object coerce(FormFieldDefinition field, Object value) {
        if (field.getType() == FormFieldType.NUMBER && value instanceof Number) {
            return value;
        }
        if (field.getType() == FormFieldType.NUMBER && value instanceof String s) {
            try {
                if (s.contains(".")) {
                    return Double.parseDouble(s);
                }
                return Long.parseLong(s);
            } catch (NumberFormatException ex) {
                return value;
            }
        }
        if (field.getType() == FormFieldType.BOOLEAN && value instanceof String s) {
            return Boolean.parseBoolean(s);
        }
        return value;
    }
}
