package ai.saathi.portal.controller;

import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ai.saathi.portal.dto.ApiHealthResponse;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {
    private final String serviceName;

    public HealthController(@Value("${spring.application.name}") String serviceName) {
        this.serviceName = serviceName;
    }

    @GetMapping
    public ApiHealthResponse health() {
        return new ApiHealthResponse("UP", serviceName, Instant.now());
    }
}
