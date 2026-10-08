package com.ethiopiaone.integration.customwf.application.service.dto;

import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.customwf.domain.model.WfDmnInputBinding;
import com.ethiopiaone.integration.customwf.domain.model.WfTaskRoleOverride;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The things a package's descriptor cannot know about itself, gathered from
 * the database by {@code WfPackageService} and handed to the validator as one
 * immutable value.
 *
 * <p>The split is the whole point of the validator: the descriptor is computed
 * from BPMN/DMN XML and says what the <em>models</em> declare, while these are
 * the per-service choices Platform Rule 3 puts in the database. Keeping them in
 * separate parameters means the validator never reaches for a repository, and
 * the same descriptor can be validated against different binding sets in a test
 * without a Spring context.</p>
 *
 * @param attachedDecisionIds decision ids declared by the graphs in
 *                            {@code wf_package_dmn} for this package — the
 *                            package-scoped answer to "does this decisionId
 *                            exist?" (A3), deliberately <em>not</em> a global
 *                            scan of {@code custom_wf_dmn}
 * @param bindings            the package's {@code wf_dmn_input_binding} rows
 * @param roleOverrides       the package's {@code wf_task_role_override} rows
 * @param targetForms         the {@code form_definition} rows reachable from the
 *                            services routed to this package. A {@code FORM_FIELD}
 *                            binding is checked against their field keys, since
 *                            {@code wf_dmn_input_binding} deliberately carries no
 *                            {@code form_definition_id} FK — the key is the link
 * @param resolvableFormKeys  every {@code formKey} a user task may reference and
 *                            still resolve at runtime after this package
 *                            publishes (V45): the package's attached form keys,
 *                            the keys of {@code targetForms}, and every
 *                            PUBLISHED key anywhere. Matches
 *                            {@code GET /api/v1/forms/by-key/{key}}, which is
 *                            the lookup the engine will perform
 */
public record PackageValidationInputs(
        Set<String> attachedDecisionIds,
        List<WfDmnInputBinding> bindings,
        List<WfTaskRoleOverride> roleOverrides,
        List<FormDefinition> targetForms,
        Set<String> resolvableFormKeys
) {

    public PackageValidationInputs {
        // LinkedHashSet under an unmodifiableSet rather than Set.copyOf: the
        // copyOf factory does not promise iteration order, and the report's
        // order should not depend on which of two equal sets was built.
        attachedDecisionIds = attachedDecisionIds == null
                ? Set.of()
                : Collections.unmodifiableSet(new LinkedHashSet<>(attachedDecisionIds));
        bindings = bindings == null ? List.of() : List.copyOf(bindings);
        roleOverrides = roleOverrides == null ? List.of() : List.copyOf(roleOverrides);
        targetForms = targetForms == null ? List.of() : List.copyOf(targetForms);
        resolvableFormKeys = resolvableFormKeys == null
                ? Set.of()
                : Collections.unmodifiableSet(new LinkedHashSet<>(resolvableFormKeys));
    }
}
