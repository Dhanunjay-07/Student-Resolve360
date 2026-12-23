package com.resolve360.service;

import com.resolve360.dto.SupportRequestResponseDTO;
import com.resolve360.model.RequestComment;
import com.resolve360.model.RequestHistory;
import com.resolve360.model.SupportRequest;
import com.resolve360.model.User;
import com.resolve360.repository.RequestAttachmentRepository;
import com.resolve360.repository.RequestCommentRepository;
import com.resolve360.repository.RequestHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SupportRequestMapperTest {

    @Mock
    private RequestCommentRepository commentRepository;

    @Mock
    private RequestHistoryRepository historyRepository;

    @Mock
    private RequestAttachmentRepository attachmentRepository;

    private SupportRequestMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new SupportRequestMapper(commentRepository, historyRepository, attachmentRepository);
    }

    @Test
    void hidesInternalRiskEscalationAiReasonCommentsAndHistoryFromStudent() {
        SupportRequest request = new SupportRequest();
        request.setId(42L);
        request.setTitle("Exam hall ticket blocked");
        request.setAiSummary("Student cannot download hall ticket.");
        request.setAiSuggestedDepartment("Examination Cell");
        request.setAiReason("High urgency exam conflict with internal SLA risk.");
        request.setRiskLevel("HIGH");
        request.setEscalationRequired(true);

        RequestComment publicComment = new RequestComment();
        publicComment.setId(1L);
        publicComment.setText("Public update");
        publicComment.setIsInternal(false);
        publicComment.setCreatedAt(LocalDateTime.now());

        RequestComment internalComment = new RequestComment();
        internalComment.setId(2L);
        internalComment.setText("Internal staff note");
        internalComment.setIsInternal(true);
        internalComment.setCreatedAt(LocalDateTime.now());

        RequestHistory submittedHistory = new RequestHistory();
        submittedHistory.setId(10L);
        submittedHistory.setTitle("Request Submitted");
        submittedHistory.setUpdatedAt(LocalDateTime.now());

        RequestHistory internalHistory = new RequestHistory();
        internalHistory.setId(11L);
        internalHistory.setTitle("Internal Note Added");
        internalHistory.setRemarks("Internal note");
        internalHistory.setUpdatedAt(LocalDateTime.now());

        when(commentRepository.findBySupportRequestIdOrderByCreatedAtAsc(42L))
                .thenReturn(List.of(publicComment, internalComment));
        when(historyRepository.findBySupportRequestIdOrderByUpdatedAtAsc(42L))
                .thenReturn(List.of(submittedHistory, internalHistory));
        when(attachmentRepository.findBySupportRequestIdOrderByCreatedAtAsc(42L))
                .thenReturn(List.of());

        User student = new User();
        student.setId(100L);
        student.setRole(User.Role.STUDENT);

        SupportRequestResponseDTO studentDto = mapper.toDto(request, student);
        assertEquals("Student cannot download hall ticket.", studentDto.getAiSummary());
        assertEquals("Examination Cell", studentDto.getAiSuggestedDepartment());
        assertNull(studentDto.getRiskLevel());
        assertNull(studentDto.getEscalationRequired());
        assertNull(studentDto.getAiReason());
        assertEquals(1, studentDto.getComments().size());
        assertEquals("Public update", studentDto.getComments().get(0).getText());
        assertEquals(1, studentDto.getHistory().size());
        assertEquals("Request Submitted", studentDto.getHistory().get(0).getTitle());

        User staff = new User();
        staff.setId(200L);
        staff.setRole(User.Role.STAFF);

        SupportRequestResponseDTO staffDto = mapper.toDto(request, staff);
        assertEquals("HIGH", staffDto.getRiskLevel());
        assertTrue(Boolean.TRUE.equals(staffDto.getEscalationRequired()));
        assertEquals("High urgency exam conflict with internal SLA risk.", staffDto.getAiReason());
        assertEquals(2, staffDto.getComments().size());
        assertEquals(2, staffDto.getHistory().size());

        User admin = new User();
        admin.setId(300L);
        admin.setRole(User.Role.ADMIN);

        SupportRequestResponseDTO adminDto = mapper.toDto(request, admin);
        assertEquals("HIGH", adminDto.getRiskLevel());
        assertTrue(Boolean.TRUE.equals(adminDto.getEscalationRequired()));
        assertEquals("High urgency exam conflict with internal SLA risk.", adminDto.getAiReason());
    }
}
