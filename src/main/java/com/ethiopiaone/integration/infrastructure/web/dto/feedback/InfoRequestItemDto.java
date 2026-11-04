package com.ethiopiaone.integration.infrastructure.web.dto.feedback;

import com.ethiopiaone.integration.domain.model.InfoRequestItem;
import java.math.BigDecimal;
import java.util.UUID;

public class InfoRequestItemDto {
    public UUID id;
    public UUID infoRequestId;
    public InfoRequestItem.Kind kind;
    public String label;
    public String documentTypeCode;
    public BigDecimal amount;
    public String currency;
    public boolean required;
    public boolean fulfilled;
}
