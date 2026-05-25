package com.bancx.lending.loan.domain;

import com.bancx.lending.common.domain.DomainEvent;
import com.bancx.lending.common.domain.Money;
import java.time.Instant;

public record LoanPaymentAppliedEvent(
    LoanId loanId, Money appliedAmount, Money newBalance, Instant occurredAt)
    implements DomainEvent {

  public static LoanPaymentAppliedEvent from(Loan loan, Money applied) {
    return new LoanPaymentAppliedEvent(
        loan.getLoanId(), applied, loan.getCurrentBalance(), Instant.now());
  }

  @Override
  public String aggregateType() {
    return "Loan";
  }

  @Override
  public String aggregateId() {
    return loanId.value();
  }
}
