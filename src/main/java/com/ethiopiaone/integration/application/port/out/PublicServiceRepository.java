package com.ethiopiaone.integration.application.port.out;

import com.ethiopiaone.integration.domain.model.PublicService;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PublicServiceRepository {

    PublicService save(PublicService service);

    Optional<PublicService> findById(UUID id);

    Optional<PublicService> findByBpmnProcessId(String bpmnProcessId);

    List<PublicService> findByCategoryId(UUID categoryId);

    List<PublicService> findByCategoryIdAndStatus(UUID categoryId, String status);

    List<PublicService> findAll();

    boolean existsByCode(String code);

    void deleteById(UUID id);
}
