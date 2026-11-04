package com.ethiopiaone.integration.application.service;

import com.ethiopiaone.integration.domain.model.*;
import com.ethiopiaone.integration.domain.port.ApplicationCommentRepositoryPort;
import com.ethiopiaone.integration.domain.port.InfoRequestRepositoryPort;
import com.ethiopiaone.integration.infrastructure.web.dto.feedback.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ApplicationFeedbackService {
    private final ApplicationCommentRepositoryPort commentRepo;
    private final InfoRequestRepositoryPort infoRequestRepo;
    private final CitizenApplicationService citizenApplicationService;

    @Transactional
    public ApplicationCommentDto addComment(UUID applicationId, AddCommentRequest request, Authentication auth) {
        String username = auth == null ? "system" : auth.getName();
        String role = auth != null && auth.getAuthorities() != null && !auth.getAuthorities().isEmpty()
                ? auth.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "")
                : "OFFICER";
        ApplicationComment comment = new ApplicationComment(
                UUID.randomUUID(),
                applicationId,
                null,
                username,
                role,
                request.visibility == null ? ApplicationComment.Visibility.INTERNAL : request.visibility,
                request.type == null ? ApplicationComment.Type.COMMENT : request.type,
                request.body,
                LocalDateTime.now()
        );
        ApplicationComment saved = commentRepo.save(comment);
        return toDto(saved);
    }

    @Transactional
    public InfoRequestDto createInfoRequest(UUID applicationId, CreateInfoRequest request, UUID taskId, Authentication auth) {
        String username = auth == null ? "system" : auth.getName();
        InfoRequest infoRequest = new InfoRequest(
                UUID.randomUUID(),
                applicationId,
                taskId,
                username,
                InfoRequest.Status.OPEN,
                request.dueDate,
                LocalDateTime.now(),
                null
        );
        InfoRequest saved = infoRequestRepo.save(infoRequest);
        List<InfoRequestItemDto> itemDtos = new ArrayList<>();
        if (request.items != null) {
            for (InfoRequestItemRequest ir : request.items) {
                InfoRequestItem item = new InfoRequestItem(
                        UUID.randomUUID(),
                        saved.id(),
                        ir.kind == null ? InfoRequestItem.Kind.DOCUMENT : ir.kind,
                        ir.label,
                        ir.documentTypeCode,
                        ir.amount,
                        ir.currency == null ? "ETB" : ir.currency,
                        ir.required == null ? Boolean.TRUE : ir.required,
                        false
                );
                InfoRequestItem savedItem = infoRequestRepo.saveItem(item);
                InfoRequestItemDto dto = new InfoRequestItemDto();
                dto.id = savedItem.id();
                dto.infoRequestId = savedItem.infoRequestId();
                dto.kind = savedItem.kind();
                dto.label = savedItem.label();
                dto.documentTypeCode = savedItem.documentTypeCode();
                dto.amount = savedItem.amount();
                dto.currency = savedItem.currency();
                dto.required = savedItem.required();
                dto.fulfilled = savedItem.fulfilled();
                itemDtos.add(dto);
            }
        }
        // Add INFO_REQUEST comment visible to citizen
        ApplicationComment comment = new ApplicationComment(
                UUID.randomUUID(),
                applicationId,
                taskId,
                username,
                auth != null && auth.getAuthorities() != null && !auth.getAuthorities().isEmpty()
                        ? auth.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "")
                        : "OFFICER",
                ApplicationComment.Visibility.CITIZEN_VISIBLE,
                ApplicationComment.Type.INFO_REQUEST,
                "Information/request for correction/payment requested.",
                LocalDateTime.now()
        );
        commentRepo.save(comment);

        InfoRequestDto dto = new InfoRequestDto();
        dto.id = saved.id();
        dto.applicationId = saved.applicationId();
        dto.taskId = saved.taskId();
        dto.requestedBy = saved.requestedBy();
        dto.status = saved.status();
        dto.dueDate = saved.dueDate();
        dto.createdAt = saved.createdAt();
        dto.fulfilledAt = saved.fulfilledAt();
        dto.items = itemDtos;
        return dto;
    }

    public List<ApplicationCommentDto> listComments(UUID applicationId, boolean citizenView) {
        List<ApplicationComment> comments = citizenView
                ? commentRepo.findByApplicationIdVisibleToCitizen(applicationId)
                : commentRepo.findByApplicationId(applicationId);
        return comments.stream().map(this::toDto).collect(Collectors.toList());
    }

    public List<InfoRequestDto> listInfoRequests(UUID applicationId) {
        List<InfoRequest> requests = infoRequestRepo.findByApplicationId(applicationId);
        List<InfoRequestDto> result = new ArrayList<>();
        for (InfoRequest r : requests) {
            InfoRequestDto dto = new InfoRequestDto();
            dto.id = r.id();
            dto.applicationId = r.applicationId();
            dto.taskId = r.taskId();
            dto.requestedBy = r.requestedBy();
            dto.status = r.status();
            dto.dueDate = r.dueDate();
            dto.createdAt = r.createdAt();
            dto.fulfilledAt = r.fulfilledAt();
            List<InfoRequestItemDto> items = infoRequestRepo.findItemsByRequestId(r.id()).stream().map(i -> {
                InfoRequestItemDto d = new InfoRequestItemDto();
                d.id = i.id();
                d.infoRequestId = i.infoRequestId();
                d.kind = i.kind();
                d.label = i.label();
                d.documentTypeCode = i.documentTypeCode();
                d.amount = i.amount();
                d.currency = i.currency();
                d.required = i.required();
                d.fulfilled = i.fulfilled();
                return d;
            }).collect(Collectors.toList());
            dto.items = items;
            result.add(dto);
        }
        return result;
    }

    @Transactional
    public InfoRequestItemDto respondItem(UUID applicationId, UUID requestId, UUID itemId, RespondInfoItemRequest request) {
        if (request.submissionFileIds != null) {
            for (UUID fid : request.submissionFileIds) {
                infoRequestRepo.linkFile(itemId, fid);
            }
        }
        // check if all required fulfilled
        if (infoRequestRepo.allRequiredItemsFulfilled(requestId)) {
            infoRequestRepo.markFulfilled(requestId);
        }
        // post citizen response comment
        ApplicationComment comment = new ApplicationComment(
                UUID.randomUUID(),
                applicationId,
                null,
                "citizen",
                "CITIZEN",
                ApplicationComment.Visibility.CITIZEN_VISIBLE,
                ApplicationComment.Type.CITIZEN_RESPONSE,
                "Citizen uploaded/updated requested items.",
                LocalDateTime.now()
        );
        commentRepo.save(comment);
        InfoRequestItemDto dto = new InfoRequestItemDto();
        dto.id = itemId;
        dto.infoRequestId = requestId;
        return dto;
    }

    private ApplicationCommentDto toDto(ApplicationComment c) {
        ApplicationCommentDto dto = new ApplicationCommentDto();
        dto.id = c.id();
        dto.applicationId = c.applicationId();
        dto.taskId = c.taskId();
        dto.authorId = c.authorId();
        dto.authorRole = c.authorRole();
        dto.visibility = c.visibility();
        dto.type = c.type();
        dto.body = c.body();
        dto.createdAt = c.createdAt();
        return dto;
    }
}
