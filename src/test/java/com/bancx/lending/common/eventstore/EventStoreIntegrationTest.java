package com.bancx.lending.common.eventstore;

import static org.assertj.core.api.Assertions.assertThat;

import com.bancx.lending.common.domain.Money;
import com.bancx.lending.loan.api.CreateLoanCommand;
import com.bancx.lending.loan.api.LoanView;
import com.bancx.lending.loan.application.LoanService;
import com.bancx.lending.loan.domain.LoanTerm;
import com.bancx.lending.payment.api.RecordPaymentCommand;
import com.bancx.lending.payment.application.PaymentService;
import com.bancx.lending.payment.domain.LoanReference;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class EventStoreIntegrationTest {

  @Autowired private LoanService loanService;
  @Autowired private PaymentService paymentService;
  @Autowired private DomainEventRecordRepository eventStore;

  @Test
  @DisplayName("creating a loan persists a LoanCreatedEvent at sequence 0 in the Loan stream")
  void loanCreatedEventPersisted() {
    LoanView loan =
        loanService.createLoan(
            new CreateLoanCommand(Money.of("500.00", "ZAR"), LoanTerm.ofMonths(6)));

    List<DomainEventRecord> stream =
        eventStore.findByAggregateIdOrderBySequenceNumberAsc(loan.loanId().value());

    assertThat(stream).hasSize(1);
    assertThat(stream.get(0).getAggregateType()).isEqualTo("Loan");
    assertThat(stream.get(0).getSequenceNumber()).isEqualTo(0L);
    assertThat(stream.get(0).getEventType()).endsWith("LoanCreatedEvent");
  }

  @Test
  @DisplayName(
      "settling a loan produces three events on the Loan stream (Created, PaymentApplied, Settled) and one on the Payment stream")
  void fullLifecycleStreams() {
    LoanView loan =
        loanService.createLoan(
            new CreateLoanCommand(Money.of("100.00", "ZAR"), LoanTerm.ofMonths(6)));
    paymentService.recordPayment(
        new RecordPaymentCommand(
            LoanReference.of(loan.loanId().value()), Money.of("100.00", "ZAR"), Optional.empty()));

    List<DomainEventRecord> loanStream =
        eventStore.findByAggregateIdOrderBySequenceNumberAsc(loan.loanId().value());
    assertThat(loanStream).hasSize(3);
    assertThat(loanStream)
        .extracting(DomainEventRecord::getEventType)
        .anyMatch(t -> t.endsWith("LoanCreatedEvent"))
        .anyMatch(t -> t.endsWith("LoanPaymentAppliedEvent"))
        .anyMatch(t -> t.endsWith("LoanSettledEvent"));
    assertThat(loanStream)
        .extracting(DomainEventRecord::getSequenceNumber)
        .containsExactly(0L, 1L, 2L);

    List<DomainEventRecord> all = eventStore.findAll();
    assertThat(all)
        .filteredOn(r -> r.getAggregateType().equals("Payment"))
        .extracting(DomainEventRecord::getEventType)
        .anyMatch(t -> t.endsWith("PaymentRecordedEvent"));
  }

  @Test
  @DisplayName(
      "partial payments grow the Loan stream with LoanPaymentAppliedEvent rows; no settled event until the loan closes")
  void partialPaymentsAppendToLoanStream() {
    LoanView loan =
        loanService.createLoan(
            new CreateLoanCommand(Money.of("300.00", "ZAR"), LoanTerm.ofMonths(6)));
    paymentService.recordPayment(
        new RecordPaymentCommand(
            LoanReference.of(loan.loanId().value()), Money.of("100.00", "ZAR"), Optional.empty()));
    paymentService.recordPayment(
        new RecordPaymentCommand(
            LoanReference.of(loan.loanId().value()), Money.of("100.00", "ZAR"), Optional.empty()));

    List<DomainEventRecord> loanStream =
        eventStore.findByAggregateIdOrderBySequenceNumberAsc(loan.loanId().value());
    assertThat(loanStream).hasSize(3);
    assertThat(loanStream)
        .extracting(DomainEventRecord::getEventType)
        .containsExactly(
            loanStream.get(0).getEventType(),
            loanStream.get(1).getEventType(),
            loanStream.get(2).getEventType());
    assertThat(loanStream.get(0).getEventType()).endsWith("LoanCreatedEvent");
    assertThat(loanStream.get(1).getEventType()).endsWith("LoanPaymentAppliedEvent");
    assertThat(loanStream.get(2).getEventType()).endsWith("LoanPaymentAppliedEvent");
    assertThat(loanStream)
        .extracting(DomainEventRecord::getEventType)
        .noneMatch(t -> t.endsWith("LoanSettledEvent"));
    assertThat(loanStream)
        .extracting(DomainEventRecord::getSequenceNumber)
        .containsExactly(0L, 1L, 2L);
  }
}
