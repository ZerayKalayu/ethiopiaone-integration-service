package com.ethiopiaone.integration.customwf.application.service.dto;

import java.util.Map;
import java.util.UUID;

/**
 * One form document carried by a package upload (V45), the multipart
 * {@code form} part parsed into a value. The shape is
 * {@code FormDefinitionController.CreateFormRequest} verbatim, because a form
 * shipped with a package and a form authored standalone are the same write —
 * the package only adds membership ({@code wf_package_form}) and promotion to
 * PUBLISHED on publish.
 *
 * @param serviceId     the catalog service the form is anchored on (NOT NULL —
 *                      A1's "no orphan forms" rule applies to package forms too)
 * @param serviceType   optional uppercase type code; null = every type
 * @param formKey       stable key a user task names in
 *                      {@code <ethio:formDefinition formKey="..."/>}; upper-cased
 *                      on write
 * @param schema        the forms-js / JSON Schema document, stored as
 *                      {@code form_definition.fields}
 * @param variableMapping field key to process variable name
 */
public record PackageFormDraft(
        UUID serviceId,
        String serviceType,
        String formKey,
        String title,
        Map<String, Object> schema,
        Map<String, String> variableMapping
) {
}
