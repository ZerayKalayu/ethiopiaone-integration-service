// infrastructure/web/controller/ServiceApplicationController.java
package com.ethiopiaone.integration.infrastructure.web.controller;

import com.ethiopiaone.integration.application.port.out.ServiceApplicationRequestRepository;
import com.ethiopiaone.integration.application.service.ServiceApplicationValidationService;
import com.ethiopiaone.integration.domain.model.ServiceApplicationRequest;
import com.ethiopiaone.integration.infrastructure.web.dto.serviceapplication.ServiceApplicationSubmittedResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.serviceapplication.SubmitServiceApplicationRequest;
import com.ethiopiaone.integration.infrastructure.web.mapper.ServiceApplicationRequestWebMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/service-applications")
@RequiredArgsConstructor
public class ServiceApplicationController {

    private final ServiceApplicationValidationService validationService;
    private final ServiceApplicationRequestRepository repository;
    private final ServiceApplicationRequestWebMapper mapper;

    @PostMapping
    public ResponseEntity<ServiceApplicationSubmittedResponse> submit(
            @RequestBody SubmitServiceApplicationRequest request
    ) {
        ServiceApplicationRequest domain = mapper.toDomain(request);

        validationService.validate(domain); // throws → 422 via GlobalExceptionHandler

        ServiceApplicationRequest saved = repository.save(domain);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ServiceApplicationSubmittedResponse.of(
                        saved.getPaymentReference()));
    }

    @GetMapping("/search")
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('AGENCY_OFFICER')")
    public ResponseEntity<List<ServiceApplicationRequest>> search(
            @RequestParam(required = false) String nationalId,
            @RequestParam(required = false) String tinNumber,
            @RequestParam(required = false) String paymentReference
    ) {
        if (nationalId != null) {
            return ResponseEntity.ok(repository.findByNationalId(nationalId));
        }
        if (tinNumber != null) {
            return ResponseEntity.ok(repository.findByTinNumber(tinNumber));
        }
        if (paymentReference != null) {
            return ResponseEntity.ok(
                    repository.findByPaymentReference(paymentReference));
        }
        return ResponseEntity.badRequest().build();
    }
}