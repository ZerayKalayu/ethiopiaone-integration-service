package com.ethiopiaone.integration.infrastructure.web.dto.feedback;

import com.ethiopiaone.integration.domain.model.InfoRequestItem;
import java.math.BigDecimal;

public class InfoRequestItemRequest {
    public InfoRequestItem.Kind kind;
    public String label;
    public String documentTypeCode;
    public BigDecimal amount;
    public String currency;
    public Boolean required;
}
