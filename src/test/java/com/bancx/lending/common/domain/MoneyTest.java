package com.bancx.lending.common.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MoneyTest {

  @Test
  @DisplayName("of: normalises scale to the currency's default fraction digits")
  void normalisesScalePerCurrency() {
    assertThat(Money.of(new BigDecimal("100"), "ZAR").getAmount()).isEqualByComparingTo("100.00");
    assertThat(Money.of(new BigDecimal("100"), "JPY").getAmount()).isEqualByComparingTo("100");
    assertThat(Money.of(new BigDecimal("100"), "BHD").getAmount()).isEqualByComparingTo("100.000");
  }

  @Test
  @DisplayName("of: rejects amounts with more decimal places than the currency allows")
  void rejectsExcessDecimalPlaces() {
    assertThatThrownBy(() -> Money.of("10.005", "USD"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("USD supports at most 2 decimal places");
    assertThatThrownBy(() -> Money.of("999.999", "ZAR"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("ZAR supports at most 2 decimal places");
  }

  @Test
  @DisplayName("of: accepts trailing zeros beyond the currency's scale")
  void acceptsTrailingZeros() {
    assertThat(Money.of("10.500", "USD").getAmount()).isEqualByComparingTo("10.50");
    assertThat(Money.of("100.0000", "ZAR").getAmount()).isEqualByComparingTo("100.00");
  }

  @Test
  @DisplayName("equals: same amount + currency are equal regardless of input scale")
  void equalsByValue() {
    assertThat(Money.of("100.00", "ZAR")).isEqualTo(Money.of(new BigDecimal("100"), "ZAR"));
    assertThat(Money.of("100.00", "ZAR").hashCode()).isEqualTo(Money.of("100", "ZAR").hashCode());
  }

  @Test
  @DisplayName("equals: same amount but different currency are NOT equal")
  void differentCurrenciesNotEqual() {
    assertThat(Money.of("100.00", "ZAR")).isNotEqualTo(Money.of("100.00", "USD"));
  }

  @Test
  @DisplayName("subtract: same currency reduces amount")
  void subtractsAmount() {
    Money result = Money.of("100.00", "ZAR").subtract(Money.of("30.00", "ZAR"));
    assertThat(result).isEqualTo(Money.of("70.00", "ZAR"));
  }

  @Test
  @DisplayName("add: same currency sums amount")
  void addsAmount() {
    Money result = Money.of("100.00", "ZAR").add(Money.of("30.00", "ZAR"));
    assertThat(result).isEqualTo(Money.of("130.00", "ZAR"));
  }

  @Test
  @DisplayName("subtract: different currencies throws CurrencyMismatchException")
  void subtractRejectsCrossCurrency() {
    assertThatThrownBy(() -> Money.of("100.00", "ZAR").subtract(Money.of("30.00", "USD")))
        .isInstanceOf(CurrencyMismatchException.class);
  }

  @Test
  @DisplayName("add: different currencies throws CurrencyMismatchException")
  void addRejectsCrossCurrency() {
    assertThatThrownBy(() -> Money.of("100.00", "ZAR").add(Money.of("30.00", "USD")))
        .isInstanceOf(CurrencyMismatchException.class);
  }

  @Test
  @DisplayName("isGreaterThan: different currencies throws CurrencyMismatchException")
  void compareRejectsCrossCurrency() {
    assertThatThrownBy(() -> Money.of("100.00", "ZAR").isGreaterThan(Money.of("30.00", "USD")))
        .isInstanceOf(CurrencyMismatchException.class);
  }

  @Test
  @DisplayName("isZero / isPositive / isNonPositive: predicates reflect amount sign")
  void predicates() {
    assertThat(Money.zero("ZAR").isZero()).isTrue();
    assertThat(Money.of("0.00", "ZAR").isZero()).isTrue();
    assertThat(Money.of("1", "ZAR").isPositive()).isTrue();
    assertThat(Money.of("0", "ZAR").isNonPositive()).isTrue();
    assertThat(Money.of("-1", "ZAR").isNonPositive()).isTrue();
  }

  @Test
  @DisplayName("isGreaterThan: strict comparison within currency")
  void greaterThan() {
    assertThat(Money.of("100", "ZAR").isGreaterThan(Money.of("99", "ZAR"))).isTrue();
    assertThat(Money.of("100", "ZAR").isGreaterThan(Money.of("100", "ZAR"))).isFalse();
  }

  @Test
  @DisplayName("of: rejects unknown currency code")
  void rejectsUnknownCurrency() {
    assertThatThrownBy(() -> Money.of("1.00", "XYZ")).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("of: rejects null amount")
  void rejectsNullAmount() {
    assertThatThrownBy(() -> Money.of((BigDecimal) null, "ZAR"))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  @DisplayName("toString includes amount and currency code")
  void toStringFormatted() {
    assertThat(Money.of("123.45", "ZAR").toString()).contains("123.45").contains("ZAR");
  }
}
