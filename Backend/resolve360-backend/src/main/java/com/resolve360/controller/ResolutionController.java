package com.resolve360.controller;

import com.resolve360.dto.SupportRequestResponseDTO;
import com.resolve360.model.SupportRequest;
import com.resolve360.model.User;
import com.resolve360.security.CurrentUserService;
import com.resolve360.service.ResolutionService;
import com.resolve360.service.SupportRequestMapper;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/resolutions")
public class ResolutionController {

    private final ResolutionService resolutionService;
    private final SupportRequestMapper requestMapper;
    private final CurrentUserService currentUserService;

    public ResolutionController(
            ResolutionService resolutionService,
            SupportRequestMapper requestMapper,
            CurrentUserService currentUserService
    ) {
        this.resolutionService = resolutionService;
        this.requestMapper = requestMapper;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/requests/{requestId}/resolve")
    public ResponseEntity<SupportRequestResponseDTO> resolveRequest(
            Authentication authentication,
            @PathVariable Long requestId,
            @RequestBody(required = false) ResolutionRequest request
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        String remarks = request != null ? request.remarks() : null;
        SupportRequest resolved = resolutionService.resolveRequest(requestId, remarks, actor);
        return ResponseEntity.ok(requestMapper.toDto(resolved, actor));
    }

    @PostMapping("/requests/{requestId}/reopen")
    public ResponseEntity<SupportRequestResponseDTO> reopenRequest(
            Authentication authentication,
            @PathVariable Long requestId
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        SupportRequest reopened = resolutionService.reopenRequest(requestId, actor);
        return ResponseEntity.ok(requestMapper.toDto(reopened, actor));
    }

    @PostMapping("/requests/{requestId}/close")
    public ResponseEntity<SupportRequestResponseDTO> closeRequest(
            Authentication authentication,
            @PathVariable Long requestId
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        SupportRequest closed = resolutionService.closeRequest(requestId, actor);
        return ResponseEntity.ok(requestMapper.toDto(closed, actor));
    }

    @GetMapping
    public ResponseEntity<List<SupportRequestResponseDTO>> getResolvedRequests(Authentication authentication) {
        User viewer = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.ok(
                resolutionService.getResolvedRequests(viewer).stream()
                        .map(r -> requestMapper.toDto(r, viewer))
                        .toList()
        );
    }

    public record ResolutionRequest(String remarks) {
    }
}
