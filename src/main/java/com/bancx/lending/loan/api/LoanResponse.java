package com.bancx.lending.loan.api;

import com.bancx.lending.common.api.MoneyDto;
import java.time.Instant;
import java.util.UUID;

public record LoanResponse(
    UUID loanId,
    MoneyDto loanAmount,
    Integer termMonths,
    MoneyDto currentBalance,
    String status,
    Instant createdAt) {

  public static LoanResponse from(LoanView view) {
    return new LoanResponse(
        view.loanId().asUuid(),
        MoneyDto.from(view.loanAmount()),
        view.term().months(),
        MoneyDto.from(view.currentBalance()),
        view.status().name(),
        view.createdAt());
  }
}
