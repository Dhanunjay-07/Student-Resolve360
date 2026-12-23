package com.resolve360.service;

import java.util.List;
import java.util.Map;

public interface AIService {

    Map<String, Object> analyzeRequest(String requestText);

    Map<String, Object> analyzeRequest(String requestText, String title, List<String> departments);

    Map<String, Object> triageRequest(String requestText, String title, List<String> departments);

    Map<String, Object> analyzeRisk(String requestText, String title, String category, String priority);

    Map<String, Object> checkHealth();
}
