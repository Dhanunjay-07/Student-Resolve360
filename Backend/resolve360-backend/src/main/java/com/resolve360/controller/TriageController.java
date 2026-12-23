package com.resolve360.controller;

import com.resolve360.service.TriageService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/triage")
public class TriageController {

    private final TriageService triageService;

    public TriageController(TriageService triageService) {
        this.triageService = triageService;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> triageRequest(@RequestBody RequestText request) {
        return ResponseEntity.ok(triageService.triageRequest(request.requestText()));
    }

    public record RequestText(String requestText) {
    }
}
