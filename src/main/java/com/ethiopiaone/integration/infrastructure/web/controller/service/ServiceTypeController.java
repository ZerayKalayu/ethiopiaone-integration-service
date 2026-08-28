package com.ethiopiaone.integration.infrastructure.web.controller.service;

import com.ethiopiaone.integration.application.service.ServiceTypeReferenceService;
import com.ethiopiaone.integration.infrastructure.web.dto.service.ServiceTypeGroupResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.service.ServiceTypeReferenceResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Catalogue of service types (the sub-product under a service category),
 * e.g. NEW / RENEWAL / LOST under Immigration. Used by the frontend to
 * populate the service-type picker on the application submit form.
 */
@RestController
@RequestMapping("/api/v1/service-types")
@RequiredArgsConstructor
public class ServiceTypeController {

    private final ServiceTypeReferenceService serviceTypeService;

    @GetMapping
    public ResponseEntity<List<ServiceTypeGroupResponse>> listGrouped() {
        return ResponseEntity.ok(serviceTypeService.listGrouped());
    }

    @GetMapping("/by-category")
    public ResponseEntity<List<ServiceTypeReferenceResponse>> listByCategory(
            @RequestParam String serviceCategory
    ) {
        return ResponseEntity.ok(serviceTypeService.listByCategory(serviceCategory));
    }
}
