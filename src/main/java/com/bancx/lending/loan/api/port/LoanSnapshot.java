package com.bancx.lending.loan.api.port;

import com.bancx.lending.common.domain.Money;
import com.bancx.lending.loan.domain.Loan;
import java.util.UUID;

public record LoanSnapshot(UUID loanId, Money outstandingBalance, String status) {

  public static LoanSnapshot from(Loan loan) {
    return new LoanSnapshot(
        loan.getLoanId().asUuid(), loan.getCurrentBalance(), loan.getStatus().name());
  }
}
