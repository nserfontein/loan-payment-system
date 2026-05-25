package com.bancx.lending.loan.domain;

import com.bancx.lending.common.domain.Money;
import lombok.Getter;

@Getter
public class OverpaymentException extends RuntimeException {

  private final LoanId loanId;
  private final Money paymentAmount;
  private final Money remainingBalance;

  public OverpaymentException(LoanId loanId, Money paymentAmount, Money remainingBalance) {
    super(
        "Payment amount "
            + paymentAmount
            + " exceeds remaining balance "
            + remainingBalance
            + " for loan "
            + loanId.value());
    this.loanId = loanId;
    this.paymentAmount = paymentAmount;
    this.remainingBalance = remainingBalance;
  }
}
