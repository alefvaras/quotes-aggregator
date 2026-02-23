package com.quotes.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quotes.config.JwtAuthFilter;
import com.quotes.model.QuoteRequest;
import com.quotes.model.QuoteResponse;
import com.quotes.model.Quote;
import com.quotes.service.QuoteService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
    controllers = QuoteController.class,
    excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthFilter.class)
)
class QuoteControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private QuoteService quoteService;

    @Test
    @WithMockUser
    @DisplayName("POST /api/v1/quotes - should return 201 for new quote")
    void createQuote_valid_returns201() throws Exception {
        QuoteRequest request = QuoteRequest.builder()
                .documentId("DOC-001")
                .provider("Acme")
                .amount(new BigDecimal("500.00"))
                .currency("USD")
                .coverageType("BASIC")
                .build();

        QuoteResponse response = QuoteResponse.builder()
                .id(UUID.randomUUID())
                .documentId("DOC-001")
                .provider("Acme")
                .amount(new BigDecimal("500.00"))
                .currency("USD")
                .coverageType("BASIC")
                .status(Quote.QuoteStatus.ISSUED)
                .createdAt(Instant.now())
                .idempotent(false)
                .build();

        when(quoteService.createQuote(any(), anyString())).thenReturn(response);

        mockMvc.perform(post("/api/v1/quotes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "test-key-001")
                        .content(objectMapper.writeValueAsString(request))
                        .with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documentId").value("DOC-001"))
                .andExpect(jsonPath("$.status").value("ISSUED"));
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/v1/quotes - should return 200 for idempotent request")
    void createQuote_idempotent_returns200() throws Exception {
        QuoteRequest request = QuoteRequest.builder()
                .documentId("DOC-001")
                .provider("Acme")
                .amount(new BigDecimal("500.00"))
                .currency("USD")
                .coverageType("BASIC")
                .build();

        QuoteResponse response = QuoteResponse.builder()
                .id(UUID.randomUUID())
                .documentId("DOC-001")
                .idempotent(true)
                .status(Quote.QuoteStatus.ISSUED)
                .createdAt(Instant.now())
                .build();

        when(quoteService.createQuote(any(), anyString())).thenReturn(response);

        mockMvc.perform(post("/api/v1/quotes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "existing-key")
                        .content(objectMapper.writeValueAsString(request))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idempotent").value(true));
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/v1/quotes - should return 400 when Idempotency-Key is missing")
    void createQuote_missingHeader_returns400() throws Exception {
        QuoteRequest request = QuoteRequest.builder()
                .documentId("DOC-001")
                .provider("Acme")
                .amount(new BigDecimal("500.00"))
                .currency("USD")
                .coverageType("BASIC")
                .build();

        mockMvc.perform(post("/api/v1/quotes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))
                        .with(csrf()))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    @DisplayName("POST /api/v1/quotes - should return 400 for invalid payload")
    void createQuote_invalidPayload_returns400() throws Exception {
        String invalidJson = """
                {
                  "documentId": "",
                  "provider": "",
                  "amount": -10,
                  "currency": "US",
                  "coverageType": ""
                }
                """;

        mockMvc.perform(post("/api/v1/quotes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "key-999")
                        .content(invalidJson)
                        .with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").isMap());
    }
}
