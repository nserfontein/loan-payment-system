package com.bancx.lending.loan.api;

import com.bancx.lending.common.web.ProblemDetails;
import com.bancx.lending.loan.domain.LoanAlreadySettledException;
import com.bancx.lending.loan.domain.LoanNotFoundException;
import com.bancx.lending.loan.domain.OverpaymentException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class LoanExceptionHandler {

  @ExceptionHandler(LoanNotFoundException.class)
  public ProblemDetail handleLoanNotFound(LoanNotFoundException ex) {
    return ProblemDetails.of(
        HttpStatus.NOT_FOUND, "Loan Not Found", "loan-not-found", ex.getMessage());
  }

  @ExceptionHandler(OverpaymentException.class)
  public ProblemDetail handleOverpayment(OverpaymentException ex) {
    return ProblemDetails.of(HttpStatus.CONFLICT, "Overpayment", "overpayment", ex.getMessage());
  }

  @ExceptionHandler(LoanAlreadySettledException.class)
  public ProblemDetail handleAlreadySettled(LoanAlreadySettledException ex) {
    return ProblemDetails.of(
        HttpStatus.CONFLICT, "Loan Already Settled", "loan-already-settled", ex.getMessage());
  }

  @ExceptionHandler(OptimisticLockingFailureException.class)
  public ProblemDetail handleOptimisticLock(OptimisticLockingFailureException ex) {
    return ProblemDetails.of(
        HttpStatus.CONFLICT,
        "Concurrent Modification",
        "concurrent-modification",
        "The loan was modified concurrently; please retry the payment.");
  }
}
