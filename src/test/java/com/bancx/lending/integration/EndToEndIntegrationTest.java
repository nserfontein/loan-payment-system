package com.bancx.lending.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bancx.lending.common.api.MoneyDto;
import com.bancx.lending.loan.api.LoanRequest;
import com.bancx.lending.payment.api.PaymentRequest;
import com.bancx.lending.payment.domain.LoanReference;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class EndToEndIntegrationTest {

  @Autowired private MockMvc mockMvc;

  @Autowired private ObjectMapper objectMapper;

  private static MoneyDto zar(String amount) {
    return new MoneyDto(new BigDecimal(amount), "ZAR");
  }

  @Test
  @DisplayName(
      "full lifecycle: create -> three partial payments -> exact-balance payment -> SETTLED -> further payment 409")
  void fullLoanLifecycle() throws Exception {
    MvcResult create =
        mockMvc
            .perform(
                post("/loans")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new LoanRequest(zar("1000.00"), 6))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("ACTIVE"))
            .andExpect(jsonPath("$.currentBalance.amount").value(1000.00))
            .andExpect(jsonPath("$.currentBalance.currency").value("ZAR"))
            .andReturn();
    JsonNode body = objectMapper.readTree(create.getResponse().getContentAsString());
    UUID loanId = UUID.fromString(body.get("loanId").stringValue());
    LoanReference loanRef = LoanReference.of(loanId);

    mockMvc
        .perform(get("/loans/{id}", loanId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("ACTIVE"));

    for (int i = 0; i < 3; i++) {
      mockMvc
          .perform(
              post("/payments")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      objectMapper.writeValueAsString(new PaymentRequest(loanRef, zar("250.00")))))
          .andExpect(status().isCreated())
          .andExpect(jsonPath("$.loanStatus").value("ACTIVE"));
    }

    mockMvc
        .perform(
            post("/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(new PaymentRequest(loanRef, zar("250.00")))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.remainingBalance.amount").value(0.00))
        .andExpect(jsonPath("$.loanStatus").value("SETTLED"));

    mockMvc
        .perform(get("/loans/{id}", loanId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("SETTLED"))
        .andExpect(jsonPath("$.currentBalance.amount").value(0.00));

    mockMvc
        .perform(
            post("/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new PaymentRequest(loanRef, zar("1.00")))))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.title").value("Loan Already Settled"));
  }

  @Test
  @DisplayName("overpayment on active loan returns 409")
  void overpaymentReturns409() throws Exception {
    MvcResult create =
        mockMvc
            .perform(
                post("/loans")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new LoanRequest(zar("100.00"), 6))))
            .andExpect(status().isCreated())
            .andReturn();
    UUID loanId =
        UUID.fromString(
            objectMapper
                .readTree(create.getResponse().getContentAsString())
                .get("loanId")
                .stringValue());

    mockMvc
        .perform(
            post("/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        new PaymentRequest(LoanReference.of(loanId), zar("100.01")))))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.title").value("Overpayment"));
  }

  @Test
  @DisplayName("GET unknown loan returns 404")
  void unknownLoanReturns404() throws Exception {
    mockMvc.perform(get("/loans/{id}", UUID.randomUUID())).andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("payment against unknown loan returns 404")
  void paymentAgainstUnknownLoanReturns404() throws Exception {
    mockMvc
        .perform(
            post("/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        new PaymentRequest(LoanReference.of(UUID.randomUUID()), zar("10.00")))))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("invalid loan request returns 400 with field errors")
  void invalidLoanReturns400() throws Exception {
    mockMvc
        .perform(
            post("/loans")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoanRequest(zar("0.00"), 0))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors").exists());
  }

  @Test
  @DisplayName("currency mismatch between payment tender and loan returns 422")
  void currencyMismatchReturns422() throws Exception {
    MvcResult create =
        mockMvc
            .perform(
                post("/loans")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new LoanRequest(zar("100.00"), 6))))
            .andExpect(status().isCreated())
            .andReturn();
    UUID loanId =
        UUID.fromString(
            objectMapper
                .readTree(create.getResponse().getContentAsString())
                .get("loanId")
                .stringValue());

    mockMvc
        .perform(
            post("/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        new PaymentRequest(
                            LoanReference.of(loanId),
                            new MoneyDto(new BigDecimal("10.00"), "USD")))))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.title").value("Currency Mismatch"));
  }

  @Test
  @DisplayName(
      "Idempotency-Key reused with a different request body returns 422 (key/body mismatch)")
  void idempotencyKeyMismatchReturns422() throws Exception {
    MvcResult create =
        mockMvc
            .perform(
                post("/loans")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new LoanRequest(zar("500.00"), 6))))
            .andExpect(status().isCreated())
            .andReturn();
    UUID loanId =
        UUID.fromString(
            objectMapper
                .readTree(create.getResponse().getContentAsString())
                .get("loanId")
                .stringValue());
    LoanReference loanRef = LoanReference.of(loanId);
    String key = UUID.randomUUID().toString();

    mockMvc
        .perform(
            post("/payments")
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(new PaymentRequest(loanRef, zar("100.00")))))
        .andExpect(status().isCreated());

    mockMvc
        .perform(
            post("/payments")
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(new PaymentRequest(loanRef, zar("250.00")))))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.title").value("Idempotency-Key Mismatch"));
  }

  @Test
  @DisplayName("Idempotency-Key longer than 64 characters returns 400")
  void idempotencyKeyTooLongReturns400() throws Exception {
    String oversize = "x".repeat(65);
    UUID anyLoanId = UUID.randomUUID();

    mockMvc
        .perform(
            post("/payments")
                .header("Idempotency-Key", oversize)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        new PaymentRequest(LoanReference.of(anyLoanId), zar("10.00")))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.title").value("Validation Failed"));
  }

  @Test
  @DisplayName(
      "Idempotency-Key on POST /payments: replay returns prior response body with X-Idempotent-Replay: true")
  void idempotencyReplay() throws Exception {
    MvcResult create =
        mockMvc
            .perform(
                post("/loans")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new LoanRequest(zar("500.00"), 6))))
            .andExpect(status().isCreated())
            .andReturn();
    UUID loanId =
        UUID.fromString(
            objectMapper
                .readTree(create.getResponse().getContentAsString())
                .get("loanId")
                .stringValue());
    String key = UUID.randomUUID().toString();
    String body =
        objectMapper.writeValueAsString(
            new PaymentRequest(LoanReference.of(loanId), zar("100.00")));

    MvcResult first =
        mockMvc
            .perform(
                post("/payments")
                    .header("Idempotency-Key", key)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body))
            .andExpect(status().isCreated())
            .andExpect(header().string("X-Idempotent-Replay", "false"))
            .andReturn();

    mockMvc
        .perform(
            post("/payments")
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isCreated())
        .andExpect(header().string("X-Idempotent-Replay", "true"))
        .andExpect(
            (result) -> {
              String firstBody = first.getResponse().getContentAsString();
              String replayBody = result.getResponse().getContentAsString();
              assertThat(replayBody).isEqualTo(firstBody);
            });
  }
}
