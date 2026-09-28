// application/port/out/RequestStatusHistoryRepository.java
package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.RequestStatusHistory;
import java.util.List;
import java.util.UUID;

public interface RequestStatusHistoryRepository {
    RequestStatusHistory save(RequestStatusHistory history);
    List<RequestStatusHistory> findByServiceRequestId(UUID serviceRequestId);
}