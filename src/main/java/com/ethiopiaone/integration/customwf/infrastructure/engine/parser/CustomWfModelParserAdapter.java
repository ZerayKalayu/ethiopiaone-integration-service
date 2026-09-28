package com.ethiopiaone.integration.customwf.infrastructure.engine.parser;

import com.ethiopiaone.integration.customwf.application.port.out.CustomWfModelParser;
import com.ethiopiaone.integration.customwf.domain.model.CustomWfProcessModel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Adapter exposing {@link BpmnXmlParser} through the application-layer port.
 */
@Component
@RequiredArgsConstructor
public class CustomWfModelParserAdapter implements CustomWfModelParser {

    private final BpmnXmlParser parser;

    @Override
    public CustomWfProcessModel parse(String definitionKey, String bpmnXml) {
        return parser.parse(definitionKey, bpmnXml);
    }
}