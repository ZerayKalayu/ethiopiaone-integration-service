package com.ethiopiaone.integration.customwf.application.service;

import com.ethiopiaone.integration.application.port.out.ServiceWorkflowBindingRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDefinitionRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDmnRepository;
import com.ethiopiaone.integration.customwf.application.port.out.FormDefinitionRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfDmnInputBindingRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfPackageDmnRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfPackageRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfTaskRoleOverrideRepository;
import com.ethiopiaone.integration.customwf.application.service.dto.PackageValidationInputs;
import com.ethiopiaone.integration.customwf.domain.enums.WfPackageStatus;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.exception.PackageValidationFailedException;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDefinition;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDmn;
import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.customwf.domain.model.ValidationReport;
import com.ethiopiaone.integration.customwf.domain.model.WfDmnInputBinding;
import com.ethiopiaone.integration.customwf.domain.model.WfPackage;
import com.ethiopiaone.integration.customwf.domain.model.WfPackageDmn;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser;
import com.ethiopiaone.integration.customwf.infrastructure.engine.parser.PackageDescriptorParser.PackageDescriptor;
import com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The package use case: author a DRAFT bundle, describe it, validate it, declare
 * its DMN input bindings, and publish it.
 *
 * <p>Deploying is delegated, never reimplemented. The BPMN goes through
 * {@link CustomWorkflowEngineService#deploy} and each DMN through
 * {@link CustomWfDmnService#deploy}, because those are the only two places that
 * know how a {@code custom_wf_definition} version is numbered
 * ({@code max(version) + 1}, {@code active = true}) or how a DMN's
 * {@code decision_ids} are denormalised at deploy time. A second writer here
 * would drift from both on the first version bump.</p>
 *
 * <p>Ordering is forced by the schema: {@code wf_package.definition_id} is
 * {@code NOT NULL} with a foreign key, so the BPMN row must exist before the
 * package row, and the {@code wf_package_dmn} rows must follow the package row
 * (their own {@code package_id} foreign key).</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WfPackageService {

    private final WfPackageRepository packageRepository;
    private final WfPackageDmnRepository packageDmnRepository;
    private final WfDmnInputBindingRepository bindingRepository;
    private final WfTaskRoleOverrideRepository roleOverrideRepository;
    private final FormDefinitionRepository formRepository;
    private final CustomWfDefinitionRepository definitionRepository;
    private final CustomWfDmnRepository dmnRepository;
    private final ServiceWorkflowBindingRepository serviceBindingRepository;
    private final CustomWorkflowEngineService engine;
    private final CustomWfDmnService dmnService;
    private final PackageDescriptorParser descriptorParser;
    private final PackageValidator validator;

    /**
     * Creates a DRAFT package from a BPMN plus zero or more DMN documents.
     *
     * <p>Deploys the BPMN and every DMN first, then writes the package row and
     * the {@code wf_package_dmn} membership. The result is a draft nothing can
     * run until {@link #publish(Long)} accepts it — deploy only stores the
     * models, it does not make them live.</p>
     */
    @Transactional
    public WfPackage createDraft(String packageKey, String name, String bpmnXml, List<String> dmnXmls) {
        if (packageKey == null || packageKey.isBlank()) {
            throw new CustomWorkflowException("packageKey is required");
        }
        if (bpmnXml == null || bpmnXml.isBlank()) {
            throw new CustomWorkflowException("bpmnXml (BPMN XML string) is required");
        }
        String key = packageKey.trim();

        CustomWfDefinition definition = engine.deploy(key, name, bpmnXml);

        List<CustomWfDmn> deployed = new ArrayList<>();
        for (String dmnXml : nonBlank(dmnXmls)) {
            // dmnKey and name are left null so CustomWfDmnService takes them from
            // the document's <definitions id> and name, which is the same rule
            // the standalone DMN deploy endpoint applies.
            deployed.add(dmnService.deploy(null, null, dmnXml));
        }

        WfPackage saved = packageRepository.save(new WfPackage(
                null, key, name, nextVersion(key), WfPackageStatus.DRAFT,
                definition.id(), null, null, null));

        if (!deployed.isEmpty()) {
            List<WfPackageDmn> links = deployed.stream()
                    .map(dmn -> new WfPackageDmn(saved.id(), dmn.id()))
                    .distinct()
                    .toList();
            packageDmnRepository.saveAll(links);
            log.info("Package '{}' v{} created as DRAFT with {} DMN graph(s) attached (definition {})",
                    key, saved.version(), links.size(), definition.id());
        } else {
            log.info("Package '{}' v{} created as DRAFT with no DMN (definition {})",
                    key, saved.version(), definition.id());
        }
        return saved;
    }

    /**
     * The package's descriptor, recomputed from the stored BPMN and the DMN graphs
     * in {@code wf_package_dmn}. Nothing is cached: the models are the source of
     * truth, so a re-deployed definition is reflected on the next call.
     */
    @Transactional(readOnly = true)
    public PackageDescriptor descriptor(Long id) {
        WfPackage pkg = get(id);
        CustomWfDefinition definition = definitionRepository.findById(pkg.definitionId())
                .orElseThrow(() -> new CustomWorkflowException("Package " + id + " points at definition "
                        + pkg.definitionId() + ", which no longer exists"));
        return descriptorParser.parse(pkg.packageKey(), definition.bpmnXml(), attachedDmnXmls(id));
    }

    /** The publish gate, callable on its own so an author can check before trying. */
    @Transactional(readOnly = true)
    public ValidationReport validate(Long id) {
        return validator.validate(descriptor(id), validationInputs(id));
    }

    /**
     * Publishes a package, refusing while it has validation errors.
     *
     * <p>The report is computed and the exception raised before the first write,
     * so a rejected publish leaves {@code status} and {@code published_at}
     * exactly as they were — the status change is not undone by a rollback, it
     * simply never happens.</p>
     *
     * <p>Publishing a new version retires the incumbent of the same key in the
     * same transaction, because {@code uq_wf_package_published} is a unique
     * index on {@code package_key WHERE status = 'PUBLISHED'}: two live versions
     * of one key are rejected by the database, and the endpoint would otherwise
     * have to guess which to demote.</p>
     */
    @Transactional
    public WfPackage publish(Long id) {
        WfPackage pkg = get(id);
        if (pkg.status() == WfPackageStatus.RETIRED) {
            throw new CustomWorkflowException("Package " + id + " is RETIRED; create a new DRAFT version"
                    + " of '" + pkg.packageKey() + "' instead of re-publishing it");
        }

        ValidationReport report = validate(id);
        if (report.hasErrors()) {
            throw new PackageValidationFailedException(id, report);
        }

        LocalDateTime now = LocalDateTime.now();
        packageRepository.findPublishedByKey(pkg.packageKey())
                .filter(incumbent -> !Objects.equals(incumbent.id(), pkg.id()))
                .ifPresent(incumbent -> {
                    packageRepository.save(new WfPackage(
                            incumbent.id(), incumbent.packageKey(), incumbent.name(), incumbent.version(),
                            WfPackageStatus.RETIRED, incumbent.definitionId(), incumbent.publishedAt(),
                            incumbent.createdAt(), now));
                    log.info("Package '{}' v{} retired by the publication of v{}",
                            incumbent.packageKey(), incumbent.version(), pkg.version());
                });

        WfPackage published = packageRepository.save(new WfPackage(
                pkg.id(), pkg.packageKey(), pkg.name(), pkg.version(),
                WfPackageStatus.PUBLISHED, pkg.definitionId(), now, pkg.createdAt(), now));
        log.info("Package '{}' v{} published ({} warning(s))",
                published.packageKey(), published.version(), report.warnings().size());
        return published;
    }

    /**
     * Replaces the package's {@code wf_dmn_input_binding} set in one call.
     *
     * <p>Replace, not merge: the request is the complete desired state. A
     * {@code (decisionId, inputName)} already present keeps its row id so the
     * write is an UPDATE, anything else is an INSERT, and a row the caller
     * dropped is deleted. Append-only would leave bindings for inputs that are no
     * longer bound, which would then satisfy validation for the wrong input.</p>
     */
    @Transactional
    public List<WfDmnInputBinding> replaceBindings(Long id, List<WfDmnInputBinding> requested) {
        WfPackage pkg = get(id);
        if (pkg.status() == WfPackageStatus.RETIRED) {
            throw new CustomWorkflowException("Package " + id + " is RETIRED; its bindings are frozen"
                    + " because running instances still read them");
        }

        Map<String, WfDmnInputBinding> existing = new LinkedHashMap<>();
        for (WfDmnInputBinding row : bindingRepository.findByPackage(id)) {
            existing.put(bindingKey(row.decisionId(), row.inputName()), row);
        }

        Set<String> seen = new LinkedHashSet<>();
        List<WfDmnInputBinding> upserts = new ArrayList<>();
        for (WfDmnInputBinding row : requested == null ? List.<WfDmnInputBinding>of() : requested) {
            requireShape(row);
            String key = bindingKey(row.decisionId(), row.inputName());
            if (!seen.add(key)) {
                throw new CustomWorkflowException("Duplicate binding for '" + key
                        + "' in the request; (decisionId, inputName) is unique per package");
            }
            WfDmnInputBinding prior = existing.get(key);
            upserts.add(new WfDmnInputBinding(
                    prior == null ? null : prior.id(), pkg.id(), row.decisionId(), row.inputName(),
                    row.source(), row.formFieldKey(), row.derivedFrom(), row.derivedMap(),
                    row.constantValue()));
        }

        bindingRepository.deleteByPackage(id);
        List<WfDmnInputBinding> saved = bindingRepository.saveAll(upserts);
        log.info("Package {} bindings replaced: {} row(s)", id, saved.size());
        return saved;
    }

    /**
     * The A9 shape check, run before the write so a malformed row is a 400 naming
     * the row rather than a {@code 23514} CHECK violation. The migration still
     * enforces it — this is a better message, not a weaker rule.
     */
    private static void requireShape(WfDmnInputBinding row) {
        if (row == null || row.decisionId() == null || row.decisionId().isBlank()) {
            throw new CustomWorkflowException("Each binding needs a decisionId");
        }
        if (row.inputName() == null || row.inputName().isBlank()) {
            throw new CustomWorkflowException("Binding for decision '" + row.decisionId() + "' needs an inputName");
        }
        String where = row.decisionId() + "#" + row.inputName();
        if (row.source() == null) {
            throw new CustomWorkflowException("Binding '" + where + "' needs a source: FORM_FIELD, DERIVED"
                    + " or CONSTANT");
        }
        switch (row.source()) {
            case FORM_FIELD -> {
                requirePresent(where, "formFieldKey", row.formFieldKey());
                requireAbsent(where, "derivedFrom", row.derivedFrom());
                requireAbsent(where, "derivedMap", row.derivedMap());
                requireAbsent(where, "constantValue", row.constantValue());
            }
            case DERIVED -> {
                requireAbsent(where, "formFieldKey", row.formFieldKey());
                requirePresent(where, "derivedFrom", row.derivedFrom());
                // derived_map is mandatory for DERIVED (A9): an identity remap is
                // written as {} so "remapped" and "not declared" stay distinguishable.
                if (row.derivedMap() == null) {
                    throw new CustomWorkflowException("Binding '" + where + "' is DERIVED and must carry a"
                            + " derivedMap; use {} for an identity remap (chk_wf_dmn_binding_shape)");
                }
                requireAbsent(where, "constantValue", row.constantValue());
            }
            case CONSTANT -> {
                requireAbsent(where, "formFieldKey", row.formFieldKey());
                requireAbsent(where, "derivedFrom", row.derivedFrom());
                requireAbsent(where, "derivedMap", row.derivedMap());
                if (row.constantValue() == null) {
                    throw new CustomWorkflowException("Binding '" + where + "' is CONSTANT and must carry a"
                            + " constantValue (chk_wf_dmn_binding_shape)");
                }
            }
        }
    }

    private static void requirePresent(String where, String field, Object value) {
        if (value == null || (value instanceof String s && s.isBlank())) {
            throw new CustomWorkflowException("Binding '" + where + "' is missing " + field);
        }
    }

    private static void requireAbsent(String where, String field, Object value) {
        if (value != null) {
            throw new CustomWorkflowException("Binding '" + where + "' must not set " + field
                    + "; exactly one source shape is permitted (chk_wf_dmn_binding_shape)");
        }
    }

    private static String bindingKey(String decisionId, String inputName) {
        return decisionId + "#" + inputName;
    }

    /** Gathers the four things the descriptor cannot know, for the validator. */
    private PackageValidationInputs validationInputs(Long packageId) {
        return new PackageValidationInputs(
                attachedDecisionIds(packageId),
                bindingRepository.findByPackage(packageId),
                roleOverrideRepository.findByPackage(packageId),
                targetForms(packageId));
    }

    private Set<String> attachedDecisionIds(Long packageId) {
        Set<String> decisionIds = new LinkedHashSet<>();
        for (WfPackageDmn link : packageDmnRepository.findByPackage(packageId)) {
            dmnRepository.findById(link.dmnId())
                    .ifPresent(dmn -> decisionIds.addAll(dmn.decisionIds()));
        }
        return decisionIds;
    }

    private List<String> attachedDmnXmls(Long packageId) {
        return packageDmnRepository.findByPackage(packageId).stream()
                .map(link -> dmnRepository.findById(link.dmnId()).orElse(null))
                .filter(Objects::nonNull)
                .map(CustomWfDmn::dmnXml)
                .toList();
    }

    /**
     * The forms a {@code FORM_FIELD} binding may legitimately read: those of
     * every service routed to this package.
     *
     * <p>{@code ServiceWorkflowBindingRepository} has no package-scoped finder,
     * so this reads the binding list and filters here rather than adding a query
     * to a core-module port for one call site. That is a deliberate trade, not an
     * oversight: the binding table is a handful of rows per service, and the
     * alternative touches a port the non-package read paths already depend on.</p>
     *
     * <p>All statuses count. A package is normally authored against a form that
     * is still a DRAFT, and rejecting that would force publishing the form before
     * the process that reads it.</p>
     */
    private List<FormDefinition> targetForms(Long packageId) {
        Set<UUID> serviceIds = serviceBindingRepository.findAll().stream()
                .filter(binding -> packageId.equals(binding.getPackageId()))
                .map(ServiceWorkflowBinding::getServiceId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (serviceIds.isEmpty()) {
            return List.of();
        }
        return formRepository.list().stream()
                .filter(form -> serviceIds.contains(form.serviceId()))
                .toList();
    }

    private int nextVersion(String packageKey) {
        return packageRepository.list().stream()
                .filter(p -> p.packageKey().equals(packageKey))
                .mapToInt(WfPackage::version)
                .max()
                .orElse(0) + 1;
    }

    @Transactional(readOnly = true)
    public WfPackage get(Long id) {
        return packageRepository.findById(id)
                .orElseThrow(() -> new CustomWorkflowException("Package not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<WfPackage> list() {
        return packageRepository.list();
    }

    private static List<String> nonBlank(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream()
                .filter(v -> v != null && !v.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
    }
}
