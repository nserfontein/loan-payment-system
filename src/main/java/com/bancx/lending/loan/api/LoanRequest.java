package com.bancx.lending.loan.api;

import com.bancx.lending.common.api.MoneyDto;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record LoanRequest(
    @NotNull(message = "loanAmount must not be null") @Valid MoneyDto loanAmount,
    @Schema(example = "12")
        @NotNull(message = "termMonths must not be null")
        @Positive(message = "termMonths must be positive")
        @Max(value = 360, message = "termMonths must be at most 360")
        Integer termMonths) {}
