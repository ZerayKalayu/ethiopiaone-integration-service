package com.ethiopiaone.integration.customwf.application.port.out;

import com.ethiopiaone.integration.customwf.domain.model.CustomWfProcessModel;

/**
 * Parses BPMN XML into the custom engine's canonical process model.
 */
public interface CustomWfModelParser {

    CustomWfProcessModel parse(String definitionKey, String bpmnXml);
}