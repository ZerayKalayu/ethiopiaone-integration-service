package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.WorkflowInstance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkflowInstanceRepository {

    WorkflowInstance save(WorkflowInstance instance);

    Optional<WorkflowInstance> findById(UUID id);

    Optional<WorkflowInstance> findByProcessInstanceKey(Long processInstanceKey);

    Optional<WorkflowInstance> findByCitizenApplicationId(UUID citizenApplicationId);

    Optional<WorkflowInstance> findByBusinessKey(String businessKey);

    List<WorkflowInstance> findAll();
}
