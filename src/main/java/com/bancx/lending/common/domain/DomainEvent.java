package com.bancx.lending.common.domain;

import java.time.Instant;

public interface DomainEvent {

  Instant occurredAt();

  String aggregateType();

  String aggregateId();
}
