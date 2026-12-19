package com.feitai.crm.controller;

import java.time.OffsetDateTime;

import com.feitai.crm.model.common.HealthResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class HealthController {

    @GetMapping("/health")
    public HealthResponse health() {
        return new HealthResponse(
                "UP",
                "feitai-crm-backend",
                OffsetDateTime.now().toString());
    }
}

