package com.resolve360.dto;

import com.resolve360.model.RequestComment;
import com.resolve360.model.User;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RequestCommentDTO {

    private Long id;
    private Long authorId;
    private String authorName;
    private User.Role authorRole;
    private String text;
    private Boolean isInternal;
    private LocalDateTime createdAt;

    public static RequestCommentDTO from(RequestComment comment) {
        return new RequestCommentDTO(
                comment.getId(),
                comment.getAuthor() != null ? comment.getAuthor().getId() : null,
                comment.getAuthorName(),
                comment.getAuthorRole(),
                comment.getText(),
                Boolean.TRUE.equals(comment.getIsInternal()),
                comment.getCreatedAt()
        );
    }
}
