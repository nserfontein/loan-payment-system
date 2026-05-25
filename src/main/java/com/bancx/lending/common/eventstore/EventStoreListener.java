package com.bancx.lending.common.eventstore;

import com.bancx.lending.common.domain.DomainEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class EventStoreListener {

  private final DomainEventRecordRepository repository;
  private final ObjectMapper objectMapper;

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void persist(DomainEvent event) {
    try {
      String payload = objectMapper.writeValueAsString(event);
      long nextSequence = repository.maxSequenceFor(event.aggregateId()) + 1;
      DomainEventRecord record =
          new DomainEventRecord(
              event.aggregateType(),
              event.aggregateId(),
              nextSequence,
              event.getClass().getName(),
              payload,
              event.occurredAt());
      repository.save(record);
    } catch (JacksonException e) {
      throw new EventSerializationException(event, e);
    }
  }

  public static class EventSerializationException extends RuntimeException {
    public EventSerializationException(DomainEvent event, Throwable cause) {
      super("Failed to serialise event " + event.getClass().getName(), cause);
    }
  }
}
