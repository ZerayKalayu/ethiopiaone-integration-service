package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.DeployedWorkflowDefinition;
import com.ethiopiaone.integration.domain.model.EngineIncident;
import com.ethiopiaone.integration.domain.model.EngineProcessDefinition;
import com.ethiopiaone.integration.domain.model.EngineUserTask;
import com.ethiopiaone.integration.domain.model.StartedWorkflowInstance;

import java.util.List;
import java.util.Map;

/**
 * Outbound port to the workflow engine (Camunda Zeebe).
 */
public interface WorkflowEngine {

    DeployedWorkflowDefinition deploy(byte[] bpmnBytes, String resourceName);

    StartedWorkflowInstance startInstance(
            String bpmnProcessId,
            Map<String, Object> variables
    );

    List<EngineUserTask> findOpenUserTasks(long processInstanceKey);

    /**
     * All user tasks of an instance, regardless of state (CREATED, ASSIGNED,
     * COMPLETED, CANCELED). Used to reconcile the local mirror.
     */
    List<EngineUserTask> findAllUserTasks(long processInstanceKey);

    void assignUserTask(long userTaskKey, String assignee);

    void completeUserTask(long userTaskKey, Map<String, Object> variables);

    /**
     * Sets process-level variables on a running process instance.
     */
    void setVariables(long processInstanceKey, Map<String, Object> variables);

    /**
     * Returns active incidents for a process instance.
     */
    List<EngineIncident> getIncidents(long processInstanceKey);

    /**
     * Resolves a Camunda engine incident (e.g. after setting the missing
     * variable that caused a gateway to fail).
     */
    void resolveIncident(long incidentKey);

    /**
     * Cancels a running process instance.
     */
    void cancelInstance(long processInstanceKey);

    /**
     * Returns all variables of a process instance as a map.
     */
    Map<String, Object> getProcessInstanceVariables(long processInstanceKey);

    /**
     * Lists process definitions currently deployed to the engine (including
     * ones deployed externally by clients, not just via our own
     * {@link #deploy}). Used to capture definitions automatically.
     */
    List<EngineProcessDefinition> listDeployedProcessDefinitions();

    /**
     * Fetches the raw BPMN XML of a deployed process definition by key, so it
     * can be parsed for user-task metadata locally.
     */
    byte[] getProcessDefinitionXml(long processDefinitionKey);
}
