
package com.resolve360.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "request_history")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class RequestHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "request_id", nullable = false)
    private SupportRequest supportRequest;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    private String previousStatus;

    private String newStatus;

    private String updatedBy;

    @Column(columnDefinition = "TEXT")
    private String remarks;

    private String departmentName;

    private LocalDateTime updatedAt = LocalDateTime.now();
}
