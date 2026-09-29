// application/service/workflow/FormSchemaService.java
package com.ethiopiaone.integration.application.service.workflow;

import com.ethiopiaone.integration.customwf.application.port.out.FormDefinitionRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfPackageRepository;
import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.customwf.domain.enums.WfPackageStatus;
import com.ethiopiaone.integration.domain.exception.CitizenApplicationValidationException;
import com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding;
import com.ethiopiaone.integration.application.port.out.ServiceWorkflowBindingRepository;
import com.ethiopiaone.integration.domain.model.form.FormFieldDefinition;
import com.ethiopiaone.integration.domain.model.form.FormFieldType;
import com.ethiopiaone.integration.domain.model.form.FormSchema;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class FormSchemaService {

    private final WorkflowProperties workflowProperties;
    private final FormDefinitionRepository formDefinitionRepository;
    private final ServiceWorkflowBindingRepository bindingRepository;
    private final WfPackageRepository packageRepository;

    public FormSchemaService(WorkflowProperties workflowProperties,
                             FormDefinitionRepository formDefinitionRepository,
                             ServiceWorkflowBindingRepository bindingRepository,
                             WfPackageRepository packageRepository) {
        this.workflowProperties = workflowProperties;
        this.formDefinitionRepository = formDefinitionRepository;
        this.bindingRepository = bindingRepository;
        this.packageRepository = packageRepository;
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

    private Optional<FormSchema> resolveFromDb(UUID serviceId, String serviceType) {
        if (serviceId == null) {
            return Optional.empty();
        }

        Optional<ServiceWorkflowBinding> bindingOpt = bindingRepository.findByServiceId(serviceId);
        if (bindingOpt.isEmpty()) {
            return Optional.empty();
        }

        ServiceWorkflowBinding binding = bindingOpt.get();
        Long packageId = binding.getPackageId();
        if (packageId == null) {
            return Optional.empty();
        }

        Optional<com.ethiopiaone.integration.customwf.domain.model.WfPackage> pkgOpt =
                packageRepository.findById(packageId);
        if (pkgOpt.isEmpty() || pkgOpt.get().status() != WfPackageStatus.PUBLISHED) {
            return Optional.empty();
        }

        String typeCode = serviceType != null ? serviceType.trim().toUpperCase() : null;
        Optional<FormDefinition> formDefOpt = formDefinitionRepository.findPublishedForService(serviceId, typeCode);
        if (formDefOpt.isEmpty()) {
            return Optional.empty();
        }

        FormDefinition formDef = formDefOpt.get();
        return Optional.of(toFormSchema(formDef));
    }

    private FormSchema toFormSchema(FormDefinition formDef) {
        FormSchema schema = new FormSchema();
        schema.setTitle(formDef.title());
        schema.setFields(formDef.fields());
        schema.setVariableMapping(formDef.variableMapping());
        return schema;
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
