// infrastructure/web/controller/CitizenApplicationController.java
package com.ethiopiaone.integration.infrastructure.web.controller;

import com.ethiopiaone.integration.application.common.pagination.PageRequest;
import com.ethiopiaone.integration.application.common.pagination.PageResult;
import com.ethiopiaone.integration.application.port.out.CitizenApplicationRepository;
import com.ethiopiaone.integration.application.service.ApplicationCallbackService;
import com.ethiopiaone.integration.application.service.CitizenApplicationAccessGuard;
import com.ethiopiaone.integration.application.service.CitizenApplicationService;
import com.ethiopiaone.integration.application.service.CitizenApplicationValidationService;
import com.ethiopiaone.integration.application.service.ManageDocumentService;
import com.ethiopiaone.integration.domain.enums.ApplicationStatus;
import com.ethiopiaone.integration.domain.exception.ServiceRequestNotFoundException;
import com.ethiopiaone.integration.domain.model.ApplicantInfo;
import com.ethiopiaone.integration.domain.model.CitizenApplication;
import com.ethiopiaone.integration.domain.model.UploadedDocument;
import com.ethiopiaone.integration.domain.model.UploadedDocumentRef;
import com.ethiopiaone.integration.infrastructure.storage.MinioStorageService;
import com.ethiopiaone.integration.infrastructure.web.dto.citizenapp.*;
import com.ethiopiaone.integration.infrastructure.web.mapper.CitizenApplicationWebMapper;

import com.ethiopiaone.integration.application.service.workflow.WorkflowTransitionService;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.AllowedTransition;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowStateResponse;
import com.ethiopiaone.integration.infrastructure.web.dto.workflow.WorkflowTransitionRequest;
import com.ethiopiaone.integration.domain.enums.WorkflowStep;
import com.ethiopiaone.integration.domain.enums.WorkflowOutcome;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/citizen-applications")
@RequiredArgsConstructor
public class CitizenApplicationController {

    private final CitizenApplicationValidationService validationService;
    private final CitizenApplicationService citizenApplicationService;
    private final ApplicationCallbackService callbackService;
    private final MinioStorageService minioService;
    private final ManageDocumentService manageDocumentService;
    private final WorkflowTransitionService workflowTransitionService;
    private final CitizenApplicationRepository repository;
    private final CitizenApplicationWebMapper mapper;
    private final CitizenApplicationAccessGuard accessGuard;


    private static final String LOCAL_CALLBACK_URL =
            "http://192.168.137.27:9090/api/v1/webhooks/application-status";
    private static final UUID APPLICATION_ID =
            UUID.fromString("c97c0a9a-94a7-4393-9007-a51693a27253");
    private static final String CALLBACK_URL =
            "http://192.168.0.156/api/v1/webhooks/application-status";


    @PostMapping("/test-connection")
    public ResponseEntity<Map<String, Object>> testConnection(
            @RequestHeader Map<String, String> headers,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {

        log.info(
                "Connection test: IP={} Content-Type={} Body={}",
                request.getRemoteAddr(),
                request.getContentType(),
                body != null
        );

        return ResponseEntity.ok(
                Map.of(
                        "applicationStatus", "connected",
                        "service", "Integration Service",
                        "message","Integration Service is ready to receive Citizen Application requests",
                        "timestamp", Instant.now().toString()
                )
        );
    }

    /*@PostMapping("/upload")
    public ResponseEntity<ApplicationResponse> uploadDocument(
            @RequestBody ApplicationRequest request,
            @RequestParam("file") MultipartFile file) {*/
    /*@PostMapping(
            value = "/upload",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<ApplicationResponse> uploadDocument(
            @RequestPart("request") ApplicationRequest request,
            @RequestPart("file") MultipartFile file) {


        // Log incoming payload
        log.info(
                "CIVIL DOCUMENT RECEIVED appId={} fields={}",
                request.applicationNumber(),
                request
        );


        // Upload document to MinIO
        String objectName =
                minioService.uploadMultipartFile(
                        request.applicationNumber().toString(),
                        file
                );


        // Generate download URL
        String downloadUrl =
                minioService.generateDownloadUrl(objectName);


        // Replace/update document metadata
        List<DocumentRef> documents =
                List.of(
                        new DocumentRef(
                                UUID.randomUUID().toString(),
                                file.getOriginalFilename(),
                                file.getContentType(),
                                downloadUrl
                        )
                );


        ApplicationRequest updatedRequest =
                new ApplicationRequest(
                        request.applicationNumber(),
                        request.applicationNumber(),
                        request.citizenId(),
                        request.serviceId(),
                        request.serviceName(),
                        request.serviceCategory(),
                        request.submittedAt(),
                        request.callbackUrl(),
                        request.applicant(),
                        request.formData(),
                        documents
                );


        // Map to domain
        CitizenApplication domain =
                mapper.toDomain(updatedRequest);


        // Validate
        //validationService.validate(domain);


        // Save
        CitizenApplication saved =
                repository.save(domain);


        // Build response
        ApplicationResponse response =
                new ApplicationResponse(
                        Instant.now().toString(),
                        saved.getApplicationStatus(),
                        request.applicationNumber(),
                        "Document uploaded successfully",
                        "REF-" + System.currentTimeMillis()
                );


        return ResponseEntity.ok(response);
    }*/
    @PostMapping(
            value = "/upload",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<ApplicationResponse> uploadDocument(
            @RequestPart("request") ApplicationRequest request,
            @RequestPart("file") MultipartFile file) {

        log.info(
                "CIVIL DOCUMENT RECEIVED appId={} fields={}",
                request.applicationId(),
                request
        );

        UUID applicationId = request.applicationId();

        manageDocumentService.uploadDocument(file, applicationId);

        CitizenApplication application =
                repository.findByApplicationId(applicationId)
                        .orElseThrow();

        ApplicationResponse response =
                new ApplicationResponse(
                        Instant.now().toString(),
                        application.getApplicationStatus(),
                        application.getApplicationId(),
                        "Document uploaded successfully",
                        application.getApplicationNumber()
                );

        return ResponseEntity.ok(response);
    }

    // ── Presigned upload URL for citizen portal filepicker ───────────────────

    /**
     * Generates a presigned PUT URL for direct browser-to-MinIO upload.
     * The citizen portal calls this before each filepicker upload,
     * then uploads directly to MinIO and stores the reference in form data.
     */
    @PostMapping("/upload-url")
    public ResponseEntity<PresignedUploadResponse> generatePresignedUploadUrl(
            @RequestBody PresignedUploadRequest request
    ) {
        var presigned = minioService.generatePresignedUploadUrl(
                request.applicationId(),
                request.fileName(),
                request.contentType(),
                15
        );

        return ResponseEntity.ok(new PresignedUploadResponse(
                presigned.uploadUrl(),
                presigned.objectName(),
                presigned.bucket(),
                presigned.endpoint(),
                presigned.downloadUrl()
        ));
    }

    public record PresignedUploadRequest(
            String applicationId,
            String fileName,
            String contentType
    ) {}

    public record PresignedUploadResponse(
            String uploadUrl,
            String objectName,
            String bucket,
            String endpoint,
            String downloadUrl
    ) {}

    @GetMapping("/documents/{applicationId}")
    public UploadedDocument getFirstDocument(
            @PathVariable UUID applicationId
    ) {

        assertDocumentOwner(applicationId);

        List<UploadedDocument> docs =
                manageDocumentService.getByApplication(applicationId);

        return docs.isEmpty() ? null : docs.getFirst();
    }

    @GetMapping("/{applicationId}/documents")
    public List<UploadedDocument> listDocuments(
            @PathVariable UUID applicationId
    ) {

        assertDocumentOwner(applicationId);

        return manageDocumentService.getByApplication(applicationId);
    }

    @GetMapping("/{applicationId}/download")
    public ResponseEntity<InputStreamResource> download(
            @PathVariable UUID applicationId
    ) {

        assertDocumentOwner(applicationId);

        List<UploadedDocument> docs =
                manageDocumentService.getByApplication(applicationId);

        if (docs.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        UploadedDocument document = docs.getFirst();

        InputStreamResource resource =
                new InputStreamResource(
                        manageDocumentService.download(document.id())
                );

        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\""
                                + document.originalFilename() + "\""
                )
                .contentType(
                        MediaType.parseMediaType(
                                document.contentType()
                        )
                )
                .contentLength(document.size())
                .body(resource);
    }

    @DeleteMapping("/{applicationId}/documents/{documentId}")
    public ResponseEntity<Void> deleteDocument(
            @PathVariable UUID applicationId,
            @PathVariable UUID documentId
    ) {

        manageDocumentService.delete(documentId);

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/applications")
    public ResponseEntity<ApplicationResponse> receiveApplication(@RequestBody ApplicationRequest request) {
        // Log incoming payload
        log.info("CIVIL RECEIVED appId={} fields={}", request.applicationId(), request);


        // Map to domain
        CitizenApplication domain = mapper.toDomain(request);
        // Validate
        //validationService.validate(domain);

        // Save
        CitizenApplication saved = repository.save(domain);

        // Build response
        ApplicationResponse response = new ApplicationResponse(
                Instant.now().toString(),
                saved.getApplicationStatus(),//"APPROVED",
                request.applicationId(),
                "Application approved successfully",
                "REF-" + System.currentTimeMillis()
        );

        return ResponseEntity.ok(response);
    }
    // ── Submit application ─────────────────────────────────────────────────
    @PostMapping
    public ResponseEntity<ApplicationSubmittedResponse> submit(
            @RequestBody SubmitCitizenApplicationRequest request
    ) {
        log.info("Received citizen application: serviceId={} applicant={}",
                request.serviceId(),
                request.applicantInfo() != null
                        ? request.applicantInfo().fullName() : "unknown");

        CitizenApplication domain = mapper.toDomain(request);

        domain.recordSubmittedBy(accessGuard.currentUsername());

        validationService.validate(domain); // → 422 if invalid

        CitizenApplication saved = repository.save(domain);

        log.info("Application saved: applicationNumber={} applicationStatus={}",
                saved.getApplicationNumber(), saved.getApplicationStatus());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(mapper.toSubmittedResponse(saved));
    }

    // ── Poll applicationStatus by applicationNumber ────────────────────────────────────
    @GetMapping("/status/{applicationNumber}")
    public ResponseEntity<ApplicationStatusResponse> getStatus(
            @PathVariable String applicationNumber
    ) {
        log.info(">>> Controller reached. applicationNumber={}", applicationNumber);
        CitizenApplication application = repository
                .findByApplicationNumber(applicationNumber)
                .orElseThrow(() -> new ServiceRequestNotFoundException(
                        "Application not found: " + applicationNumber));

        accessGuard.assertCanRead(application);

        return ResponseEntity.ok(mapper.toStatusResponse(application));
    }

    // ── Search by email or phone ───────────────────────────────────────────
    @GetMapping("/search")
    @PreAuthorize("hasRole('AGENCY_OFFICER') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<List<ApplicationSubmittedResponse>> search(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) ApplicationStatus status
    ) {
        List<CitizenApplication> results;

        if (email != null) {
            results = repository.findByApplicantEmail(email);
        } else if (phone != null) {
            results = repository.findByApplicantPhone(phone);
        } else if (status != null) {
            results = repository.findByApplicationStatus(status);
        } else {
            return ResponseEntity.badRequest().build();
        }

        return ResponseEntity.ok(
                results.stream()
                        .map(mapper::toSubmittedResponse)
                        .toList()
        );
    }

    @GetMapping
    public ResponseEntity<PageResult<ApplicationSummaryResponse>> findAll(

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "10")
            int size
    ) {

        PageRequest pageRequest = new PageRequest(page, size);

        // Agency officers / super admins (and service API keys) see every
        // application. Every other authenticated caller is a citizen and sees
        // only the applications they submitted themselves.
        PageResult<CitizenApplication> result = accessGuard.isStaff()
                ? repository.findAll(pageRequest)
                : findOwnApplications(accessGuard.currentUsername(), pageRequest);

        PageResult<ApplicationSummaryResponse> response =
                new PageResult<>(

                        result.content()
                                .stream()
                                .map(mapper::toSummaryResponse)
                                .toList(),

                        result.page(),

                        result.size(),

                        result.totalElements(),

                        result.totalPages(),

                        result.first(),

                        result.last()

                );

        return ResponseEntity.ok(response);
    }

    /**
     * An authenticated caller without a resolvable username cannot own any
     * application, so the scoped list is empty rather than unfiltered.
     */
    private PageResult<CitizenApplication> findOwnApplications(
            String username, PageRequest pageRequest) {

        if (username == null) {
            return new PageResult<>(
                    List.of(), pageRequest.page(), pageRequest.size(), 0, 0, true, true);
        }
        return repository.findAllBySubmittedBy(username, pageRequest);
    }

    /**
     * Guards document reads that are addressed by application id. When the
     * application exists but is not readable by the caller, the shared guard
     * raises the same 404 as a missing application. An unknown application id
     * keeps the pre-existing empty/not-found behaviour.
     */
    private void assertDocumentOwner(UUID applicationId) {
        repository.findByApplicationId(applicationId)
                .ifPresent(accessGuard::assertCanRead);
    }

    @GetMapping("/application/{applicationNumber}")
    public ResponseEntity<ApplicationDetailsResponse> getApplication(

            @PathVariable String applicationNumber) {

        CitizenApplication application = repository
                .findByApplicationNumber(applicationNumber)
                .orElseThrow(() ->
                        new ServiceRequestNotFoundException(
                                "Application not found: "
                                        + applicationNumber));

        accessGuard.assertCanRead(application);

        // Merge documents from JSONB and uploaded_documents table
        List<UploadedDocument> tableDocs = manageDocumentService.getByApplication(application.getId());
        List<UploadedDocumentRef> mergedDocs = mergeDocuments(application.getUploadedDocuments(), tableDocs);

        // Create a new application with merged documents
        CitizenApplication mergedApplication = application.toBuilder()
                .uploadedDocuments(mergedDocs)
                .build();

        return ResponseEntity.ok(
                mapper.toDetailsResponse(mergedApplication)
        );
    }

    private List<UploadedDocumentRef> mergeDocuments(
            List<UploadedDocumentRef> jsonbDocs,
            List<UploadedDocument> tableDocs) {
        Map<UUID, UploadedDocumentRef> docMap = new LinkedHashMap<>();

        // Add JSONB documents first
        if (jsonbDocs != null) {
            for (UploadedDocumentRef doc : jsonbDocs) {
                docMap.put(doc.id(), doc);
            }
        }

        // Add/merge table documents (table docs take precedence for same ID)
        if (tableDocs != null) {
            for (UploadedDocument doc : tableDocs) {
                docMap.put(doc.id(), new UploadedDocumentRef(
                        doc.id() != null ? doc.id() : java.util.UUID.randomUUID(),
                        doc.originalFilename(),
                        doc.contentType(),
                        doc.size(),
                        doc.storageUrl()
                ));
            }
        }

        return new ArrayList<>(docMap.values());
    }

    @GetMapping("/application/{applicationNumber}/workflow")
    public ResponseEntity<WorkflowStateResponse> getWorkflowState(

            @PathVariable String applicationNumber

    ) {

        CitizenApplication application =
                repository.findByApplicationNumber(applicationNumber)
                        .orElseThrow(() ->
                                new ServiceRequestNotFoundException(
                                        "Application not found: "
                                                + applicationNumber
                                ));

        accessGuard.assertCanRead(application);

        List<AllowedTransition> transitions =
                workflowTransitionService.getAllowedTransitions(

                        application.getApplicationStatus(),

                        application.getCurrentWorkflowStep()

                );

        WorkflowStateResponse response =
                new WorkflowStateResponse(

                        application.getApplicationNumber(),

                        application.getApplicationStatus(),

                        application.getCurrentWorkflowStep(),

                        application.getCurrentWorkflowOutcome(),

                        transitions

                );

        return ResponseEntity.ok(response);

    }

    @PutMapping("/application/{applicationNumber}/workflow")
    public ResponseEntity<WorkflowStateResponse> transitionWorkflow(

            @PathVariable String applicationNumber,

            @RequestBody WorkflowTransitionRequest request

    ) {

        log.info(
                "Workflow transition requested. applicationNumber={}, action={}, comment={}",
                applicationNumber,
                request.action(),
                request.comment()
        );

        CitizenApplication application =
                repository.findByApplicationNumber(applicationNumber)
                        .orElseThrow(() ->
                                new ServiceRequestNotFoundException(
                                        "Application not found: "
                                                + applicationNumber
                                ));

        AllowedTransition transition =
                workflowTransitionService.getTransition(

                        application.getApplicationStatus(),

                        application.getCurrentWorkflowStep(),

                        request.action()

                );

        CitizenApplication updated =
                citizenApplicationService.changeStatus(

                        application.getId(), // application.getApplicationId()!

                        transition.nextStatus(),

                        transition.nextStep(),

                        transition.outcome(),

                        request.changedBy(),

                        request.assignedAgency(),

                        request.assignedRole(),

                        request.assignedOfficer(),

                        request.comment()

                );

        callbackService.sendCallback(

                LOCAL_CALLBACK_URL,

                updated.getApplicationId(),

                updated.getApplicationNumber(),

                updated.getApplicationStatus(),

                updated.getReviewComment()

        );

        List<AllowedTransition> nextTransitions =
                workflowTransitionService.getAllowedTransitions(

                        updated.getApplicationStatus(),

                        updated.getCurrentWorkflowStep()

                );

        WorkflowStateResponse response =
                new WorkflowStateResponse(

                        updated.getApplicationNumber(),

                        updated.getApplicationStatus(),

                        updated.getCurrentWorkflowStep(),

                        updated.getCurrentWorkflowOutcome(),

                        nextTransitions

                );

        return ResponseEntity.ok(response);

    }

    @PutMapping("/application/{applicationNumber}/status")
    public ResponseEntity<ApplicationStatusResponse> changeStatus(
            @PathVariable String applicationNumber,
            @RequestBody ApplicationStatusChangeRequest request
    ) {

        log.info(
                "Changing application applicationStatus. applicationNumber={}, applicationStatus={}, comment={}",
                applicationNumber,
                request.status(),
                request.comment()
        );

        log.info("Sending callback to URL: {}", LOCAL_CALLBACK_URL);


        CitizenApplication application = repository
                .findByApplicationNumber(applicationNumber)
                .orElseThrow(() ->
                        new ServiceRequestNotFoundException(
                                "Application not found: " + applicationNumber));


        CitizenApplication updated =
                application.updateStatus(
                        request.status(),
                        request.comment()
                );


        CitizenApplication saved =
                repository.save(updated);


        callbackService.sendCallback(
                LOCAL_CALLBACK_URL,
                saved.getApplicationId(),
                saved.getApplicationNumber(),
                saved.getApplicationStatus(),
                saved.getReviewComment()
        );


        return ResponseEntity.ok(
                mapper.toStatusResponse(saved)
        );
    }



    @PutMapping("/{applicationNumber}/approve")
    public ResponseEntity<ApplicationStatusResponse> approve(
            @PathVariable String applicationNumber,
            @RequestBody ReviewDecisionRequest request) {

        log.info(
                "Application approved. applicationNumber={},  Zeray comment={}",
                applicationNumber,
                request.comment()
        );
        log.info("Sending callback to URL: {}", LOCAL_CALLBACK_URL);


        CitizenApplication application = repository
                .findByApplicationNumber(applicationNumber)
                .orElseThrow(() ->
                        new ServiceRequestNotFoundException(
                                "Application not found: " + applicationNumber));

        // Update applicationStatus
        CitizenApplication updated =
                application.updateStatus(
                        ApplicationStatus.APPROVED,
                        request.comment());

        // Persist
        CitizenApplication saved = repository.save(updated);


        callbackService.sendCallback(
                    LOCAL_CALLBACK_URL,
                    saved.getApplicationId(),
                    saved.getApplicationNumber(),
                    saved.getApplicationStatus(),
                    saved.getReviewComment()
                );

        return ResponseEntity.ok(mapper.toStatusResponse(saved));
    }


    @PutMapping("/{applicationNumber}/reject")
    public ResponseEntity<ApplicationStatusResponse> reject(
            @PathVariable String applicationNumber,
            @RequestBody ReviewDecisionRequest request) {

        log.info(
                "Application rejected. applicationNumber={}, Zeray comment={}",
                applicationNumber,
                request.comment()
        );
        log.info("Sending callback to URL: {}", LOCAL_CALLBACK_URL);

        CitizenApplication application = repository
                .findByApplicationNumber(applicationNumber)
                .orElseThrow(() ->
                        new ServiceRequestNotFoundException(
                                "Application not found: " + applicationNumber));

        // Update applicationStatus
        CitizenApplication updated =
                application.updateStatus(
                        ApplicationStatus.REJECTED,
                        request.comment());

        // Persist
        CitizenApplication saved = repository.save(updated);

        // Notify callback consumer
        //saved.getReferenceNumber()
        callbackService.sendCallback(
                LOCAL_CALLBACK_URL,
                saved.getApplicationId(),
                saved.getApplicationNumber(),
                saved.getApplicationStatus(),
                saved.getReviewComment()
                );

        return ResponseEntity.ok(mapper.toStatusResponse(saved));
    }

    // Process instance integration endpoint
    @PostMapping("/submit")
    public ResponseEntity<ApplicationSubmittedResponse> submitCitizenApplication(
            @RequestBody SubmitCitizenApplicationRequest request
    ) {

        ApplicantInfo applicantInfo =
                new ApplicantInfo(
                        request.applicantInfo().fullName(),
                        request.applicantInfo().fatherName(),
                        request.applicantInfo().grandfatherName(),
                        request.applicantInfo().dateOfBirth(),
                        request.applicantInfo().gender(),
                        request.applicantInfo().nationality(),
                        request.applicantInfo().phoneNumber(),
                        request.applicantInfo().email(),
                        request.applicantInfo().region(),
                        request.applicantInfo().zone(),
                        request.applicantInfo().woreda(),
                        request.applicantInfo().kebele(),
                        request.applicantInfo().houseNumber()
                );

        List<UploadedDocumentRef> uploadedDocuments =
                request.uploadedDocuments()
                        .stream()
                        .map(document ->
                                new UploadedDocumentRef(
                                        document.id(),
                                        document.originalFileName(),
                                        document.contentType(),
                                        document.size(),
                                        document.storageUrl()
                                )
                        )
                        .toList();

        CitizenApplication application =
                CitizenApplication.create(
                        request.serviceId(),
                        request.serviceName(),
                        request.applicationId(),
                        request.serviceCategory(),
                        request.serviceType(),
                        applicantInfo,
                        request.serviceFormData(),
                        uploadedDocuments
                );

        application.recordSubmittedBy(accessGuard.currentUsername());

        CitizenApplication saved =
                citizenApplicationService.submit(application);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(mapper.toSubmittedResponse(saved));
    }

    @PutMapping("/{applicationId}/status")
    public ResponseEntity<ApplicationStatusUpdateResponse> updateStatus(
            @PathVariable UUID applicationId,
            @RequestBody UpdateApplicationStatusRequest request
    ) {


        CitizenApplication updated =
                citizenApplicationService.changeStatus(

                        applicationId,

                        request.status(),

                        request.workflowStep(),

                        request.outcome(),

                        request.changedBy(),

                        request.assignedAgency(),

                        request.assignedRole(),

                        request.assignedOfficer(),

                        request.remarks()
                );


        return ResponseEntity.ok(
                mapper.toStatusUpdateResponse(updated)
        );
    }
    /*@PutMapping("/{applicationNumber}/applicationStatus")
    public ResponseEntity<ApplicationStatusUpdateResponse> updateStatus(
            @PathVariable UUID applicationNumber,
            @RequestBody UpdateApplicationStatusRequest request
    ) {

        CitizenApplication updated =
                citizenApplicationService.changeStatus(
                        applicationNumber,
                        request.applicationStatus(),
                        request.changedBy(),
                        request.remarks()
                );

        return ResponseEntity.ok(
                mapper.toStatusUpdateResponse(updated)
        );
    }*/
}