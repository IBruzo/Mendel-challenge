package com.mendel.challenge.controller.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record TransactionRequest(
        @Schema(description = "Transaction monetary amount", example = "5000")
        @NotNull(message = "amount is required")
        BigDecimal amount,
        @Schema(description = "Transaction category/type", example = "cars")
        @NotBlank(message = "type must not be blank")
        String type,
        @Schema(description = "Optional parent transaction ID", example = "10", nullable = true)
        @JsonProperty("parent_id")
        Long parentId
) {
}
