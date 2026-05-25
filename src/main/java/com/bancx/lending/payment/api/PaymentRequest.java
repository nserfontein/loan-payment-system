package com.bancx.lending.payment.api;

import com.bancx.lending.common.api.MoneyDto;
import com.bancx.lending.payment.domain.LoanReference;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record PaymentRequest(
    @Schema(example = "550e8400-e29b-41d4-a716-446655440000")
        @NotNull(message = "loanId must not be null")
        LoanReference loanId,
    @NotNull(message = "tender must not be null") @Valid MoneyDto tender) {}
