package com.bancx.lending.payment.domain;

import com.bancx.lending.common.domain.DomainEvent;
import com.bancx.lending.common.domain.Money;
import java.time.Instant;

public record PaymentRecordedEvent(
    PaymentId paymentId, LoanReference loanReference, Money tender, Instant occurredAt)
    implements DomainEvent {

  public static PaymentRecordedEvent from(Payment payment) {
    return new PaymentRecordedEvent(
        payment.getPaymentId(), payment.getLoanReference(), payment.getTender(), Instant.now());
  }

  @Override
  public String aggregateType() {
    return "Payment";
  }

  @Override
  public String aggregateId() {
    return paymentId.value();
  }
}
