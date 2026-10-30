package com.ethiopiaone.integration.customwf.application.service;

import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDmnRepository;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnDecisionRequirements;
import com.ethiopiaone.integration.customwf.domain.dmn.DmnEvaluationException;
import com.ethiopiaone.integration.customwf.domain.exception.CustomWorkflowException;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDmn;
import com.ethiopiaone.integration.customwf.infrastructure.engine.dmn.parser.DmnXmlParser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Owns the custom engine's DMN store: deploying {@code .dmn} documents and
 * resolving the decision id a {@code <businessRuleTask>} names to a graph.
 *
 * <p>Unlike a BPMN definition, a DMN document is fully self-contained, so
 * deployment <em>parses</em> it — an unusable table must be rejected at deploy
 * time, not discovered as an incident on a running instance. The parse result
 * also yields the denormalised {@code decisionIds} the engine looks up.
 *
 * <p>Not auto-deployed from {@code src/main/resources}, exactly like custom BPMN
 * definitions: deploy a document with {@code POST /api/v1/custom-workflows/dmn}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomWfDmnService {

    private final CustomWfDmnRepository dmnRepository;
    private final DmnXmlParser dmnXmlParser;

    @Transactional(readOnly = true)
    public List<CustomWfDmn> list() {
        return dmnRepository.findAll().stream()
                .sorted(Comparator.comparing(CustomWfDmn::deployedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())).reversed())
                .toList();
    }

    @Transactional(readOnly = true)
    public CustomWfDmn get(Long id) {
        return dmnRepository.findById(id)
                .orElseThrow(() -> new CustomWorkflowException("DMN not found: " + id));
    }

    /**
     * Deploys a new version of a decision requirements graph. The document is
     * parsed up front so a malformed table or an unsupported decision shape is a
     * 400 at deploy time rather than an incident later.
     *
     * @param dmnKey  the graph's {@code <definitions id>}; inferred from the XML
     *                when omitted
     * @param name    display name; defaults to the graph name from the XML
     * @param dmnXml  the verbatim DMN document
     */
    @Transactional
    public CustomWfDmn saveDraft(String dmnKey, String name, String dmnXml) {
        if (dmnXml == null || dmnXml.isBlank()) {
            throw new CustomWorkflowException("dmnXml (DMN XML string) is required");
        }
        DmnDecisionRequirements graph = parseOrReject(dmnXml);

        String key = dmnKey == null || dmnKey.isBlank() ? graph.id() : dmnKey.trim();
        List<String> decisionIds = graph.decisions().stream().map(d -> d.id()).toList();
        String resolvedName = name == null || name.isBlank() ? graph.name() : name;

        java.util.Optional<CustomWfDmn> existingDraft = dmnRepository.findByDmnKeyAndStatus(key, "DRAFT");
        java.util.Optional<CustomWfDmn> published = dmnRepository.findByDmnKeyAndStatus(key, "PUBLISHED");

        if (existingDraft.isPresent()) {
            CustomWfDmn d = existingDraft.get();
            CustomWfDmn updated = new CustomWfDmn(
                    d.id(), key, resolvedName, graph.namespace(), d.version(), dmnXml, decisionIds,
                    "DRAFT", false, null);
            CustomWfDmn saved = dmnRepository.save(updated);
            log.info("Custom engine: saved DRAFT DMN '{}' v{} (in place)", key, saved.version());
            return saved;
        }

        int version;
        if (published.isPresent()) {
            version = published.get().version() + 1;
        } else {
            version = dmnRepository.findByDmnKey(key).stream()
                    .mapToInt(CustomWfDmn::version)
                    .max()
                    .orElse(0) + 1;
        }

        CustomWfDmn saved = dmnRepository.save(new CustomWfDmn(
                null, key, resolvedName, graph.namespace(), version, dmnXml, decisionIds,
                "DRAFT", false, null));
        log.info("Custom engine: created DRAFT DMN '{}' v{} with decision(s) {}", key, version, decisionIds);
        return saved;
    }

    /** Backwards-compatible alias: deploy now creates a DRAFT. */
    @Transactional
    public CustomWfDmn deploy(String dmnKey, String name, String dmnXml) {
        return saveDraft(dmnKey, name, dmnXml);
    }

    /**
     * The graph a decision id resolves to, or empty when no active graph
     * declares it. The caller decides what an unresolved id means (the
     * {@code decision-eval} topic turns it into an incident, so the node is
     * fixed rather than silently skipped).
     */
    @Transactional(readOnly = true)
    public Optional<CustomWfDmn> resolve(String decisionId) {
        if (decisionId == null || decisionId.isBlank()) {
            return Optional.empty();
        }
        return dmnRepository.findLatestActiveByDecisionId(decisionId);
    }

    /** Re-parses a stored graph. The document was validated at deploy time. */
    public DmnDecisionRequirements parse(CustomWfDmn dmn) {
        return parseOrReject(dmn.dmnXml());
    }

    /**
     * A document that will not parse is a user error at deploy time, so it is
     * reported as a {@link CustomWorkflowException} (a 400) rather than a
     * {@code DmnEvaluationException}, which means "this table is fine, this
     * evaluation failed" and belongs to the running-instance path.
     */
    private DmnDecisionRequirements parseOrReject(String dmnXml) {
        try {
            return dmnXmlParser.parse(dmnXml);
        } catch (DmnEvaluationException e) {
            throw new CustomWorkflowException("DMN document rejected: " + e.getMessage(), e);
        }
    }

    /** Every decision id callable from a BPMN {@code <businessRuleTask>}. */
    @Transactional(readOnly = true)
    public List<String> callableDecisionIds() {
        return list().stream()
                .filter(CustomWfDmn::active)
                .flatMap(d -> d.decisionIds().stream())
                .distinct()
                .sorted()
                .toList();
    }

    /** Retires a graph: its decision ids stop resolving, but its rows stay for history. */
    @Transactional
    public CustomWfDmn deactivate(Long id) {
        CustomWfDmn existing = get(id);
        if ("RETIRED".equals(existing.status())) {
            return existing;
        }
        CustomWfDmn retired = new CustomWfDmn(existing.id(), existing.dmnKey(), existing.name(),
                existing.namespace(), existing.version(), existing.dmnXml(), existing.decisionIds(),
                "RETIRED", false, existing.deployedAt());
        CustomWfDmn saved = dmnRepository.save(retired);
        log.info("Custom engine: deactivated DMN '{}' v{} (decisions {} no longer resolve)",
                saved.dmnKey(), saved.version(), saved.decisionIds());
        return saved;
    }

    /**
     * Publishes a DRAFT DMN definition, retiring the incumbent PUBLISHED one.
     * Publishing an already-PUBLISHED version is rejected.
     */
    @Transactional
    public CustomWfDmn publish(Long id) {
        CustomWfDmn existing = get(id);
        if ("RETIRED".equals(existing.status())) {
            throw new CustomWorkflowException("DMN " + id + " is RETIRED; create a new DRAFT version instead");
        }
        if ("PUBLISHED".equals(existing.status())) {
            throw new CustomWorkflowException("Already published");
        }

        // Lock all versions for this key to serialize concurrent publishes.
        dmnRepository.lockByDmnKey(existing.dmnKey());

        // Retire the incumbent PUBLISHED row first and flush before promoting.
        dmnRepository.findByDmnKeyAndStatus(existing.dmnKey(), "PUBLISHED")
                .filter(incumbent -> !java.util.Objects.equals(incumbent.id(), existing.id()))
                .ifPresent(incumbent -> {
                    CustomWfDmn retired = new CustomWfDmn(incumbent.id(), incumbent.dmnKey(), incumbent.name(),
                            incumbent.namespace(), incumbent.version(), incumbent.dmnXml(), incumbent.decisionIds(),
                            "RETIRED", false, incumbent.deployedAt());
                    dmnRepository.save(retired);
                    dmnRepository.flush();
                    log.info("DMN '{}' retired by publication of v{}", incumbent.dmnKey(), existing.version());
                });

        CustomWfDmn published = new CustomWfDmn(existing.id(), existing.dmnKey(), existing.name(),
                existing.namespace(), existing.version(), existing.dmnXml(), existing.decisionIds(),
                "PUBLISHED", true, LocalDateTime.now());
        CustomWfDmn saved = dmnRepository.save(published);
        dmnRepository.flush();
        log.info("DMN '{}' published at v{}", existing.dmnKey(), saved.version());
        return saved;
    }
}
