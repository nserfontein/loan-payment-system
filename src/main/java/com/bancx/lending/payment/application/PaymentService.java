package com.bancx.lending.payment.application;

import com.bancx.lending.loan.api.port.LoanCommandPort;
import com.bancx.lending.loan.api.port.LoanSnapshot;
import com.bancx.lending.payment.api.PaymentResponse;
import com.bancx.lending.payment.api.RecordPaymentCommand;
import com.bancx.lending.payment.domain.Payment;
import com.bancx.lending.payment.domain.PaymentRecordedEvent;
import com.bancx.lending.payment.domain.PaymentRepository;
import com.bancx.lending.payment.infrastructure.IdempotencyKeyRepository;
import com.bancx.lending.payment.infrastructure.IdempotencyRecord;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class PaymentService {

  private final PaymentRepository paymentRepository;
  private final LoanCommandPort loanCommandPort;
  private final ApplicationEventPublisher eventPublisher;
  private final IdempotencyKeyRepository idempotencyRepository;
  private final ObjectMapper objectMapper;

  @Transactional
  public RecordPaymentOutcome recordPayment(RecordPaymentCommand command) {
    Optional<String> key = command.idempotencyKey();
    String requestHash = canonicalRequestHash(command);

    if (key.isPresent()) {
      Optional<IdempotencyRecord> existing = idempotencyRepository.findById(key.get());
      if (existing.isPresent()) {
        IdempotencyRecord record = existing.get();
        if (!record.getRequestHash().equals(requestHash)) {
          throw new IdempotencyKeyMismatchException(key.get());
        }
        return new RecordPaymentOutcome(record.getResponseBody(), true);
      }
    }

    Payment payment = new Payment(command.loanReference(), command.tender());
    Payment recorded = paymentRepository.save(payment);

    LoanSnapshot snapshot =
        loanCommandPort.applyPayment(command.loanReference().asUuid(), command.tender());

    eventPublisher.publishEvent(PaymentRecordedEvent.from(recorded));

    PaymentResponse response =
        PaymentResponse.of(recorded, snapshot.outstandingBalance(), snapshot.status());
    String body = serialise(response);

    if (key.isPresent()) {
      try {
        idempotencyRepository.saveAndFlush(
            new IdempotencyRecord(
                key.get(), recorded.getPaymentId(), requestHash, body, Instant.now()));
      } catch (DataIntegrityViolationException e) {
        throw new IdempotencyKeyConflictException(key.get(), e);
      }
    }

    return new RecordPaymentOutcome(body, false);
  }

  private String canonicalRequestHash(RecordPaymentCommand command) {
    String canonical =
        command.loanReference().value()
            + "|"
            + command.tender().getAmount().toPlainString()
            + "|"
            + command.tender().getCurrencyCode();
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 unavailable on this JVM", e);
    }
  }

  private String serialise(PaymentResponse response) {
    try {
      return objectMapper.writeValueAsString(response);
    } catch (JacksonException e) {
      throw new IllegalStateException("Failed to serialise PaymentResponse", e);
    }
  }
}
