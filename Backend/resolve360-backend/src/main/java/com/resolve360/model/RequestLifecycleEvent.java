package com.resolve360.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Append-only lifecycle event audit trail preserving historical resolution, reopen, and close cycles.
 */
@Entity
@Table(name = "request_lifecycle_events")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RequestLifecycleEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id", nullable = false)
    private SupportRequest supportRequest;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 32)
    private EventType eventType;

    @Column(name = "from_status", length = 32)
    private String fromStatus;

    @Column(name = "to_status", nullable = false, length = 32)
    private String toStatus;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "cycle_number", nullable = false)
    private Integer cycleNumber = 1;

    @Column(name = "occurred_at", nullable = false)
    private LocalDateTime occurredAt;

    @Column(name = "sla_met")
    private Boolean slaMet;

    public enum EventType {
        RESOLVED,
        REOPENED,
        CLOSED
    }
}
