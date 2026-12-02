package com.mendel.challenge.controller;

import com.mendel.challenge.controller.dto.StatusResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    @GetMapping("/health")
    public StatusResponse health() {
        return StatusResponse.ok();
    }
}
