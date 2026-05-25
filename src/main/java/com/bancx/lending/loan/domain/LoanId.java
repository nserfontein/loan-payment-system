package com.bancx.lending.loan.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

// Wraps String (not UUID) so @EmbeddedId maps to VARCHAR without @Convert (forbidden on @Id by JPA
// spec).
@Embeddable
public record LoanId(String value) implements Serializable {

  public LoanId {
    Objects.requireNonNull(value, "LoanId value must not be null");
    UUID.fromString(value);
  }

  public static LoanId generate() {
    return new LoanId(UUID.randomUUID().toString());
  }

  public static LoanId of(UUID uuid) {
    return new LoanId(uuid.toString());
  }

  public static LoanId of(String value) {
    return new LoanId(value);
  }

  public UUID asUuid() {
    return UUID.fromString(value);
  }

  @JsonCreator
  public static LoanId fromJson(String value) {
    return new LoanId(value);
  }

  @JsonValue
  public String asString() {
    return value;
  }
}
