package com.bancx.lending.loan.domain;

import com.bancx.lending.common.domain.CurrencyMismatchException;
import com.bancx.lending.common.domain.DomainEvent;
import com.bancx.lending.common.domain.Money;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;

@Getter
public class Loan {

  private LoanId loanId;

  private Money loanAmount;

  @Getter(AccessLevel.NONE)
  private Integer termMonths;

  private Money currentBalance;

  private LoanStatus status;

  private Instant createdAt;

  private Long version;

  @Getter(AccessLevel.NONE)
  private final List<DomainEvent> pendingEvents = new ArrayList<>();

  public Loan(Money loanAmount, LoanTerm term) {
    if (loanAmount == null || loanAmount.isNonPositive()) {
      throw new IllegalArgumentException("loanAmount must be positive");
    }
    if (term == null) {
      throw new IllegalArgumentException("term must not be null");
    }
    this.loanId = LoanId.generate();
    this.loanAmount = loanAmount;
    this.termMonths = term.months();
    this.currentBalance = loanAmount;
    this.status = LoanStatus.ACTIVE;
    this.createdAt = Instant.now();
    this.version = null;
    pendingEvents.add(LoanCreatedEvent.from(this));
  }

  private Loan(
      LoanId loanId,
      Money loanAmount,
      Integer termMonths,
      Money currentBalance,
      LoanStatus status,
      Instant createdAt,
      Long version) {
    this.loanId = loanId;
    this.loanAmount = loanAmount;
    this.termMonths = termMonths;
    this.currentBalance = currentBalance;
    this.status = status;
    this.createdAt = createdAt;
    this.version = version;
  }

  // Bypasses constructor invariant checks; intended only for the JPA adapter.
  public static Loan rehydrate(
      LoanId loanId,
      Money loanAmount,
      Integer termMonths,
      Money currentBalance,
      LoanStatus status,
      Instant createdAt,
      Long version) {
    return new Loan(loanId, loanAmount, termMonths, currentBalance, status, createdAt, version);
  }

  public LoanTerm getTerm() {
    return LoanTerm.ofMonths(termMonths);
  }

  public void applyPayment(Money amount) {
    if (amount == null || amount.isNonPositive()) {
      throw new IllegalArgumentException("payment amount must be positive");
    }
    if (!amount.getCurrencyCode().equals(currentBalance.getCurrencyCode())) {
      throw new CurrencyMismatchException(
          currentBalance.getCurrencyCode(), amount.getCurrencyCode());
    }
    if (status == LoanStatus.SETTLED) {
      throw new LoanAlreadySettledException(loanId);
    }
    if (amount.isGreaterThan(currentBalance)) {
      throw new OverpaymentException(loanId, amount, currentBalance);
    }
    this.currentBalance = currentBalance.subtract(amount);
    pendingEvents.add(LoanPaymentAppliedEvent.from(this, amount));
    if (currentBalance.isZero()) {
      this.status = LoanStatus.SETTLED;
      pendingEvents.add(LoanSettledEvent.from(this));
    }
  }

  public List<DomainEvent> pendingEvents() {
    return Collections.unmodifiableList(pendingEvents);
  }

  public List<DomainEvent> drainEvents() {
    List<DomainEvent> drained = List.copyOf(pendingEvents);
    pendingEvents.clear();
    return drained;
  }
}
