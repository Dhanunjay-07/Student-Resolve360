
package com.resolve360.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_requests")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SupportRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private String ticketCode;

    @ManyToOne
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    private String category;

    private String urgency;

    private String priority;

    @Enumerated(EnumType.STRING)
    private Status status = Status.SUBMITTED;

    @ManyToOne
    @JoinColumn(name = "department_id")
    private Department department;

    @Column(columnDefinition = "TEXT")
    private String aiSummary;

    private String aiSuggestedDepartment;

    @Column(columnDefinition = "TEXT")
    private String aiReason;

    private String riskLevel;

    private Boolean escalationRequired;

    private String contactEmail;

    private String contactPhone;

    @Column(columnDefinition = "TEXT")
    private String resolutionNote;

    @ManyToOne
    @JoinColumn(name = "staff_id")
    private Staff staff;

    private LocalDateTime createdAt = LocalDateTime.now(java.time.ZoneOffset.UTC);

    @Column(name = "first_responded_at")
    private LocalDateTime firstRespondedAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "sla_target_hours")
    private Integer slaTargetHours;

    @Column(name = "sla_due_at")
    private LocalDateTime slaDueAt;

    private LocalDateTime updatedAt;

    public enum Status {
        SUBMITTED,
        ANALYZING,
        ASSIGNED,
        IN_PROGRESS,
        WAITING,
        RESOLVED,
        CLOSED,
        ESCALATED
    }
}
