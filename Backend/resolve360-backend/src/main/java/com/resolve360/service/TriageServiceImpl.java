package com.resolve360.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class TriageServiceImpl implements TriageService {

    @Autowired
    private AIService aiService;

    @Override
    public Map<String, Object> triageRequest(String requestText) {
        return aiService.triageRequest(requestText, null, null);
    }
}
