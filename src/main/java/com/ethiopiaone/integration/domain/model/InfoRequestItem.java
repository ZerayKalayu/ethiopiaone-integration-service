package com.ethiopiaone.integration.domain.model;

import java.math.BigDecimal;
import java.util.UUID;

public record InfoRequestItem(
        UUID id,
        UUID infoRequestId,
        Kind kind,
        String label,
        String documentTypeCode,
        BigDecimal amount,
        String currency,
        boolean required,
        boolean fulfilled
) {
    public enum Kind {
        DOCUMENT,
        PAYMENT,
        FIELD_CORRECTION
    }
}
