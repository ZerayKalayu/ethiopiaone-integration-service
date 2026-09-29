package com.ethiopiaone.integration.customwf.infrastructure.persistence;

import com.ethiopiaone.integration.customwf.application.port.out.WfDmnInputBindingRepository;
import com.ethiopiaone.integration.customwf.domain.model.WfDmnInputBinding;
import com.ethiopiaone.integration.customwf.infrastructure.persistence.repository.WfDmnInputBindingJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class WfDmnInputBindingAdapter implements WfDmnInputBindingRepository {

    private final WfDmnInputBindingJpaRepository repo;
    private final WfDmnInputBindingPersistenceMapper mapper;

    @Override
    public List<WfDmnInputBinding> findByPackage(Long packageId) {
        return repo.findByPackageIdOrderByIdAsc(packageId).stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<WfDmnInputBinding> saveAll(List<WfDmnInputBinding> bindings) {
        return repo.saveAll(bindings.stream().map(mapper::toEntity).toList())
                .stream().map(mapper::toDomain).toList();
    }

    /**
     * {@code flush()} is load-bearing, not tidiness. Hibernate flushes inserts
     * <em>before</em> deletes, so a caller that deletes and then re-saves the
     * same {@code (package_id, decision_id, input_name)} would trip
     * {@code uq_wf_dmn_input_binding} — which is exactly what a replace of a
     * binding whose source changed does. Forcing the DELETEs out here makes the
     * delete-then-insert ordering the caller's to reason about.
     */
    @Override
    public void deleteByPackage(Long packageId) {
        repo.deleteAll(repo.findByPackageIdOrderByIdAsc(packageId));
        repo.flush();
    }
}
