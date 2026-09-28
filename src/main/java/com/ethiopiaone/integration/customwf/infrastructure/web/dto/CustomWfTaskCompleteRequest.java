package com.ethiopiaone.integration.customwf.infrastructure.web.dto;

import java.util.Map;

/**
 * Completes a custom-engine user task, optionally writing process variables
 * (e.g. {@code docValid}, {@code paymentValid}, {@code approved},
 * {@code rejectPermanently}, {@code returnTo}) that drive the gateway routing.
 * variables may be null/empty → no variable writes.
 */
public record CustomWfTaskCompleteRequest(Map<String, Object> variables) {
}
