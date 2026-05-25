package com.bancx.lending.common.web;

import com.bancx.lending.common.domain.CurrencyMismatchException;
import jakarta.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(CurrencyMismatchException.class)
  public ProblemDetail handleCurrencyMismatch(CurrencyMismatchException ex) {
    return ProblemDetails.of(
        HttpStatus.UNPROCESSABLE_CONTENT,
        "Currency Mismatch",
        "currency-mismatch",
        ex.getMessage());
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ProblemDetail handleMethodArgumentNotValid(MethodArgumentNotValidException ex) {
    Map<String, String> fieldErrors = new LinkedHashMap<>();
    ex.getBindingResult()
        .getFieldErrors()
        .forEach(fe -> fieldErrors.put(fe.getField(), fe.getDefaultMessage()));
    ProblemDetail body =
        ProblemDetails.of(
            HttpStatus.BAD_REQUEST,
            "Validation Failed",
            "validation-failed",
            "Request body has invalid fields");
    body.setProperty("errors", fieldErrors);
    return body;
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public ProblemDetail handleConstraintViolation(ConstraintViolationException ex) {
    return ProblemDetails.of(
        HttpStatus.BAD_REQUEST, "Validation Failed", "validation-failed", ex.getMessage());
  }

  @ExceptionHandler(IllegalArgumentException.class)
  public ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {
    return ProblemDetails.of(HttpStatus.BAD_REQUEST, "Bad Request", "bad-request", ex.getMessage());
  }
}
