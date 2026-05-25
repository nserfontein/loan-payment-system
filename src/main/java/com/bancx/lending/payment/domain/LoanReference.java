package com.bancx.lending.payment.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public record LoanReference(String value) implements Serializable {

  public LoanReference {
    Objects.requireNonNull(value, "LoanReference value must not be null");
    UUID.fromString(value);
  }

  public static LoanReference of(UUID uuid) {
    return new LoanReference(uuid.toString());
  }

  public static LoanReference of(String value) {
    return new LoanReference(value);
  }

  public UUID asUuid() {
    return UUID.fromString(value);
  }

  @JsonCreator
  public static LoanReference fromJson(String value) {
    return new LoanReference(value);
  }

  @JsonValue
  public String asString() {
    return value;
  }
}
