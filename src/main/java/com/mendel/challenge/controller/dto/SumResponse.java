package com.mendel.challenge.controller.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

public record SumResponse(
        @Schema(description = "Total transitive sum of the transaction and all linked descendants", example = "20000")
        BigDecimal sum
) {
}
