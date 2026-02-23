package com.quotes.controller;

import com.quotes.model.QuoteRequest;
import com.quotes.model.QuoteResponse;
import com.quotes.service.QuoteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Slf4j
@Validated
@Tag(name = "Quotes", description = "Quote aggregation operations")
public class QuoteController {

    private final QuoteService quoteService;

    @PostMapping("/quotes")
    @Operation(
        summary = "Create a new quote",
        description = "Creates a new insurance quote. Supports idempotency via Idempotency-Key header.",
        security = @SecurityRequirement(name = "bearerAuth"),
        responses = {
            @ApiResponse(responseCode = "201", description = "Quote created successfully"),
            @ApiResponse(responseCode = "200", description = "Idempotent response - quote already exists"),
            @ApiResponse(responseCode = "400", description = "Invalid request payload"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded"),
            @ApiResponse(responseCode = "503", description = "Service temporarily unavailable")
        }
    )
    public ResponseEntity<QuoteResponse> createQuote(
            @Valid @RequestBody QuoteRequest request,
            @RequestHeader("Idempotency-Key")
            @Parameter(description = "Unique key to ensure idempotent requests", required = true)
            @NotBlank String idempotencyKey) {

        log.info("POST /quotes documentId={}", request.getDocumentId());
        QuoteResponse response = quoteService.createQuote(request, idempotencyKey);

        HttpStatus status = response.isIdempotent() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(response);
    }

    @GetMapping("/quotes/{id}")
    @Operation(
        summary = "Get quote by ID",
        security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<QuoteResponse> getQuote(@PathVariable UUID id) {
        return ResponseEntity.ok(quoteService.getQuote(id));
    }

    @PostMapping("/quotes/batch")
    @Operation(
        summary = "Get last quote per documentId for a list of document IDs",
        description = "Returns the most recent quote for each documentId in the provided list. Supports up to 500 IDs.",
        security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<List<QuoteResponse>> getLastQuotesForDocuments(
            @RequestBody List<String> documentIds) {

        if (documentIds == null || documentIds.isEmpty() || documentIds.size() > 500) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(quoteService.getLastQuotesForDocuments(documentIds));
    }
}
