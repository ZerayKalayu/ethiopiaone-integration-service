package com.ethiopiaone.integration.customwf.application.service.dto;

import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser.PackageDescriptor;

import java.util.List;
import java.util.Map;

/**
 * A workflow package and everything needed to reopen it in the modeler
 * ({@code GET /api/v1/packages/{id}/artifacts}): the package row's own metadata,
 * the deployed BPMN XML, and the attached DMN graphs and forms with the payloads
 * an editor imports.
 *
 * <p>This is deliberately not {@link PackageDescriptor}: the descriptor is the
 * runtime projection (tasks, topics, decision references) the validator and
 * binder read, whereas this is the authoring round-trip — the exact XML, JSON
 * Schema and variable mappings the modeler must hand back to its editors.</p>
 */
public record PackageArtifacts(
        Long id,
        String packageKey,
        String name,
        Integer version,
        String status,
        Long definitionId,
        String serviceCatalogId,
        long lockVersion,
        String bpmnXml,
        List<DmnArtifact> dmns,
        List<FormArtifact> forms
) {

    /** One attached DMN graph, with the XML needed to reopen it. */
    public record DmnArtifact(
            Long id,
            String dmnKey,
            String name,
            Integer version,
            String dmnXml,
            List<String> decisionIds
    ) {
    }

    /** One attached form, with the JSON Schema and mapping needed to reopen it. */
    public record FormArtifact(
            Long id,
            String serviceId,
            String serviceType,
            String formKey,
            String title,
            Integer version,
            String status,
            Map<String, Object> schema,
            Map<String, String> variableMapping
    ) {
    }
}
