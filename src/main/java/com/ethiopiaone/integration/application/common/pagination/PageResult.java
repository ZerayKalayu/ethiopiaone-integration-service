package com.ethiopiaone.integration.application.common.pagination;

import java.util.List;

public record PageResult<T>(

        List<T> content,

        int page,

        int size,

        long totalElements,

        int totalPages,

        boolean first,

        boolean last

) {}