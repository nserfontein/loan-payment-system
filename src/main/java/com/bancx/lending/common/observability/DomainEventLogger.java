package com.bancx.lending.common.observability;

import com.bancx.lending.common.domain.DomainEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@Slf4j
public class DomainEventLogger {

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void on(DomainEvent event) {
    log.info("{} at={} payload={}", event.getClass().getSimpleName(), event.occurredAt(), event);
  }
}
