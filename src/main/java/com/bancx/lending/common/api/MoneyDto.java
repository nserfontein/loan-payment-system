package com.bancx.lending.common.api;

import com.bancx.lending.common.domain.Money;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;

public record MoneyDto(
    @Schema(example = "1000.00")
        @NotNull(message = "amount must not be null")
        @DecimalMin(value = "0", inclusive = false, message = "amount must be greater than zero")
        @DecimalMax(
            value = "999999999999999.9999",
            message = "amount exceeds the supported maximum (DECIMAL(19,4))")
        BigDecimal amount,
    @Schema(example = "ZAR")
        @NotNull(message = "currency must not be null")
        @Pattern(regexp = "^[A-Z]{3}$", message = "currency must be a 3-letter ISO-4217 code")
        String currency) {

  public Money toMoney() {
    return Money.of(amount, currency);
  }

  public static MoneyDto from(Money money) {
    // JPA's DECIMAL(19,4) scale may differ from the currency's; re-normalize to avoid wire drift.
    Money normalized = Money.of(money.getAmount(), money.getCurrencyCode());
    return new MoneyDto(normalized.getAmount(), normalized.getCurrencyCode());
  }
}
