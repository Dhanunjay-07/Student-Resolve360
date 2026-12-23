package com.resolve360.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "request_comments")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class RequestComment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id", nullable = false)
    private SupportRequest supportRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    private String authorName;

    @Enumerated(EnumType.STRING)
    private User.Role authorRole;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String text;

    private Boolean isInternal = false;

    private LocalDateTime createdAt = LocalDateTime.now();
}
