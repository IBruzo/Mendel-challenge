package com.mendel.challenge.controller;

import com.mendel.challenge.controller.dto.StatusResponse;
import com.mendel.challenge.controller.dto.SumResponse;
import com.mendel.challenge.controller.dto.TransactionRequest;
import com.mendel.challenge.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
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

    @PutMapping("/{transaction_id}")
    @Operation(summary = "Create or update a transaction", description = "Stores a transaction by ID (upsert). Supports out-of-order parent references and rejects cycles.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Transaction stored successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid payload or cyclic parent reference")
    })
    public StatusResponse putTransaction(
            @PathVariable("transaction_id") long transactionId,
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

    @GetMapping("/types/{type}")
    @Operation(summary = "List transaction IDs by type", description = "Returns a JSON list of all transaction IDs matching the given type, or an empty array if none exist.")
    @ApiResponse(responseCode = "200", description = "Matching transaction IDs returned")
    public List<Long> getTransactionsByType(@PathVariable("type") String type) {
        return transactionService.getTransactionIdsByType(type);
    }

    @GetMapping("/sum/{transaction_id}")
    @Operation(summary = "Calculate transitive transaction sum", description = "Returns the sum of all transactions transitively linked by parent_id to the given transaction ID.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Transitive sum calculated"),
            @ApiResponse(responseCode = "404", description = "Transaction not found")
    })
    public SumResponse getTransactionSum(@PathVariable("transaction_id") long transactionId) {
        return new SumResponse(transactionService.getTransitiveSum(transactionId));
    }
}
