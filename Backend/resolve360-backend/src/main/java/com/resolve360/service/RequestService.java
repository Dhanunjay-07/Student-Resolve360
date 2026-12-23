package com.resolve360.service;

import com.resolve360.dto.RequestAttachmentDTO;
import com.resolve360.dto.RequestCommentCreateDTO;
import com.resolve360.dto.RequestCommentDTO;
import com.resolve360.dto.RequestHistoryDTO;
import com.resolve360.dto.RequestStatusUpdateDTO;
import com.resolve360.dto.SupportRequestDTO;
import com.resolve360.dto.SupportRequestResponseDTO;
import com.resolve360.model.RequestAttachment;
import com.resolve360.model.SupportRequest;
import com.resolve360.model.User;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface RequestService {

    SupportRequest createRequest(SupportRequest request);

    SupportRequestResponseDTO createFromDto(SupportRequestDTO dto, User actor);

    SupportRequest getRequestById(Long id);

    SupportRequestResponseDTO getVisibleRequestById(Long id, User viewer);

    List<SupportRequest> getAllRequests();

    List<SupportRequestResponseDTO> getVisibleRequests(User viewer);

    SupportRequest updateRequest(Long id, SupportRequest request);

    SupportRequestResponseDTO updateFromDto(Long id, SupportRequestDTO dto, User actor);

    SupportRequestResponseDTO updateStatus(Long id, RequestStatusUpdateDTO dto, User actor);

    SupportRequestResponseDTO updatePriority(Long id, String priority, User actor);

    RequestCommentDTO addComment(Long id, RequestCommentCreateDTO dto, User actor);

    List<RequestHistoryDTO> getHistory(Long id, User viewer);

    RequestAttachmentDTO addAttachment(Long id, MultipartFile file, User actor);

    AttachmentDownload loadAttachment(Long id, Long attachmentId, User viewer);

    void assertCanAccessRequest(SupportRequest request, User viewer);

    void deleteRequest(Long id);

    record AttachmentDownload(RequestAttachment metadata, Resource resource) {
    }
}
