package com.bancx.lending.loan.domain;

import lombok.Getter;

@Getter
public class LoanNotFoundException extends RuntimeException {

  private final LoanId loanId;

  public LoanNotFoundException(LoanId loanId) {
    super("Loan not found: " + loanId.value());
    this.loanId = loanId;
  }
}
