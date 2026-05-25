package com.bancx.lending.loan.domain;

import com.bancx.lending.common.domain.DomainEvent;
import com.bancx.lending.common.domain.Money;
import java.time.Instant;

public record LoanCreatedEvent(LoanId loanId, Money loanAmount, LoanTerm term, Instant occurredAt)
    implements DomainEvent {

  public static LoanCreatedEvent from(Loan loan) {
    return new LoanCreatedEvent(
        loan.getLoanId(), loan.getLoanAmount(), loan.getTerm(), Instant.now());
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
