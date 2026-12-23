package com.resolve360.service;

import com.resolve360.model.Task;
import com.resolve360.repository.TaskRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class WorkflowServiceImpl implements WorkflowService {

    @Autowired
    private TaskRepository taskRepository;

    @Override
    public Task startTask(Long taskId) {

        Task task = getTask(taskId);

        if (!canProceed(taskId)) {
            throw new RuntimeException(
                    "Previous dependent task is not completed");
        }

        task.setStatus(Task.TaskStatus.IN_PROGRESS);

        return taskRepository.save(task);
    }

    @Override
    public Task completeTask(Long taskId) {

        Task task = getTask(taskId);

        if (task.getStatus() != Task.TaskStatus.IN_PROGRESS) {
            throw new RuntimeException(
                    "Only in-progress tasks can be completed");
        }

        task.setStatus(Task.TaskStatus.COMPLETED);
        task.setCompletedAt(LocalDateTime.now());

        return taskRepository.save(task);
    }

    @Override
    public Task blockTask(Long taskId) {

        Task task = getTask(taskId);

        task.setStatus(Task.TaskStatus.BLOCKED);

        return taskRepository.save(task);
    }

    @Override
    public boolean canProceed(Long taskId) {

        Task task = getTask(taskId);

        if (task.getDependsOnTaskId() == null) {
            return true;
        }

        Task dependentTask = getTask(task.getDependsOnTaskId());

        return dependentTask.getStatus() == Task.TaskStatus.COMPLETED;
    }

    private Task getTask(Long taskId) {

        return taskRepository.findById(taskId)
                .orElseThrow(() ->
                        new RuntimeException("Task not found"));
    }
}