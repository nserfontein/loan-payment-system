package com.bancx.lending.common.domain;

import lombok.Getter;

@Getter
public class CurrencyMismatchException extends RuntimeException {

  private final String expectedCurrency;
  private final String actualCurrency;

  public CurrencyMismatchException(String expectedCurrency, String actualCurrency) {
    super("Currency mismatch: expected " + expectedCurrency + " but got " + actualCurrency);
    this.expectedCurrency = expectedCurrency;
    this.actualCurrency = actualCurrency;
  }
}
