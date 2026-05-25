package com.bancx.lending.loan.domain;

import com.bancx.lending.common.domain.DomainEvent;
import java.time.Instant;

public record LoanSettledEvent(LoanId loanId, Instant occurredAt) implements DomainEvent {

  public static LoanSettledEvent from(Loan loan) {
    return new LoanSettledEvent(loan.getLoanId(), Instant.now());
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
