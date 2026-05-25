package com.bancx.lending.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bancx.lending.common.domain.Money;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PaymentTest {

  @Test
  @DisplayName("constructor: builds a payment with generated id and createdAt")
  void buildsValidPayment() {
    LoanReference loanRef = LoanReference.of(UUID.randomUUID());

    Payment payment = new Payment(loanRef, Money.of("250.00", "ZAR"));

    assertThat(payment.getPaymentId()).isNotNull();
    assertThat(payment.getLoanReference()).isEqualTo(loanRef);
    assertThat(payment.getTender()).isEqualTo(Money.of("250.00", "ZAR"));
    assertThat(payment.getCreatedAt()).isNotNull();
  }

  @Test
  @DisplayName("constructor: rejects null loanReference")
  void rejectsNullLoanReference() {
    assertThatThrownBy(() -> new Payment(null, Money.of("100.00", "ZAR")))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("constructor: rejects non-positive tender")
  void rejectsNonPositiveTender() {
    LoanReference loanRef = LoanReference.of(UUID.randomUUID());
    assertThatThrownBy(() -> new Payment(loanRef, Money.zero("ZAR")))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new Payment(loanRef, Money.of("-1", "ZAR")))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new Payment(loanRef, null))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
