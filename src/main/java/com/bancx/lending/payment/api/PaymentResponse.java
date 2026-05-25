package com.bancx.lending.payment.api;

import com.bancx.lending.common.api.MoneyDto;
import com.bancx.lending.common.domain.Money;
import com.bancx.lending.payment.domain.Payment;
import java.time.Instant;
import java.util.UUID;

public record PaymentResponse(
    UUID paymentId,
    UUID loanId,
    MoneyDto tender,
    MoneyDto remainingBalance,
    String loanStatus,
    Instant createdAt) {

  public static PaymentResponse of(Payment payment, Money remainingBalance, String loanStatus) {
    return new PaymentResponse(
        payment.getPaymentId().asUuid(),
        payment.getLoanReference().asUuid(),
        MoneyDto.from(payment.getTender()),
        MoneyDto.from(remainingBalance),
        loanStatus,
        payment.getCreatedAt());
  }
}
