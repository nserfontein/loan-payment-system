package com.bancx.lending.loan.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bancx.lending.common.domain.CurrencyMismatchException;
import com.bancx.lending.common.domain.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LoanTest {

  private static Money zar(String amount) {
    return Money.of(amount, "ZAR");
  }

  @Test
  @DisplayName("constructor: creates ACTIVE loan with currentBalance == loanAmount")
  void createsActiveLoan() {
    Loan loan = new Loan(zar("10000.00"), LoanTerm.ofMonths(12));

    assertThat(loan.getLoanId()).isNotNull();
    assertThat(loan.getLoanAmount()).isEqualTo(zar("10000.00"));
    assertThat(loan.getTerm()).isEqualTo(LoanTerm.ofMonths(12));
    assertThat(loan.getCurrentBalance()).isEqualTo(zar("10000.00"));
    assertThat(loan.getStatus()).isEqualTo(LoanStatus.ACTIVE);
    assertThat(loan.getCreatedAt()).isNotNull();
  }

  @Test
  @DisplayName("constructor: rejects non-positive amount")
  void rejectsNonPositiveAmount() {
    assertThatThrownBy(() -> new Loan(Money.zero("ZAR"), LoanTerm.ofMonths(12)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new Loan(zar("-1"), LoanTerm.ofMonths(12)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new Loan(null, LoanTerm.ofMonths(12)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("constructor: rejects null term")
  void rejectsNullTerm() {
    assertThatThrownBy(() -> new Loan(zar("100.00"), null))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("applyPayment: partial payment reduces balance and leaves status ACTIVE")
  void partialPaymentReducesBalance() {
    Loan loan = new Loan(zar("10000.00"), LoanTerm.ofMonths(12));

    loan.applyPayment(zar("3000.00"));

    assertThat(loan.getCurrentBalance()).isEqualTo(zar("7000.00"));
    assertThat(loan.getStatus()).isEqualTo(LoanStatus.ACTIVE);
  }

  @Test
  @DisplayName("applyPayment: exact balance payment transitions loan to SETTLED")
  void exactBalancePaymentSettlesLoan() {
    Loan loan = new Loan(zar("10000.00"), LoanTerm.ofMonths(12));

    loan.applyPayment(zar("10000.00"));

    assertThat(loan.getCurrentBalance().isZero()).isTrue();
    assertThat(loan.getStatus()).isEqualTo(LoanStatus.SETTLED);
  }

  @Test
  @DisplayName(
      "applyPayment: multiple payments accumulate correctly and settle when balance hits zero")
  void multiplePaymentsAccumulateAndSettle() {
    Loan loan = new Loan(zar("1000.00"), LoanTerm.ofMonths(6));

    loan.applyPayment(zar("250.00"));
    loan.applyPayment(zar("250.00"));
    loan.applyPayment(zar("250.00"));
    assertThat(loan.getStatus()).isEqualTo(LoanStatus.ACTIVE);

    loan.applyPayment(zar("250.00"));
    assertThat(loan.getCurrentBalance().isZero()).isTrue();
    assertThat(loan.getStatus()).isEqualTo(LoanStatus.SETTLED);
  }

  @Test
  @DisplayName("applyPayment: overpayment raises OverpaymentException with no state change")
  void overpaymentThrows() {
    Loan loan = new Loan(zar("100.00"), LoanTerm.ofMonths(6));

    assertThatThrownBy(() -> loan.applyPayment(zar("100.01")))
        .isInstanceOf(OverpaymentException.class);

    assertThat(loan.getCurrentBalance()).isEqualTo(zar("100.00"));
    assertThat(loan.getStatus()).isEqualTo(LoanStatus.ACTIVE);
  }

  @Test
  @DisplayName("applyPayment: payment on SETTLED loan raises LoanAlreadySettledException")
  void paymentOnSettledLoanThrows() {
    Loan loan = new Loan(zar("100.00"), LoanTerm.ofMonths(6));
    loan.applyPayment(zar("100.00"));
    assertThat(loan.getStatus()).isEqualTo(LoanStatus.SETTLED);

    assertThatThrownBy(() -> loan.applyPayment(zar("1.00")))
        .isInstanceOf(LoanAlreadySettledException.class);
  }

  @Test
  @DisplayName(
      "applyPayment: cross-currency tender raises CurrencyMismatchException carrying the LOAN'S currency as expected (not the tender's)")
  void crossCurrencyTenderReportsLoanCurrencyAsExpected() {
    Loan loan = new Loan(zar("100.00"), LoanTerm.ofMonths(6));

    assertThatThrownBy(() -> loan.applyPayment(Money.of("10.00", "USD")))
        .isInstanceOfSatisfying(
            CurrencyMismatchException.class,
            ex -> {
              assertThat(ex.getExpectedCurrency()).isEqualTo("ZAR");
              assertThat(ex.getActualCurrency()).isEqualTo("USD");
            });
  }

  @Test
  @DisplayName("applyPayment: rejects non-positive amount")
  void paymentRejectsNonPositiveAmount() {
    Loan loan = new Loan(zar("100.00"), LoanTerm.ofMonths(6));

    assertThatThrownBy(() -> loan.applyPayment(Money.zero("ZAR")))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> loan.applyPayment(zar("-1")))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> loan.applyPayment(null)).isInstanceOf(IllegalArgumentException.class);
  }
}
