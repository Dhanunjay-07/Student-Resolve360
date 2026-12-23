package com.resolve360.dto;

import com.resolve360.model.RequestAttachment;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RequestAttachmentDTO {

    private Long id;
    private String name;
    private String fileName;
    private String contentType;
    private Long sizeBytes;
    private String size;
    private LocalDateTime createdAt;

    public static RequestAttachmentDTO from(RequestAttachment att) {
        return new RequestAttachmentDTO(
                att.getId(),
                att.getFileName(),
                att.getFileName(),
                att.getContentType(),
                att.getSizeBytes(),
                att.getSizeLabel(),
                att.getCreatedAt()
        );
    }
}
