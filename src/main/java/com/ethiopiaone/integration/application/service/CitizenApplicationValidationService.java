// application/service/CitizenApplicationValidationService.java
package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.domain.exception.CitizenApplicationValidationException;
import com.ethiopiaone.integration.domain.model.ApplicantInfo;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.UploadedDocumentRef;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class CitizenApplicationValidationService {

    public void validate(CitizenApplication application) {
        List<String> violations = new ArrayList<>();

        validateServiceInfo(application, violations);
        validateApplicantInfo(application.getApplicantInfo(), violations);
        validateServiceFormData(application.getServiceFormData(), violations);
        validateUploadedDocuments(application.getUploadedDocuments(), violations);

        if (!violations.isEmpty()) {
            throw new CitizenApplicationValidationException(violations);
        }
    }

    private void validateServiceInfo(CitizenApplication app,
                                     List<String> violations) {
        if (app.getServiceId() == null) {
            violations.add("serviceId is required");
        }
        requireNonBlank(app.getServiceName(),
                "serviceName", violations);
        requireNonBlank(app.getServiceCategory(),
                "serviceCategory", violations);
    }

    private void validateApplicantInfo(ApplicantInfo a,
                                       List<String> violations) {
        if (a == null) {
            violations.add("applicantInfo is required");
            return;
        }
        requireNonBlank(a.fullName(),
                "applicantInfo.fullName", violations);
        requireNonBlank(a.phoneNumber(),
                "applicantInfo.phoneNumber", violations);
        requireNonBlank(a.email(),
                "applicantInfo.email", violations);
        requireNonBlank(a.region(),
                "applicantInfo.region", violations);
        requireNonBlank(a.woreda(),
                "applicantInfo.woreda", violations);
        requireNonBlank(a.kebele(),
                "applicantInfo.kebele", violations);
    }

    private void validateServiceFormData(Map<String, Object> formData,
                                         List<String> violations) {
        if (formData == null || formData.isEmpty()) {
            violations.add("serviceFormData is required and must not be empty");
        }
    }

    private void validateUploadedDocuments(List<UploadedDocumentRef> docs,
                                           List<String> violations) {
        if (docs == null || docs.isEmpty()) {
            violations.add("uploadedDocuments is required and must not be empty");
            return;
        }
        for (int i = 0; i < docs.size(); i++) {
            UploadedDocumentRef doc = docs.get(i);
            if (doc.originalFileName() == null || doc.originalFileName().isBlank()) {
                violations.add("uploadedDocuments[" + i + "].originalFileName is required");
            }
            if (doc.storageUrl() == null || doc.storageUrl().isBlank()) {
                violations.add("uploadedDocuments[" + i + "].storageUrl is required");
            }
        }
    }

    private void requireNonBlank(String value, String field,
                                 List<String> violations) {
        if (value == null || value.isBlank()) {
            violations.add(field + " is required");
        }
    }
}