package com.ethiopiaone.integration.customwf.engine;

import com.ethiopiaone.integration.application.port.out.PublicServiceRepository;
import com.ethiopiaone.integration.application.port.out.ServiceWorkflowBindingRepository;
import com.ethiopiaone.integration.customwf.application.port.out.CustomWfDmnRepository;
import com.ethiopiaone.integration.customwf.application.port.out.FormDefinitionRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfDmnInputBindingRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfPackageDmnRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfPackageFormRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfPackageRepository;
import com.ethiopiaone.integration.customwf.application.port.out.WfTaskRoleOverrideRepository;
import com.ethiopiaone.integration.customwf.domain.enums.FormDefinitionStatus;
import com.ethiopiaone.integration.customwf.domain.enums.WfPackageStatus;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfDmn;
import com.ethiopiaone.integration.customwf.domain.model.FormDefinition;
import com.ethiopiaone.integration.customwf.domain.model.WfDmnInputBinding;
import com.ethiopiaone.integration.customwf.domain.model.WfPackage;
import com.ethiopiaone.integration.customwf.domain.model.WfPackageDmn;
import com.ethiopiaone.integration.customwf.domain.model.WfPackageForm;
import com.ethiopiaone.integration.customwf.domain.model.WfTaskRoleOverride;
import com.ethiopiaone.integration.domain.model.PublicService;
import com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory stand-ins for the V40 package ports, so the package use case can be
 * exercised without Postgres, Spring or a deployed service.
 *
 * <p>Faithful to the production adapters in the two ways that matter to a
 * publish-time test:</p>
 * <ul>
 *   <li>{@code save} on a row with a {@code null} id assigns the next sequence
 *       value, as {@code CustomWfDefinitionAdapter} / {@code WfPackageAdapter}
 *       do via {@code @GeneratedValue(IDENTITY)}; a non-null id overwrites that
 *       row in place, as JPA's {@code save} on a detached entity does. That is
 *       what lets the publish test observe "the status did not change" as a
 *       genuine read-back of the stored row.</li>
 *   <li>{@code findPublishedByKey} returns at most one row, mirroring
 *       {@code uq_wf_package_published} — the unique index the endpoint relies
 *       on to demote the incumbent.</li>
 * </ul>
 *
 * <p>Complements {@link InMemoryCustomWfPorts}, which covers the engine's own
 * definition/DMN/draft/instance ports; the definition store is reused from
 * there rather than duplicated.</p>
 */
final class InMemoryPackagePorts {

    private InMemoryPackagePorts() {
    }

    static Packages packages() {
        return new Packages();
    }

    static PackageDmns packageDmns() {
        return new PackageDmns();
    }

    static PackageForms packageForms() {
        return new PackageForms();
    }

    static CatalogServices catalogServices() {
        return new CatalogServices();
    }

    static Bindings bindings() {
        return new Bindings();
    }

    static RoleOverrides roleOverrides() {
        return new RoleOverrides();
    }

    static Forms forms() {
        return new Forms();
    }

    static Dmns dmns() {
        return new Dmns();
    }

    static ServiceBindings serviceBindings() {
        return new ServiceBindings();
    }

    static final class Packages implements WfPackageRepository {

        private final AtomicLong seq = new AtomicLong();
        private final Map<Long, WfPackage> rows = new LinkedHashMap<>();

        @Override
        public WfPackage save(WfPackage pkg) {
            long id = pkg.id() == null ? seq.incrementAndGet() : pkg.id();
            rows.put(id, pkg.id() == null
                    ? new WfPackage(id, pkg.packageKey(), pkg.name(), pkg.version(), pkg.status(),
                            pkg.definitionId(), pkg.serviceCatalogId(), pkg.publishedAt(),
                            pkg.createdAt(), pkg.updatedAt(), pkg.lockVersion())
                    : pkg);
            return rows.get(id);
        }

        @Override
        public void flush() {
            // Writes land in the map as they are made, so there is nothing to push.
        }

        @Override
        public Optional<WfPackage> findById(Long id) {
            return Optional.ofNullable(rows.get(id));
        }

        @Override
        public Optional<WfPackage> findPublishedByKey(String packageKey) {
            return rows.values().stream()
                    .filter(p -> p.packageKey().equals(packageKey) && p.isPublished())
                    .max(Comparator.comparing(WfPackage::version))
                    .or(() -> Optional.empty());
        }

        @Override
        public Optional<WfPackage> findByKeyAndVersion(String packageKey, Integer version) {
            return rows.values().stream()
                    .filter(p -> p.packageKey().equals(packageKey) && p.version().equals(version))
                    .findFirst();
        }

        @Override
        public Optional<WfPackage> findActiveByServiceCatalogId(UUID serviceCatalogId) {
            if (serviceCatalogId == null) {
                return Optional.empty();
            }
            return rows.values().stream()
                    .filter(p -> serviceCatalogId.equals(p.serviceCatalogId())
                            && p.status() != WfPackageStatus.RETIRED)
                    .max(Comparator.comparing(WfPackage::version));
        }

        @Override
        public List<WfPackage> listActive() {
            return rows.values().stream()
                    .filter(p -> p.status() != WfPackageStatus.RETIRED)
                    .toList();
        }

        @Override
        public List<WfPackage> list() {
            return List.copyOf(rows.values());
        }
    }

    static final class PackageDmns implements WfPackageDmnRepository {

        private final List<WfPackageDmn> rows = new ArrayList<>();

        @Override
        public List<WfPackageDmn> findByPackage(Long packageId) {
            return rows.stream()
                    .filter(l -> l.packageId().equals(packageId))
                    .sorted(Comparator.comparing(WfPackageDmn::dmnId))
                    .toList();
        }

        @Override
        public List<WfPackageDmn> saveAll(List<WfPackageDmn> links) {
            links.forEach(link -> {
                rows.removeIf(existing -> existing.equals(link));
                rows.add(link);
            });
            return List.copyOf(links);
        }

        @Override
        public void deleteByPackage(Long packageId) {
            rows.removeIf(link -> link.packageId().equals(packageId));
        }
    }

    static final class PackageForms implements WfPackageFormRepository {

        private final List<WfPackageForm> rows = new ArrayList<>();

        @Override
        public List<WfPackageForm> findByPackage(Long packageId) {
            return rows.stream()
                    .filter(l -> l.packageId().equals(packageId))
                    .sorted(Comparator.comparing(WfPackageForm::formId))
                    .toList();
        }

        @Override
        public List<WfPackageForm> saveAll(List<WfPackageForm> links) {
            links.forEach(link -> {
                rows.removeIf(existing -> existing.equals(link));
                rows.add(link);
            });
            return List.copyOf(links);
        }

        @Override
        public void deleteByPackage(Long packageId) {
            rows.removeIf(link -> link.packageId().equals(packageId));
        }
    }

    /**
     * The catalog anchor A1 demands: only seeded ids resolve, so a form created
     * against an unknown service fails with the same 400
     * {@code FormDefinitionService} raises in production.
     */
    static final class CatalogServices implements PublicServiceRepository {

        private final Map<UUID, PublicService> rows = new LinkedHashMap<>();

        void seed(UUID id) {
            rows.put(id, PublicService.builder().id(id).build());
        }

        @Override
        public PublicService save(PublicService service) {
            rows.put(service.getId(), service);
            return service;
        }

        @Override
        public Optional<PublicService> findById(UUID id) {
            return Optional.ofNullable(rows.get(id));
        }

        @Override
        public Optional<PublicService> findByBpmnProcessId(String bpmnProcessId) {
            return rows.values().stream()
                    .filter(s -> Objects.equals(s.getBpmnProcessId(), bpmnProcessId))
                    .findFirst();
        }

        @Override
        public List<PublicService> findByCategoryId(UUID categoryId) {
            return rows.values().stream()
                    .filter(s -> Objects.equals(s.getCategoryId(), categoryId))
                    .toList();
        }

        @Override
        public List<PublicService> findByCategoryIdAndStatus(UUID categoryId, String status) {
            return rows.values().stream()
                    .filter(s -> Objects.equals(s.getCategoryId(), categoryId)
                            && Objects.equals(s.getStatus(), status))
                    .toList();
        }

        @Override
        public List<PublicService> findAll() {
            return List.copyOf(rows.values());
        }

        @Override
        public boolean existsByCode(String code) {
            return rows.values().stream().anyMatch(s -> Objects.equals(s.getCode(), code));
        }

        @Override
        public void deleteById(UUID id) {
            rows.remove(id);
        }
    }

    static final class Bindings implements WfDmnInputBindingRepository {

        private final AtomicLong seq = new AtomicLong();
        private final Map<Long, WfDmnInputBinding> rows = new LinkedHashMap<>();

        @Override
        public List<WfDmnInputBinding> findByPackage(Long packageId) {
            return rows.values().stream()
                    .filter(b -> b.packageId().equals(packageId))
                    .sorted(Comparator.comparing(WfDmnInputBinding::id))
                    .toList();
        }

        @Override
        public List<WfDmnInputBinding> saveAll(List<WfDmnInputBinding> bindings) {
            List<WfDmnInputBinding> stored = new ArrayList<>();
            for (WfDmnInputBinding b : bindings) {
                long id = b.id() == null ? seq.incrementAndGet() : b.id();
                WfDmnInputBinding row = new WfDmnInputBinding(id, b.packageId(), b.decisionId(), b.inputName(),
                        b.source(), b.formFieldKey(), b.derivedFrom(), b.derivedMap(), b.constantValue());
                rows.put(id, row);
                stored.add(row);
            }
            return List.copyOf(stored);
        }

        @Override
        public void deleteByPackage(Long packageId) {
            rows.values().removeIf(b -> b.packageId().equals(packageId));
        }
    }

    static final class RoleOverrides implements WfTaskRoleOverrideRepository {

        private final List<WfTaskRoleOverride> rows = new ArrayList<>();

        @Override
        public List<WfTaskRoleOverride> findByPackage(Long packageId) {
            return rows.stream().filter(r -> r.packageId().equals(packageId)).toList();
        }

        void seed(WfTaskRoleOverride row) {
            rows.add(row);
        }
    }

    static final class Forms implements FormDefinitionRepository {

        private final AtomicLong seq = new AtomicLong();
        private final Map<Long, FormDefinition> rows = new LinkedHashMap<>();

        @Override
        public FormDefinition save(FormDefinition form) {
            long id = form.id() == null ? seq.incrementAndGet() : form.id();
            FormDefinition stored = new FormDefinition(id, form.serviceId(), form.serviceType(),
                    form.formKey(),
                    form.version(), form.title(), form.fields(), form.variableMapping(), form.status(),
                    form.createdAt() == null ? LocalDateTime.now() : form.createdAt(),
                    form.updatedAt() == null ? LocalDateTime.now() : form.updatedAt());
            rows.put(id, stored);
            return stored;
        }

        @Override
        public Optional<FormDefinition> findPublishedForKey(String formKey) {
            if (formKey == null || formKey.isBlank()) {
                return Optional.empty();
            }
            return rows.values().stream()
                    .filter(f -> formKey.equals(f.formKey())
                            && f.status() == FormDefinitionStatus.PUBLISHED)
                    .findFirst();
        }

        @Override
        public Optional<FormDefinition> findPublishedForService(UUID serviceId, String serviceType) {
            return publishedFor(serviceId, serviceType)
                    .or(() -> publishedFor(serviceId, null));
        }

        private Optional<FormDefinition> publishedFor(UUID serviceId, String serviceType) {
            return rows.values().stream()
                    .filter(f -> f.serviceId().equals(serviceId)
                            && Objects.equals(f.serviceType(), serviceType)
                            && f.status() == FormDefinitionStatus.PUBLISHED)
                    .findFirst();
        }

        @Override
        public List<FormDefinition> list() {
            return List.copyOf(rows.values());
        }
    }

    static final class Dmns implements CustomWfDmnRepository {

        private final AtomicLong seq = new AtomicLong();
        private final Map<Long, CustomWfDmn> rows = new LinkedHashMap<>();

        @Override
        public CustomWfDmn save(CustomWfDmn dmn) {
            long id = dmn.id() == null ? seq.incrementAndGet() : dmn.id();
            CustomWfDmn stored = new CustomWfDmn(id, dmn.dmnKey(), dmn.name(), dmn.namespace(),
                    dmn.version(), dmn.dmnXml(), dmn.decisionIds(), dmn.status(), dmn.active(), dmn.deployedAt());
            rows.put(id, stored);
            return stored;
        }

        @Override
        public Optional<CustomWfDmn> findById(Long id) {
            return Optional.ofNullable(rows.get(id));
        }

        @Override
        public List<CustomWfDmn> findAll() {
            return List.copyOf(rows.values());
        }

        @Override
        public List<CustomWfDmn> findByDmnKey(String dmnKey) {
            return rows.values().stream().filter(d -> d.dmnKey().equals(dmnKey)).toList();
        }

        @Override
        public Optional<CustomWfDmn> findLatestActiveByDecisionId(String decisionId) {
            return rows.values().stream()
                    .filter(d -> d.active() && d.holdsDecision(decisionId))
                    .max(Comparator.comparing(CustomWfDmn::deployedAt,
                            Comparator.nullsLast(Comparator.naturalOrder())));
        }

        @Override
        public void flush() {
            // no-op for in-memory
        }

        @Override
        public List<CustomWfDmn> lockByDmnKey(String dmnKey) {
            return findByDmnKey(dmnKey);
        }

        @Override
        public Optional<CustomWfDmn> findByDmnKeyAndStatus(String dmnKey, String status) {
            return rows.values().stream()
                    .filter(d -> Objects.equals(d.dmnKey(), dmnKey))
                .filter(d -> Objects.equals(d.status(), status))
                    .max(Comparator.comparing(CustomWfDmn::deployedAt,
                            Comparator.nullsLast(Comparator.naturalOrder())));
        }
    }

    static final class ServiceBindings implements ServiceWorkflowBindingRepository {

        private final List<ServiceWorkflowBinding> rows = new ArrayList<>();

        void seed(ServiceWorkflowBinding binding) {
            rows.add(binding);
        }

        @Override
        public ServiceWorkflowBinding save(ServiceWorkflowBinding binding) {
            // Faithful to the JPA adapter: a null id is a new row (the
            // persistence mapper assigns a UUID) and a non-null id merges in
            // place. Appending unconditionally would leave two rows for one
            // service after a package re-bind, which the real table's
            // uq_swb_service_type would refuse — and would make findByServiceId
            // return the stale row.
            ServiceWorkflowBinding stored = binding.getId() != null
                    ? binding
                    : binding.toBuilder().id(UUID.randomUUID()).build();
            rows.removeIf(row -> Objects.equals(row.getId(), stored.getId()));
            rows.add(stored);
            return stored;
        }

        @Override
        public Optional<ServiceWorkflowBinding> findById(UUID id) {
            return rows.stream().filter(b -> b.getId().equals(id)).findFirst();
        }

        @Override
        public Optional<ServiceWorkflowBinding> findByServiceId(UUID serviceId) {
            return rows.stream().filter(b -> b.getServiceId().equals(serviceId)).findFirst();
        }

        @Override
        public Optional<ServiceWorkflowBinding> findByServiceCategory(String serviceCategory) {
            return rows.stream().filter(b -> b.getServiceCategory().equals(serviceCategory)).findFirst();
        }

        @Override
        public List<ServiceWorkflowBinding> findAll() {
            return List.copyOf(rows);
        }

        @Override
        public void deleteById(UUID id) {
            rows.removeIf(b -> b.getId().equals(id));
        }
    }
}
