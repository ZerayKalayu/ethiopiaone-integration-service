package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.domain.enums.PaymentStatus;
import com.ethiopiaone.integration.domain.exception.ServiceApplicationValidationException;
import com.ethiopiaone.integration.domain.model.DocumentMetadata;
import com.ethiopiaone.integration.domain.model.PersonalInfo;
import com.ethiopiaone.integration.domain.model.ServiceApplicationRequest;
import com.ethiopiaone.integration.domain.model.ServiceDetails;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ServiceApplicationValidationService {

    private static final Set<String> REQUIRED_DOCUMENT_TYPES = Set.of(
            "TIN_CERTIFICATE",
            "COMMERCIAL_REGISTRATION_CERTIFICATE",
            "COMPLETED_APPLICATION_FORM"
    );

    public void validate(ServiceApplicationRequest request) {
        List<String> violations = new ArrayList<>();

        validatePersonalInfo(request.getPersonalInfo(), violations);
        validateServiceDetails(request.getServiceDetails(), violations);
        validateAttachedDocuments(request.getAttachedDocuments(), violations);
        validatePayment(request, violations);

        if (!violations.isEmpty()) {
            throw new ServiceApplicationValidationException(violations);
        }
    }

    // =========================
    // PERSONAL INFO
    // =========================
    private void validatePersonalInfo(PersonalInfo p, List<String> violations) {
        if (p == null) {
            violations.add("personalInfo is required");
            return;
        }

        requireNonBlank(p.fullName(), "personalInfo.fullName", violations);
        requireNonBlank(p.nationalId(), "personalInfo.nationalId", violations);
        requireNonBlank(p.phoneNumber(), "personalInfo.phoneNumber", violations);
        requireNonBlank(p.email(), "personalInfo.email", violations);
        requireNonBlank(p.region(), "personalInfo.region", violations);
        requireNonBlank(p.city(), "personalInfo.city", violations);
        requireNonBlank(p.subcity(), "personalInfo.subcity", violations);
        requireNonBlank(p.tinNumber(), "personalInfo.tinNumber", violations);
    }

    // =========================
    // SERVICE DETAILS (FIXED)
    // =========================
    private void validateServiceDetails(ServiceDetails d, List<String> violations) {
        if (d == null) {
            violations.add("serviceDetails is required");
            return;
        }

        requireNonBlank(d.businessName(), "serviceDetails.businessName", violations);
        requireNonBlank(d.businessType(), "serviceDetails.businessType", violations);
        requireNonBlank(d.businessAddress(), "serviceDetails.businessAddress", violations);
        requireNonBlank(d.businessCategory(), "serviceDetails.businessCategory", violations);

        if (d.estimatedCapital() != null && d.estimatedCapital().doubleValue() <= 0) {
            violations.add("serviceDetails.estimatedCapital must be greater than 0");
        }

        if (d.numberOfEmployees() != null && d.numberOfEmployees() < 0) {
            violations.add("serviceDetails.numberOfEmployees cannot be negative");
        }
    }

    // =========================
    // DOCUMENTS
    // =========================
    private void validateAttachedDocuments(
            List<DocumentMetadata> documents,
            List<String> violations) {

        if (documents == null || documents.isEmpty()) {
            violations.add("attachedDocuments is required (must include: "
                    + REQUIRED_DOCUMENT_TYPES + ")");
            return;
        }

        Set<String> providedTypes = documents.stream()
                .map(DocumentMetadata::documentType)
                .collect(Collectors.toSet());

        for (String required : REQUIRED_DOCUMENT_TYPES) {
            if (!providedTypes.contains(required)) {
                violations.add("attachedDocuments missing required type: " + required);
            }
        }
    }

    // =========================
    // PAYMENT
    // =========================
    private void validatePayment(
            ServiceApplicationRequest request,
            List<String> violations) {

        requireNonBlank(
                request.getPaymentReference(),
                "paymentReference",
                violations
        );

        if (request.getPaymentStatus() != PaymentStatus.PAID) {
            violations.add("paymentStatus must be PAID — current value: "
                    + request.getPaymentStatus());
        }
    }

    // =========================
    // UTIL
    // =========================
    private void requireNonBlank(
            String value,
            String field,
            List<String> violations) {

        if (value == null || value.isBlank()) {
            violations.add(field + " is required");
        }
    }
}