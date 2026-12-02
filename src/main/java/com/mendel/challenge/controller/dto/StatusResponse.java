package com.mendel.challenge.controller.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record StatusResponse(
        @Schema(description = "Operation status", example = "ok")
        String status
) {

    public static StatusResponse ok() {
        return new StatusResponse("ok");
    }
}
