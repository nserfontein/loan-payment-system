package com.bancx.lending.loan.infrastructure;

import com.bancx.lending.common.domain.Money;
import com.bancx.lending.loan.domain.Loan;
import com.bancx.lending.loan.domain.LoanId;
import com.bancx.lending.loan.domain.LoanStatus;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "loans")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class LoanJpaEntity {

  @EmbeddedId
  @AttributeOverride(name = "value", column = @Column(name = "loan_id", updatable = false))
  private LoanId loanId;

  @Embedded
  @AttributeOverrides({
    @AttributeOverride(name = "amount", column = @Column(name = "loan_amount")),
    @AttributeOverride(name = "currencyCode", column = @Column(name = "loan_currency"))
  })
  private Money loanAmount;

  private Integer termMonths;

  @Embedded
  @AttributeOverrides({
    @AttributeOverride(name = "amount", column = @Column(name = "current_balance")),
    @AttributeOverride(name = "currencyCode", column = @Column(name = "balance_currency"))
  })
  private Money currentBalance;

  @Enumerated(EnumType.STRING)
  private LoanStatus status;

  @Column(updatable = false)
  private Instant createdAt;

  @Version private Long version;

  static LoanJpaEntity fromDomain(Loan loan) {
    LoanJpaEntity entity = new LoanJpaEntity();
    entity.loanId = loan.getLoanId();
    entity.loanAmount = loan.getLoanAmount();
    entity.termMonths = loan.getTerm().months();
    entity.currentBalance = loan.getCurrentBalance();
    entity.status = loan.getStatus();
    entity.createdAt = loan.getCreatedAt();
    entity.version = loan.getVersion();
    return entity;
  }

  Loan toDomain() {
    return Loan.rehydrate(
        loanId, loanAmount, termMonths, currentBalance, status, createdAt, version);
  }
}
