package com.mendel.challenge.controller;

import com.mendel.challenge.controller.dto.StatusResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Health", description = "Lightweight application health check")
public class HealthController {

    @GetMapping("/health")
    @Operation(
            summary = "Check application status",
            description = "Minimal application health check. Use /actuator/health/liveness and /actuator/health/readiness for container probes."
    )
    @ApiResponse(responseCode = "200", description = "Service is healthy")
    public StatusResponse health() {
        return StatusResponse.ok();
    }
}
