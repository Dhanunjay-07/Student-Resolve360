package com.resolve360.controller;

import com.resolve360.dto.RequestAttachmentDTO;
import com.resolve360.dto.RequestCommentCreateDTO;
import com.resolve360.dto.RequestCommentDTO;
import com.resolve360.dto.RequestHistoryDTO;
import com.resolve360.dto.RequestPriorityUpdateDTO;
import com.resolve360.dto.RequestStatusUpdateDTO;
import com.resolve360.dto.SupportRequestDTO;
import com.resolve360.dto.SupportRequestResponseDTO;
import com.resolve360.model.User;
import com.resolve360.security.CurrentUserService;
import com.resolve360.service.RequestService;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/requests")
public class RequestController {

    private final RequestService requestService;
    private final CurrentUserService currentUserService;

    public RequestController(
            RequestService requestService,
            CurrentUserService currentUserService
    ) {
        this.requestService = requestService;
        this.currentUserService = currentUserService;
    }

    @PostMapping
    public ResponseEntity<SupportRequestResponseDTO> createRequest(
            Authentication authentication,
            @RequestBody SupportRequestDTO request
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        if (actor.getRole() == User.Role.STAFF) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Staff members cannot submit student requests");
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(requestService.createFromDto(request, actor));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SupportRequestResponseDTO> getRequestById(
            Authentication authentication,
            @PathVariable Long id
    ) {
        User viewer = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.ok(requestService.getVisibleRequestById(id, viewer));
    }

    @GetMapping
    public ResponseEntity<List<SupportRequestResponseDTO>> getAllRequests(Authentication authentication) {
        User viewer = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.ok(requestService.getVisibleRequests(viewer));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SupportRequestResponseDTO> updateRequest(
            Authentication authentication,
            @PathVariable Long id,
            @RequestBody SupportRequestDTO request
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.ok(requestService.updateFromDto(id, request, actor));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<SupportRequestResponseDTO> updateStatus(
            Authentication authentication,
            @PathVariable Long id,
            @RequestBody RequestStatusUpdateDTO dto
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.ok(requestService.updateStatus(id, dto, actor));
    }

    @PatchMapping("/{id}/priority")
    public ResponseEntity<SupportRequestResponseDTO> updatePriority(
            Authentication authentication,
            @PathVariable Long id,
            @RequestBody RequestPriorityUpdateDTO dto
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.ok(requestService.updatePriority(id, dto.getPriority(), actor));
    }

    @PostMapping("/{id}/comments")
    public ResponseEntity<RequestCommentDTO> addComment(
            Authentication authentication,
            @PathVariable Long id,
            @RequestBody RequestCommentCreateDTO dto
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.status(HttpStatus.CREATED).body(requestService.addComment(id, dto, actor));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<RequestHistoryDTO>> getHistory(
            Authentication authentication,
            @PathVariable Long id
    ) {
        User viewer = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.ok(requestService.getHistory(id, viewer));
    }

    @PostMapping(value = "/{id}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<RequestAttachmentDTO> uploadAttachment(
            Authentication authentication,
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.status(HttpStatus.CREATED).body(requestService.addAttachment(id, file, actor));
    }

    private static final Set<String> SAFE_DOWNLOAD_CONTENT_TYPES = Set.of(
            "application/pdf",
            "image/png",
            "image/jpeg",
            "image/webp",
            "image/gif",
            "text/plain",
            "text/csv",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    );

    @GetMapping("/{id}/attachments/{attachmentId}")
    public ResponseEntity<Resource> downloadAttachment(
            Authentication authentication,
            @PathVariable Long id,
            @PathVariable Long attachmentId
    ) {
        User viewer = currentUserService.requireCurrentUser(authentication);
        RequestService.AttachmentDownload download = requestService.loadAttachment(id, attachmentId, viewer);
        String rawType = download.metadata().getContentType();
        String safeType = (rawType != null && SAFE_DOWNLOAD_CONTENT_TYPES.contains(rawType.toLowerCase()))
                ? rawType.toLowerCase()
                : MediaType.APPLICATION_OCTET_STREAM_VALUE;

        String rawName = download.metadata().getFileName() != null
                ? download.metadata().getFileName()
                : "attachment";
        String safeFileName = rawName.replaceAll("[^A-Za-z0-9._-]", "_");
        if (safeFileName.isBlank()) {
            safeFileName = "attachment";
        }
        String contentDisposition = ContentDisposition.attachment()
                .filename(safeFileName, StandardCharsets.UTF_8)
                .build()
                .toString();

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(safeType))
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition)
                .body(download.resource());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteRequest(
            Authentication authentication,
            @PathVariable Long id
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        if (actor.getRole() != User.Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only administrators can delete requests");
        }
        requestService.deleteRequest(id);
        return ResponseEntity.noContent().build();
    }
}
