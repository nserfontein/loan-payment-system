package com.bancx.lending.payment.domain;

import com.bancx.lending.common.domain.Money;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "payments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment {

  @EmbeddedId
  @AttributeOverride(name = "value", column = @Column(name = "payment_id", updatable = false))
  private PaymentId paymentId;

  @Embedded
  @AttributeOverride(name = "value", column = @Column(name = "loan_id", updatable = false))
  private LoanReference loanReference;

  @Embedded
  @AttributeOverrides({
    @AttributeOverride(name = "amount", column = @Column(name = "tender_amount")),
    @AttributeOverride(name = "currencyCode", column = @Column(name = "tender_currency"))
  })
  private Money tender;

  @Column(updatable = false)
  private Instant createdAt;

  public Payment(LoanReference loanReference, Money tender) {
    if (loanReference == null) {
      throw new IllegalArgumentException("loanReference must not be null");
    }
    if (tender == null || tender.isNonPositive()) {
      throw new IllegalArgumentException("tender must be positive");
    }
    this.paymentId = PaymentId.generate();
    this.loanReference = loanReference;
    this.tender = tender;
    this.createdAt = Instant.now();
  }
}
