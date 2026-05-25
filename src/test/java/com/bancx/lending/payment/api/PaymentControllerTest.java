package com.bancx.lending.payment.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bancx.lending.common.api.MoneyDto;
import com.bancx.lending.common.domain.Money;
import com.bancx.lending.common.web.GlobalExceptionHandler;
import com.bancx.lending.loan.api.LoanExceptionHandler;
import com.bancx.lending.loan.domain.LoanAlreadySettledException;
import com.bancx.lending.loan.domain.LoanId;
import com.bancx.lending.loan.domain.LoanNotFoundException;
import com.bancx.lending.loan.domain.OverpaymentException;
import com.bancx.lending.payment.application.IdempotencyKeyConflictException;
import com.bancx.lending.payment.application.IdempotencyKeyMismatchException;
import com.bancx.lending.payment.application.PaymentReadService;
import com.bancx.lending.payment.application.PaymentService;
import com.bancx.lending.payment.application.RecordPaymentOutcome;
import com.bancx.lending.payment.domain.LoanReference;
import com.bancx.lending.payment.domain.Payment;
import com.bancx.lending.payment.domain.PaymentId;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.AutoConfigureJson;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@WebMvcTest(PaymentController.class)
@AutoConfigureJson
@Import({GlobalExceptionHandler.class, LoanExceptionHandler.class, PaymentExceptionHandler.class})
class PaymentControllerTest {

  @Autowired private MockMvc mockMvc;

  @Autowired private ObjectMapper objectMapper;

  @MockitoBean private PaymentService paymentService;

  @MockitoBean private PaymentReadService paymentReadService;

  @Test
  @DisplayName("POST /payments: returns 201 with the JSON body the service produced")
  void postRecordsPayment() throws Exception {
    String json =
        """
        {"paymentId":"%s","loanId":"%s","tender":{"amount":250.0000,"currency":"ZAR"},"remainingBalance":{"amount":750.0000,"currency":"ZAR"},"loanStatus":"ACTIVE","createdAt":"2026-05-21T09:00:00Z"}
        """
            .formatted(UUID.randomUUID(), UUID.randomUUID())
            .trim();
    when(paymentService.recordPayment(any(RecordPaymentCommand.class)))
        .thenReturn(new RecordPaymentOutcome(json, false));

    String body =
        objectMapper.writeValueAsString(
            new PaymentRequest(
                LoanReference.of(UUID.randomUUID()),
                new MoneyDto(new BigDecimal("250.00"), "ZAR")));

    mockMvc
        .perform(post("/payments").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isCreated())
        .andExpect(header().string("X-Idempotent-Replay", "false"))
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.tender.amount").value(250.00))
        .andExpect(jsonPath("$.remainingBalance.amount").value(750.00))
        .andExpect(jsonPath("$.loanStatus").value("ACTIVE"));
  }

  @Test
  @DisplayName("POST /payments with Idempotency-Key on replay: returns X-Idempotent-Replay: true")
  void replayHeaderTrue() throws Exception {
    String json = "{\"replayed\":true}";
    when(paymentService.recordPayment(any(RecordPaymentCommand.class)))
        .thenReturn(new RecordPaymentOutcome(json, true));

    String body =
        objectMapper.writeValueAsString(
            new PaymentRequest(
                LoanReference.of(UUID.randomUUID()),
                new MoneyDto(new BigDecimal("250.00"), "ZAR")));

    mockMvc
        .perform(
            post("/payments")
                .header("Idempotency-Key", "abc-123")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isCreated())
        .andExpect(header().string("X-Idempotent-Replay", "true"));
  }

  @Test
  @DisplayName("POST /payments: returns 404 when loan does not exist")
  void postReturns404WhenLoanMissing() throws Exception {
    LoanId missing = LoanId.generate();
    when(paymentService.recordPayment(any(RecordPaymentCommand.class)))
        .thenThrow(new LoanNotFoundException(missing));

    String body =
        objectMapper.writeValueAsString(
            new PaymentRequest(
                LoanReference.of(missing.value()), new MoneyDto(new BigDecimal("50.00"), "ZAR")));

    mockMvc
        .perform(post("/payments").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.title").value("Loan Not Found"));
  }

  @Test
  @DisplayName("POST /payments: returns 409 on overpayment")
  void postReturns409OnOverpayment() throws Exception {
    LoanId loanId = LoanId.generate();
    when(paymentService.recordPayment(any(RecordPaymentCommand.class)))
        .thenThrow(
            new OverpaymentException(loanId, Money.of("9999", "ZAR"), Money.of("100", "ZAR")));

    String body =
        objectMapper.writeValueAsString(
            new PaymentRequest(
                LoanReference.of(loanId.value()), new MoneyDto(new BigDecimal("9999"), "ZAR")));

    mockMvc
        .perform(post("/payments").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.title").value("Overpayment"));
  }

  @Test
  @DisplayName("POST /payments: returns 409 when loan is already settled")
  void postReturns409OnSettled() throws Exception {
    LoanId loanId = LoanId.generate();
    when(paymentService.recordPayment(any(RecordPaymentCommand.class)))
        .thenThrow(new LoanAlreadySettledException(loanId));

    String body =
        objectMapper.writeValueAsString(
            new PaymentRequest(
                LoanReference.of(loanId.value()), new MoneyDto(new BigDecimal("1.00"), "ZAR")));

    mockMvc
        .perform(post("/payments").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.title").value("Loan Already Settled"));
  }

  @Test
  @DisplayName("POST /payments: returns 409 \"Concurrent Modification\" on optimistic-lock failure")
  void postReturns409OnOptimisticLock() throws Exception {
    when(paymentService.recordPayment(any(RecordPaymentCommand.class)))
        .thenThrow(new ObjectOptimisticLockingFailureException("loans", LoanId.generate().value()));

    String body =
        objectMapper.writeValueAsString(
            new PaymentRequest(
                LoanReference.of(UUID.randomUUID()), new MoneyDto(new BigDecimal("50.00"), "ZAR")));

    mockMvc
        .perform(post("/payments").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.title").value("Concurrent Modification"));
  }

  @Test
  @DisplayName(
      "POST /payments: returns 422 \"Idempotency-Key Mismatch\" when same key is reused with a different body")
  void postReturns422OnIdempotencyKeyMismatch() throws Exception {
    when(paymentService.recordPayment(any(RecordPaymentCommand.class)))
        .thenThrow(new IdempotencyKeyMismatchException("abc-123"));

    String body =
        objectMapper.writeValueAsString(
            new PaymentRequest(
                LoanReference.of(UUID.randomUUID()), new MoneyDto(new BigDecimal("50.00"), "ZAR")));

    mockMvc
        .perform(
            post("/payments")
                .header("Idempotency-Key", "abc-123")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.title").value("Idempotency-Key Mismatch"));
  }

  @Test
  @DisplayName(
      "POST /payments: returns 409 \"Idempotency-Key In Flight\" on concurrent unique-constraint race loss")
  void postReturns409OnIdempotencyKeyConflict() throws Exception {
    when(paymentService.recordPayment(any(RecordPaymentCommand.class)))
        .thenThrow(
            new IdempotencyKeyConflictException(
                "abc-123", new RuntimeException("uk_idempotency_keys")));

    String body =
        objectMapper.writeValueAsString(
            new PaymentRequest(
                LoanReference.of(UUID.randomUUID()), new MoneyDto(new BigDecimal("50.00"), "ZAR")));

    mockMvc
        .perform(
            post("/payments")
                .header("Idempotency-Key", "abc-123")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.title").value("Idempotency-Key In Flight"));
  }

  @Test
  @DisplayName("POST /payments: returns 400 on missing tender")
  void postReturns400OnMissingTender() throws Exception {
    String body =
        """
        { "loanId": "%s" }
        """
            .formatted(UUID.randomUUID());

    mockMvc
        .perform(post("/payments").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.tender").exists());
  }

  @Test
  @DisplayName("GET /payments/{id}: returns 200 with payment details")
  void getReturnsPayment() throws Exception {
    UUID loanUuid = UUID.randomUUID();
    Payment payment = new Payment(LoanReference.of(loanUuid), Money.of("250.00", "ZAR"));
    when(paymentReadService.findById(payment.getPaymentId())).thenReturn(Optional.of(payment));

    mockMvc
        .perform(get("/payments/{id}", payment.getPaymentId().value()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.paymentId").value(payment.getPaymentId().value()))
        .andExpect(jsonPath("$.loanId").value(loanUuid.toString()))
        .andExpect(jsonPath("$.tender.amount").value(250.00));
  }

  @Test
  @DisplayName("GET /payments/{id}: returns 404 when payment not found")
  void getReturns404WhenMissing() throws Exception {
    PaymentId missing = PaymentId.generate();
    when(paymentReadService.findById(missing)).thenReturn(Optional.empty());

    mockMvc.perform(get("/payments/{id}", missing.value())).andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("GET /payments?loanId=: returns payments for a loan")
  void getByLoanIdReturnsPayments() throws Exception {
    UUID loanUuid = UUID.randomUUID();
    LoanReference loanRef = LoanReference.of(loanUuid);
    Payment p1 = new Payment(loanRef, Money.of("100.00", "ZAR"));
    Payment p2 = new Payment(loanRef, Money.of("200.00", "ZAR"));
    when(paymentReadService.findByLoanId(loanRef)).thenReturn(List.of(p1, p2));

    mockMvc
        .perform(get("/payments").param("loanId", loanUuid.toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[0].tender.amount").value(100.00))
        .andExpect(jsonPath("$[1].tender.amount").value(200.00));
  }

  @Test
  @DisplayName("GET /payments?loanId=: returns empty list for unknown loan")
  void getByLoanIdReturnsEmptyList() throws Exception {
    UUID loanUuid = UUID.randomUUID();
    when(paymentReadService.findByLoanId(LoanReference.of(loanUuid))).thenReturn(List.of());

    mockMvc
        .perform(get("/payments").param("loanId", loanUuid.toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(0));
  }
}
