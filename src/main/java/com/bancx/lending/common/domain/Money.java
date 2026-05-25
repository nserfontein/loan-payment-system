package com.bancx.lending.common.domain;

import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Embeddable
@Getter
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Money {

  private BigDecimal amount;

  private String currencyCode;

  private Money(BigDecimal amount, Currency currency) {
    Objects.requireNonNull(amount, "amount must not be null");
    Objects.requireNonNull(currency, "currency must not be null");
    int fractionDigits = Math.max(0, currency.getDefaultFractionDigits());
    if (amount.stripTrailingZeros().scale() > fractionDigits) {
      throw new IllegalArgumentException(
          currency.getCurrencyCode()
              + " supports at most "
              + fractionDigits
              + " decimal places, got "
              + amount.toPlainString());
    }
    this.amount = amount.setScale(fractionDigits, RoundingMode.UNNECESSARY);
    this.currencyCode = currency.getCurrencyCode();
  }

  public static Money of(BigDecimal amount, Currency currency) {
    return new Money(amount, currency);
  }

  public static Money of(BigDecimal amount, String currencyCode) {
    return new Money(amount, Currency.getInstance(currencyCode));
  }

  public static Money of(String amount, String currencyCode) {
    return new Money(new BigDecimal(amount), Currency.getInstance(currencyCode));
  }

  public static Money zero(Currency currency) {
    return new Money(BigDecimal.ZERO, currency);
  }

  public static Money zero(String currencyCode) {
    return zero(Currency.getInstance(currencyCode));
  }

  public Currency currency() {
    return Currency.getInstance(currencyCode);
  }

  public Money add(Money other) {
    requireSameCurrency(other);
    return new Money(amount.add(other.amount), currency());
  }

  public Money subtract(Money other) {
    requireSameCurrency(other);
    return new Money(amount.subtract(other.amount), currency());
  }

  public boolean isZero() {
    return amount.signum() == 0;
  }

  public boolean isPositive() {
    return amount.signum() > 0;
  }

  public boolean isNonPositive() {
    return amount.signum() <= 0;
  }

  public boolean isGreaterThan(Money other) {
    requireSameCurrency(other);
    return amount.compareTo(other.amount) > 0;
  }

  private void requireSameCurrency(Money other) {
    if (!Objects.equals(this.currencyCode, other.currencyCode)) {
      throw new CurrencyMismatchException(this.currencyCode, other.currencyCode);
    }
  }

  @Override
  public String toString() {
    return amount + " " + currencyCode;
  }
}
