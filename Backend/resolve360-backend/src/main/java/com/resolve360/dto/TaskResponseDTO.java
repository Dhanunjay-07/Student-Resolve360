package com.resolve360.dto;

import com.resolve360.model.Task;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskResponseDTO {

    private Long id;
    private Long supportRequestId;
    private Long departmentId;
    private String departmentName;
    private Long staffId;
    private String staffName;
    private String title;
    private String description;
    private Task.TaskStatus status;
    private Long dependsOnTaskId;
    private LocalDateTime dueDate;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
}
