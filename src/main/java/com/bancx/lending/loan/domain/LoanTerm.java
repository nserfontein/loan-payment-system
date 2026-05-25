package com.bancx.lending.loan.domain;

import java.time.Instant;
import java.time.ZoneOffset;

public record LoanTerm(int months) {

  public static final int MAX_MONTHS = 360;

  public LoanTerm {
    if (months <= 0) {
      throw new IllegalArgumentException("termMonths must be positive, got " + months);
    }
    if (months > MAX_MONTHS) {
      throw new IllegalArgumentException(
          "termMonths must be at most " + MAX_MONTHS + ", got " + months);
    }
  }

  public static LoanTerm ofMonths(int months) {
    return new LoanTerm(months);
  }

  public Instant maturityFrom(Instant origination) {
    return origination.atOffset(ZoneOffset.UTC).plusMonths(months).toInstant();
  }
}
