package com.ethiopiaone.integration.infrastructure.web.controller;

import com.ethiopiaone.integration.application.service.ApplicationFeedbackService;
import com.ethiopiaone.integration.infrastructure.web.dto.feedback.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/applications/{applicationId}")
@RequiredArgsConstructor
public class ApplicationFeedbackController {
    private final ApplicationFeedbackService feedbackService;

    @PostMapping("/comments")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','REVIEWER')")
    public ResponseEntity<ApplicationCommentDto> addComment(@PathVariable UUID applicationId,
                                                            @RequestBody AddCommentRequest request,
                                                            Authentication auth) {
        return ResponseEntity.ok(feedbackService.addComment(applicationId, request, auth));
    }

    @PostMapping("/info-requests")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','REVIEWER')")
    public ResponseEntity<InfoRequestDto> createInfoRequest(@PathVariable UUID applicationId,
                                                            @RequestBody CreateInfoRequest request,
                                                            @RequestParam(value = "taskId", required = false) UUID taskId,
                                                            Authentication auth) {
        return ResponseEntity.ok(feedbackService.createInfoRequest(applicationId, request, taskId, auth));
    }

    @GetMapping("/comments")
    public ResponseEntity<List<ApplicationCommentDto>> listComments(@PathVariable UUID applicationId,
                                                                     @RequestParam(value = "citizenView", required = false, defaultValue = "false") boolean citizenView) {
        return ResponseEntity.ok(feedbackService.listComments(applicationId, citizenView));
    }

    @GetMapping("/info-requests")
    public ResponseEntity<List<InfoRequestDto>> listInfoRequests(@PathVariable UUID applicationId) {
        return ResponseEntity.ok(feedbackService.listInfoRequests(applicationId));
    }

    @PostMapping("/info-requests/{requestId}/items/{itemId}/respond")
    @PreAuthorize("hasRole('CITIZEN')")
    public ResponseEntity<InfoRequestItemDto> respondItem(@PathVariable UUID applicationId,
                                                         @PathVariable UUID requestId,
                                                         @PathVariable UUID itemId,
                                                         @RequestBody RespondInfoItemRequest request) {
        return ResponseEntity.ok(feedbackService.respondItem(applicationId, requestId, itemId, request));
    }

    @PostMapping("/resubmit")
    @PreAuthorize("hasRole('CITIZEN')")
    public ResponseEntity<CitizenResubmitResponse> resubmit(@PathVariable UUID applicationId,
                                                           @RequestBody(required = false) CitizenResubmitRequest request,
                                                           Authentication auth) {
        // minimal: will be wired to engine correlation in full flow
        CitizenResubmitResponse resp = new CitizenResubmitResponse();
        resp.status = "IN_REVIEW";
        resp.processResumed = true;
        return ResponseEntity.ok(resp);
    }
}
