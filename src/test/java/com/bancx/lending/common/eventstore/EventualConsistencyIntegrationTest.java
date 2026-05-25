package com.bancx.lending.common.eventstore;

import static org.assertj.core.api.Assertions.assertThat;

import com.bancx.lending.common.domain.DomainEvent;
import com.bancx.lending.common.domain.Money;
import com.bancx.lending.loan.api.CreateLoanCommand;
import com.bancx.lending.loan.api.LoanView;
import com.bancx.lending.loan.application.LoanService;
import com.bancx.lending.loan.domain.LoanTerm;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@SpringBootTest
@Import(EventualConsistencyIntegrationTest.FlakyListener.class)
class EventualConsistencyIntegrationTest {

  @Autowired private LoanService loanService;
  @Autowired private IncompleteEventPublications incompletePublications;
  @Autowired private FlakyListener flakyListener;

  @Test
  @DisplayName(
      "aggregate commits despite listener failure; resubmit retries and the listener succeeds")
  void eventuallyConsistentRetry() {
    flakyListener.reset();
    flakyListener.failNextN(1);

    LoanView loan =
        loanService.createLoan(
            new CreateLoanCommand(Money.of("100.00", "ZAR"), LoanTerm.ofMonths(6)));

    assertThat(loan.loanId()).isNotNull();
    assertThat(flakyListener.attempts()).isEqualTo(1);
    assertThat(flakyListener.successes()).isEmpty();

    incompletePublications.resubmitIncompletePublications(p -> true);

    assertThat(flakyListener.attempts()).isEqualTo(2);
    assertThat(flakyListener.successes()).hasSize(1);
    assertThat(flakyListener.successes().get(0).aggregateId()).isEqualTo(loan.loanId().value());
  }

  @Component
  static class FlakyListener {

    private final AtomicInteger failCount = new AtomicInteger(0);
    private final AtomicInteger attemptCount = new AtomicInteger(0);
    private final CopyOnWriteArrayList<DomainEvent> successful = new CopyOnWriteArrayList<>();

    void failNextN(int n) {
      failCount.set(n);
    }

    void reset() {
      failCount.set(0);
      attemptCount.set(0);
      successful.clear();
    }

    int attempts() {
      return attemptCount.get();
    }

    CopyOnWriteArrayList<DomainEvent> successes() {
      return successful;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void handle(DomainEvent event) {
      attemptCount.incrementAndGet();
      if (failCount.getAndDecrement() > 0) {
        throw new RuntimeException("Simulated transient failure");
      }
      successful.add(event);
    }
  }
}
