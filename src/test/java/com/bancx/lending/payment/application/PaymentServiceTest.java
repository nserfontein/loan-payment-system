package com.bancx.lending.payment.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bancx.lending.common.domain.Money;
import com.bancx.lending.loan.api.port.LoanCommandPort;
import com.bancx.lending.loan.api.port.LoanSnapshot;
import com.bancx.lending.payment.api.RecordPaymentCommand;
import com.bancx.lending.payment.domain.LoanReference;
import com.bancx.lending.payment.domain.Payment;
import com.bancx.lending.payment.domain.PaymentId;
import com.bancx.lending.payment.domain.PaymentRecordedEvent;
import com.bancx.lending.payment.domain.PaymentRepository;
import com.bancx.lending.payment.infrastructure.IdempotencyKeyRepository;
import com.bancx.lending.payment.infrastructure.IdempotencyRecord;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

  @Mock private PaymentRepository paymentRepository;
  @Mock private LoanCommandPort loanCommandPort;
  @Mock private ApplicationEventPublisher eventPublisher;
  @Mock private IdempotencyKeyRepository idempotencyRepository;

  @Spy private ObjectMapper objectMapper = JsonMapper.builder().build();

  @InjectMocks private PaymentService paymentService;

  @Test
  @DisplayName(
      "recordPayment: persists Payment, applies via LoanCommandPort, publishes PaymentRecordedEvent for the audit log, returns serialised JSON")
  void recordsAndPublishes() {
    UUID loanUuid = UUID.randomUUID();
    LoanReference loanRef = LoanReference.of(loanUuid);
    Money tender = Money.of("250.00", "ZAR");
    when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
    when(loanCommandPort.applyPayment(eq(loanUuid), eq(tender)))
        .thenReturn(new LoanSnapshot(loanUuid, Money.of("750.00", "ZAR"), "ACTIVE"));

    RecordPaymentOutcome outcome =
        paymentService.recordPayment(new RecordPaymentCommand(loanRef, tender, Optional.empty()));

    assertThat(outcome.replayed()).isFalse();
    assertThat(outcome.responseBody()).contains("\"loanStatus\":\"ACTIVE\"");
    assertThat(outcome.responseBody()).contains("750.00");

    ArgumentCaptor<PaymentRecordedEvent> captor =
        ArgumentCaptor.forClass(PaymentRecordedEvent.class);
    verify(eventPublisher).publishEvent(captor.capture());
    PaymentRecordedEvent event = captor.getValue();
    assertThat(event.loanReference()).isEqualTo(loanRef);
    assertThat(event.tender()).isEqualTo(tender);
    assertThat(event.paymentId()).isNotNull();
    verify(idempotencyRepository, never()).saveAndFlush(any());
  }

  @Test
  @DisplayName(
      "recordPayment with Idempotency-Key: persists key + body + request hash on fresh path")
  void persistsIdempotencyKeyOnFresh() {
    UUID loanUuid = UUID.randomUUID();
    LoanReference loanRef = LoanReference.of(loanUuid);
    Money tender = Money.of("50.00", "ZAR");
    when(idempotencyRepository.findById("key-1")).thenReturn(Optional.empty());
    when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
    when(loanCommandPort.applyPayment(eq(loanUuid), eq(tender)))
        .thenReturn(new LoanSnapshot(loanUuid, Money.of("100.00", "ZAR"), "ACTIVE"));

    RecordPaymentOutcome outcome =
        paymentService.recordPayment(
            new RecordPaymentCommand(loanRef, tender, Optional.of("key-1")));

    assertThat(outcome.replayed()).isFalse();
    ArgumentCaptor<IdempotencyRecord> captor = ArgumentCaptor.forClass(IdempotencyRecord.class);
    verify(idempotencyRepository).saveAndFlush(captor.capture());
    IdempotencyRecord persisted = captor.getValue();
    assertThat(persisted.getIdempotencyKey()).isEqualTo("key-1");
    assertThat(persisted.getResponseBody()).isEqualTo(outcome.responseBody());
    assertThat(persisted.getRequestHash())
        .as("SHA-256 hex of canonical request shape")
        .hasSize(64)
        .matches("[0-9a-f]+");
  }

  @Test
  @DisplayName(
      "recordPayment with Idempotency-Key: replays prior response when request hash matches")
  void replaysOnMatchingHash() {
    LoanReference loanRef = LoanReference.of(UUID.randomUUID());
    Money tender = Money.of("50.00", "ZAR");
    String matchingHash = hashFor(loanRef, tender);

    IdempotencyRecord stored =
        new IdempotencyRecord(
            "key-1", PaymentId.generate(), matchingHash, "{\"prior\":\"response\"}", Instant.now());
    when(idempotencyRepository.findById("key-1")).thenReturn(Optional.of(stored));

    RecordPaymentOutcome outcome =
        paymentService.recordPayment(
            new RecordPaymentCommand(loanRef, tender, Optional.of("key-1")));

    assertThat(outcome.replayed()).isTrue();
    assertThat(outcome.responseBody()).isEqualTo("{\"prior\":\"response\"}");
    verify(paymentRepository, never()).save(any());
    verify(loanCommandPort, never()).applyPayment(any(), any());
    verify(eventPublisher, never()).publishEvent(any(PaymentRecordedEvent.class));
    verify(idempotencyRepository, never()).saveAndFlush(any());
  }

  @Test
  @DisplayName(
      "recordPayment with Idempotency-Key: throws IdempotencyKeyMismatchException when the prior body's hash differs")
  void throwsOnHashMismatch() {
    LoanReference loanRef = LoanReference.of(UUID.randomUUID());
    IdempotencyRecord stored =
        new IdempotencyRecord(
            "key-1",
            PaymentId.generate(),
            "deadbeef".repeat(8),
            "{\"prior\":\"response\"}",
            Instant.now());
    when(idempotencyRepository.findById("key-1")).thenReturn(Optional.of(stored));

    assertThatThrownBy(
            () ->
                paymentService.recordPayment(
                    new RecordPaymentCommand(
                        loanRef, Money.of("50.00", "ZAR"), Optional.of("key-1"))))
        .isInstanceOf(IdempotencyKeyMismatchException.class)
        .hasMessageContaining("key-1");

    verify(paymentRepository, never()).save(any());
    verify(loanCommandPort, never()).applyPayment(any(), any());
    verify(eventPublisher, never()).publishEvent(any(PaymentRecordedEvent.class));
    verify(idempotencyRepository, never()).saveAndFlush(any());
  }

  @Test
  @DisplayName(
      "recordPayment with Idempotency-Key: maps a unique-constraint race loss to IdempotencyKeyConflictException")
  void mapsRaceLossToConflictException() {
    UUID loanUuid = UUID.randomUUID();
    LoanReference loanRef = LoanReference.of(loanUuid);
    Money tender = Money.of("50.00", "ZAR");
    when(idempotencyRepository.findById("key-1")).thenReturn(Optional.empty());
    when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
    when(loanCommandPort.applyPayment(eq(loanUuid), eq(tender)))
        .thenReturn(new LoanSnapshot(loanUuid, Money.of("450.00", "ZAR"), "ACTIVE"));
    when(idempotencyRepository.saveAndFlush(any(IdempotencyRecord.class)))
        .thenThrow(new DataIntegrityViolationException("uk_idempotency_keys"));

    assertThatThrownBy(
            () ->
                paymentService.recordPayment(
                    new RecordPaymentCommand(loanRef, tender, Optional.of("key-1"))))
        .isInstanceOf(IdempotencyKeyConflictException.class)
        .hasMessageContaining("key-1");
  }

  @Test
  @DisplayName("recordPayment: rejects non-positive tender before any persistence")
  void rejectsNonPositiveTender() {
    LoanReference loanRef = LoanReference.of(UUID.randomUUID());

    assertThatThrownBy(
            () ->
                paymentService.recordPayment(
                    new RecordPaymentCommand(loanRef, Money.zero("ZAR"), Optional.empty())))
        .isInstanceOf(IllegalArgumentException.class);

    verify(paymentRepository, never()).save(any());
    verify(loanCommandPort, never()).applyPayment(any(), any());
    verify(eventPublisher, never()).publishEvent(any());
  }

  private static String hashFor(LoanReference ref, Money tender) {
    String canonical =
        ref.value() + "|" + tender.getAmount().toPlainString() + "|" + tender.getCurrencyCode();
    try {
      byte[] digest =
          java.security.MessageDigest.getInstance("SHA-256")
              .digest(canonical.getBytes(java.nio.charset.StandardCharsets.UTF_8));
      return java.util.HexFormat.of().formatHex(digest);
    } catch (java.security.NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
