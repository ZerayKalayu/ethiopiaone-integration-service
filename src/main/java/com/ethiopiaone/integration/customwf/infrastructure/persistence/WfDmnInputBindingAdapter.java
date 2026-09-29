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
}
