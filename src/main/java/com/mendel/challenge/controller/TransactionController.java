package com.mendel.challenge.controller;

import com.mendel.challenge.controller.dto.StatusResponse;
import com.mendel.challenge.controller.dto.TransactionRequest;
import com.mendel.challenge.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/transactions")
@Tag(name = "Transactions", description = "Store and query in-memory transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PutMapping("/{transactionId}")
    @Operation(summary = "Create or update a transaction", description = "Stores a transaction by ID (upsert). Supports out-of-order parent references and rejects cycles.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Transaction stored successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid payload or cyclic parent reference")
    })
    public StatusResponse putTransaction(
            @PathVariable("transactionId") long transactionId,
            @Valid @RequestBody TransactionRequest request
    ) {
        transactionService.saveTransaction(
                transactionId,
                request.amount(),
                request.type(),
                request.parentId()
        );
        return StatusResponse.ok();
    }
}
