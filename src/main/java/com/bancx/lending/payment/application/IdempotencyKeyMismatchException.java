package com.bancx.lending.payment.application;

import lombok.Getter;

@Getter
public class IdempotencyKeyMismatchException extends RuntimeException {

  private final String idempotencyKey;

  public IdempotencyKeyMismatchException(String idempotencyKey) {
    super(
        "Idempotency-Key '"
            + idempotencyKey
            + "' was previously used with a different request body");
    this.idempotencyKey = idempotencyKey;
  }
}
