package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.PublicServiceType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PublicServiceTypeRepository {

    PublicServiceType save(PublicServiceType type);

    Optional<PublicServiceType> findById(UUID id);

    Optional<PublicServiceType> findByServiceIdAndTypeCode(UUID serviceId, String typeCode);

    List<PublicServiceType> findByServiceId(UUID serviceId);

    List<PublicServiceType> findAll();

    void deleteById(UUID id);
}
