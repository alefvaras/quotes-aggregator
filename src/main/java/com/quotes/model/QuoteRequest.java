package com.quotes.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuoteRequest {

    @NotBlank(message = "documentId is required")
    @Size(min = 1, max = 50, message = "documentId must be between 1 and 50 characters")
    @Pattern(regexp = "^[A-Za-z0-9\\-_]+$", message = "documentId must be alphanumeric")
    @JsonProperty("documentId")
    private String documentId;

    @NotBlank(message = "provider is required")
    @Size(max = 100)
    private String provider;

    @NotNull(message = "amount is required")
    @DecimalMin(value = "0.01", message = "amount must be greater than 0")
    @Digits(integer = 13, fraction = 2, message = "amount must have at most 2 decimal places")
    private BigDecimal amount;

    @NotBlank(message = "currency is required")
    @Size(min = 3, max = 3, message = "currency must be a 3-letter ISO code")
    @Pattern(regexp = "^[A-Z]{3}$", message = "currency must be uppercase ISO 4217 code")
    private String currency;

    @NotBlank(message = "coverageType is required")
    @Size(max = 50)
    private String coverageType;

    private String metadata;
}
