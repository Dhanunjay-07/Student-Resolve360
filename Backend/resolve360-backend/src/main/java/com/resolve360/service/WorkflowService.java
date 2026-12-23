package com.resolve360.service;

import com.resolve360.model.Task;

public interface WorkflowService {

    Task startTask(Long taskId);

    Task completeTask(Long taskId);

    Task blockTask(Long taskId);

    boolean canProceed(Long taskId);
}