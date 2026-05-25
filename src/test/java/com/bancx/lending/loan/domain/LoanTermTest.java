package com.bancx.lending.loan.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LoanTermTest {

  @Test
  @DisplayName("ofMonths: accepts 1..360")
  void acceptsValidRange() {
    assertThat(LoanTerm.ofMonths(1).months()).isEqualTo(1);
    assertThat(LoanTerm.ofMonths(360).months()).isEqualTo(360);
  }

  @Test
  @DisplayName("ofMonths: rejects non-positive months")
  void rejectsNonPositive() {
    assertThatThrownBy(() -> LoanTerm.ofMonths(0)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> LoanTerm.ofMonths(-1)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("ofMonths: rejects months above 360")
  void rejectsBeyondMax() {
    assertThatThrownBy(() -> LoanTerm.ofMonths(361)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("maturityFrom: adds months at UTC")
  void maturityFromAddsMonths() {
    Instant origination = ZonedDateTime.of(2026, 1, 15, 9, 0, 0, 0, ZoneOffset.UTC).toInstant();
    Instant maturity = LoanTerm.ofMonths(6).maturityFrom(origination);
    assertThat(maturity)
        .isEqualTo(ZonedDateTime.of(2026, 7, 15, 9, 0, 0, 0, ZoneOffset.UTC).toInstant());
  }
}
