package com.bancx.lending.common.eventstore;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "domain_events")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DomainEventRecord {

  @Id
  @Column(updatable = false)
  private String eventId;

  @Column(updatable = false)
  private String aggregateType;

  @Column(updatable = false)
  private String aggregateId;

  @Column(updatable = false)
  private long sequenceNumber;

  @Column(updatable = false)
  private String eventType;

  @Column(updatable = false)
  private String payload;

  @Column(updatable = false)
  private Instant occurredAt;

  public DomainEventRecord(
      String aggregateType,
      String aggregateId,
      long sequenceNumber,
      String eventType,
      String payload,
      Instant occurredAt) {
    this.eventId = UUID.randomUUID().toString();
    this.aggregateType = aggregateType;
    this.aggregateId = aggregateId;
    this.sequenceNumber = sequenceNumber;
    this.eventType = eventType;
    this.payload = payload;
    this.occurredAt = occurredAt;
  }
}
