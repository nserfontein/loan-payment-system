package com.bancx.lending.payment.api;

import com.bancx.lending.common.domain.Money;
import com.bancx.lending.payment.domain.LoanReference;
import java.util.Optional;

public record RecordPaymentCommand(
    LoanReference loanReference, Money tender, Optional<String> idempotencyKey) {}
