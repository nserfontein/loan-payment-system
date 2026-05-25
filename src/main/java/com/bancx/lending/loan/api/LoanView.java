package com.bancx.lending.loan.api;

import com.bancx.lending.common.domain.Money;
import com.bancx.lending.loan.domain.Loan;
import com.bancx.lending.loan.domain.LoanId;
import com.bancx.lending.loan.domain.LoanStatus;
import com.bancx.lending.loan.domain.LoanTerm;
import java.time.Instant;

public record LoanView(
    LoanId loanId,
    Money loanAmount,
    LoanTerm term,
    Money currentBalance,
    LoanStatus status,
    Instant createdAt) {

  public static LoanView from(Loan loan) {
    return new LoanView(
        loan.getLoanId(),
        loan.getLoanAmount(),
        loan.getTerm(),
        loan.getCurrentBalance(),
        loan.getStatus(),
        loan.getCreatedAt());
  }
}
