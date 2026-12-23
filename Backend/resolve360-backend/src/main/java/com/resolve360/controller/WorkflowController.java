package com.resolve360.controller;

import com.resolve360.model.Task;
import com.resolve360.service.WorkflowService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/workflow/tasks/{taskId}")
public class WorkflowController {

    private final WorkflowService workflowService;

    public WorkflowController(WorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @PostMapping("/start")
    public ResponseEntity<Task> startTask(@PathVariable Long taskId) {
        return ResponseEntity.ok(workflowService.startTask(taskId));
    }

    @PostMapping("/complete")
    public ResponseEntity<Task> completeTask(@PathVariable Long taskId) {
        return ResponseEntity.ok(workflowService.completeTask(taskId));
    }

    @PostMapping("/block")
    public ResponseEntity<Task> blockTask(@PathVariable Long taskId) {
        return ResponseEntity.ok(workflowService.blockTask(taskId));
    }

    @GetMapping("/can-proceed")
    public ResponseEntity<Boolean> canProceed(@PathVariable Long taskId) {
        return ResponseEntity.ok(workflowService.canProceed(taskId));
    }
}
