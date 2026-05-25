package com.bancx.lending.payment.infrastructure;

import com.bancx.lending.payment.domain.PaymentId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "idempotency_keys")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IdempotencyRecord {

  @Id
  @Column(updatable = false)
  private String idempotencyKey;

  @Column(updatable = false)
  private String paymentId;

  @Column(updatable = false)
  private String requestHash;

  @Column(updatable = false)
  private String responseBody;

  @Column(updatable = false)
  private Instant createdAt;

  public IdempotencyRecord(
      String idempotencyKey,
      PaymentId paymentId,
      String requestHash,
      String responseBody,
      Instant createdAt) {
    this.idempotencyKey = idempotencyKey;
    this.paymentId = paymentId.value();
    this.requestHash = requestHash;
    this.responseBody = responseBody;
    this.createdAt = createdAt;
  }
}
