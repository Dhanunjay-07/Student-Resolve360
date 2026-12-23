
package com.resolve360.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "tasks")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "request_id", nullable = false)
    private SupportRequest supportRequest;

    @ManyToOne
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    @ManyToOne
    @JoinColumn(name = "staff_id")
    private Staff staff;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    private TaskStatus status = TaskStatus.PENDING;

    private Long dependsOnTaskId;

    private LocalDateTime dueDate;

    private LocalDateTime completedAt;

    private LocalDateTime createdAt = LocalDateTime.now();

    public enum TaskStatus {
        PENDING,
        ACCEPTED,
        IN_PROGRESS,
        BLOCKED,
        COMPLETED,
        OVERDUE
    }
}
