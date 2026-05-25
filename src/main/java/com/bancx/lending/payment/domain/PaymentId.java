package com.bancx.lending.payment.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public record PaymentId(String value) implements Serializable {

  public PaymentId {
    Objects.requireNonNull(value, "PaymentId value must not be null");
    UUID.fromString(value);
  }

  public static PaymentId generate() {
    return new PaymentId(UUID.randomUUID().toString());
  }

  public static PaymentId of(UUID uuid) {
    return new PaymentId(uuid.toString());
  }

  public static PaymentId of(String value) {
    return new PaymentId(value);
  }

  public UUID asUuid() {
    return UUID.fromString(value);
  }

  @JsonCreator
  public static PaymentId fromJson(String value) {
    return new PaymentId(value);
  }

  @JsonValue
  public String asString() {
    return value;
  }
}
