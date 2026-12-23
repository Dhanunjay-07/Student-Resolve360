package com.resolve360.dto;

import com.resolve360.model.Task;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskRequestDTO {

    private Long supportRequestId;
    private Long departmentId;
    private Long staffId;
    private String title;
    private String description;
    private Task.TaskStatus status;
    private Long dependsOnTaskId;
    private LocalDateTime dueDate;
}
