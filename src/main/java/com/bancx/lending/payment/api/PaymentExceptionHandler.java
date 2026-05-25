package com.bancx.lending.payment.api;

import com.bancx.lending.common.web.ProblemDetails;
import com.bancx.lending.payment.application.IdempotencyKeyConflictException;
import com.bancx.lending.payment.application.IdempotencyKeyMismatchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class PaymentExceptionHandler {

  @ExceptionHandler(IdempotencyKeyMismatchException.class)
  public ProblemDetail handleIdempotencyKeyMismatch(IdempotencyKeyMismatchException ex) {
    return ProblemDetails.of(
        HttpStatus.UNPROCESSABLE_CONTENT,
        "Idempotency-Key Mismatch",
        "idempotency-key-mismatch",
        ex.getMessage());
  }

  @ExceptionHandler(IdempotencyKeyConflictException.class)
  public ProblemDetail handleIdempotencyKeyConflict(IdempotencyKeyConflictException ex) {
    return ProblemDetails.of(
        HttpStatus.CONFLICT,
        "Idempotency-Key In Flight",
        "idempotency-key-in-flight",
        ex.getMessage());
  }
}
