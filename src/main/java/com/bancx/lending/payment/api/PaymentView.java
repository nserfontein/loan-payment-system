package com.bancx.lending.payment.api;

import com.bancx.lending.common.api.MoneyDto;
import com.bancx.lending.payment.domain.Payment;
import java.time.Instant;
import java.util.UUID;

public record PaymentView(UUID paymentId, UUID loanId, MoneyDto tender, Instant createdAt) {

  public static PaymentView from(Payment payment) {
    return new PaymentView(
        payment.getPaymentId().asUuid(),
        payment.getLoanReference().asUuid(),
        MoneyDto.from(payment.getTender()),
        payment.getCreatedAt());
  }
}
