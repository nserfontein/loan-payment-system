package com.bancx.lending.loan.domain;

import lombok.Getter;

@Getter
public class LoanAlreadySettledException extends RuntimeException {

  private final LoanId loanId;

  public LoanAlreadySettledException(LoanId loanId) {
    super("Loan already settled: " + loanId.value());
    this.loanId = loanId;
  }
}
