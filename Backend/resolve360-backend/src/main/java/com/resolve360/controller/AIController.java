package com.resolve360.controller;

import com.resolve360.service.AIService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AIController {

    private final AIService aiService;

    public AIController(AIService aiService) {
        this.aiService = aiService;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> checkHealth() {
        return ResponseEntity.ok(aiService.checkHealth());
    }

    @PostMapping("/analyze")
    public ResponseEntity<Map<String, Object>> analyzeRequest(@RequestBody RequestText request) {
        return ResponseEntity.ok(aiService.analyzeRequest(
                request.requestText(),
                request.title(),
                request.departments()
        ));
    }

    @PostMapping("/triage")
    public ResponseEntity<Map<String, Object>> triageRequest(@RequestBody RequestText request) {
        return ResponseEntity.ok(aiService.triageRequest(
                request.requestText(),
                request.title(),
                request.departments()
        ));
    }

    @PostMapping("/risk-analysis")
    public ResponseEntity<Map<String, Object>> analyzeRisk(@RequestBody RiskRequest request) {
        return ResponseEntity.ok(aiService.analyzeRisk(
                request.requestText(),
                request.title(),
                request.category(),
                request.priority()
        ));
    }

    public record RequestText(String requestText, String title, List<String> departments) {
    }

    public record RiskRequest(String requestText, String title, String category, String priority) {
    }
}
