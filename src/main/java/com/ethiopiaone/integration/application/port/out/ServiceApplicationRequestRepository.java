// application/port/out/ServiceApplicationRequestRepository.java
package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.ServiceApplicationRequest;

import java.util.List;

public interface ServiceApplicationRequestRepository {

    ServiceApplicationRequest save(ServiceApplicationRequest request);

    List<ServiceApplicationRequest> findByNationalId(String nationalId);

    List<ServiceApplicationRequest> findByTinNumber(String tinNumber);

    List<ServiceApplicationRequest> findByPaymentReference(String paymentReference);
}