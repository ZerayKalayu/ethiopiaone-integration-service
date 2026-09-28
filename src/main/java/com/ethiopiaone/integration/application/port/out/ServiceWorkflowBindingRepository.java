package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.ServiceWorkflowBinding;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ServiceWorkflowBindingRepository {

    ServiceWorkflowBinding save(ServiceWorkflowBinding binding);

    Optional<ServiceWorkflowBinding> findById(UUID id);

    Optional<ServiceWorkflowBinding> findByServiceId(UUID serviceId);

    Optional<ServiceWorkflowBinding> findByServiceCategory(String serviceCategory);

    List<ServiceWorkflowBinding> findAll();

    void deleteById(UUID id);
}
