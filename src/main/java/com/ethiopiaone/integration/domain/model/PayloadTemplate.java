package com.ethiopiaone.integration.domain.model;

import java.util.List;

public record PayloadTemplate(
        List<PayloadField> fields
) {}
