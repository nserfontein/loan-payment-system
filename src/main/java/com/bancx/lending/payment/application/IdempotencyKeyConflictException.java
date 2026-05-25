package com.bancx.lending.payment.application;

import lombok.Getter;

@Getter
public class IdempotencyKeyConflictException extends RuntimeException {

  private final String idempotencyKey;

  public IdempotencyKeyConflictException(String idempotencyKey, Throwable cause) {
    super(
        "Idempotency-Key '"
            + idempotencyKey
            + "' is being processed by a concurrent request; please retry to receive the recorded response",
        cause);
    this.idempotencyKey = idempotencyKey;
  }
}
