package com.bancx.lending.common.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.bancx.lending.loan.api.CreateLoanCommand;
import com.bancx.lending.loan.api.LoanView;
import com.bancx.lending.loan.application.LoanService;
import com.bancx.lending.loan.domain.LoanCreatedEvent;
import com.bancx.lending.loan.domain.LoanPaymentAppliedEvent;
import com.bancx.lending.loan.domain.LoanSettledEvent;
import com.bancx.lending.loan.domain.LoanTerm;
import com.bancx.lending.payment.api.RecordPaymentCommand;
import com.bancx.lending.payment.application.PaymentService;
import com.bancx.lending.payment.domain.LoanReference;
import com.bancx.lending.payment.domain.PaymentRecordedEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@SpringBootTest
@Import(DomainEventPublicationTest.TestEventRecorder.class)
class DomainEventPublicationTest {

  @Autowired private LoanService loanService;
  @Autowired private PaymentService paymentService;
  @Autowired private TestEventRecorder recorder;

  @Test
  @DisplayName("LoanCreatedEvent is published when a loan is created")
  void loanCreatedEventIsPublished() {
    recorder.clear();

    LoanView loan =
        loanService.createLoan(
            new CreateLoanCommand(Money.of("500.00", "ZAR"), LoanTerm.ofMonths(6)));

    assertThat(recorder.loanCreatedEvents())
        .anySatisfy(e -> assertThat(e.loanId()).isEqualTo(loan.loanId()));
  }

  @Test
  @DisplayName(
      "PaymentRecordedEvent, LoanPaymentAppliedEvent, and LoanSettledEvent are published when a loan is settled")
  void settlementEventsPublished() {
    recorder.clear();
    LoanView loan =
        loanService.createLoan(
            new CreateLoanCommand(Money.of("100.00", "ZAR"), LoanTerm.ofMonths(6)));

    paymentService.recordPayment(
        new RecordPaymentCommand(
            LoanReference.of(loan.loanId().value()), Money.of("100.00", "ZAR"), Optional.empty()));

    assertThat(recorder.paymentRecordedEvents())
        .anySatisfy(e -> assertThat(e.loanReference().value()).isEqualTo(loan.loanId().value()));
    assertThat(recorder.loanPaymentAppliedEvents())
        .anySatisfy(
            e -> {
              assertThat(e.loanId()).isEqualTo(loan.loanId());
              assertThat(e.appliedAmount()).isEqualTo(Money.of("100.00", "ZAR"));
              assertThat(e.newBalance()).isEqualTo(Money.of("0.00", "ZAR"));
            });
    assertThat(recorder.loanSettledEvents())
        .anySatisfy(e -> assertThat(e.loanId()).isEqualTo(loan.loanId()));
  }

  @Test
  @DisplayName(
      "LoanPaymentAppliedEvent fires on partial payments too, with the new balance after the tender")
  void partialPaymentEmitsAppliedEventWithoutSettled() {
    recorder.clear();
    LoanView loan =
        loanService.createLoan(
            new CreateLoanCommand(Money.of("300.00", "ZAR"), LoanTerm.ofMonths(6)));

    paymentService.recordPayment(
        new RecordPaymentCommand(
            LoanReference.of(loan.loanId().value()), Money.of("100.00", "ZAR"), Optional.empty()));

    assertThat(recorder.loanPaymentAppliedEvents())
        .anySatisfy(
            e -> {
              assertThat(e.loanId()).isEqualTo(loan.loanId());
              assertThat(e.appliedAmount()).isEqualTo(Money.of("100.00", "ZAR"));
              assertThat(e.newBalance()).isEqualTo(Money.of("200.00", "ZAR"));
            });
    assertThat(recorder.loanSettledEvents())
        .noneSatisfy(e -> assertThat(e.loanId()).isEqualTo(loan.loanId()));
  }

  @Component
  static class TestEventRecorder {
    private final List<LoanCreatedEvent> loanCreated = new CopyOnWriteArrayList<>();
    private final List<LoanPaymentAppliedEvent> loanPaymentApplied = new CopyOnWriteArrayList<>();
    private final List<LoanSettledEvent> loanSettled = new CopyOnWriteArrayList<>();
    private final List<PaymentRecordedEvent> paymentRecorded = new CopyOnWriteArrayList<>();

    @EventListener
    public void on(LoanCreatedEvent e) {
      loanCreated.add(e);
    }

    @EventListener
    public void on(LoanPaymentAppliedEvent e) {
      loanPaymentApplied.add(e);
    }

    @EventListener
    public void on(LoanSettledEvent e) {
      loanSettled.add(e);
    }

    @EventListener
    public void on(PaymentRecordedEvent e) {
      paymentRecorded.add(e);
    }

    List<LoanCreatedEvent> loanCreatedEvents() {
      return new ArrayList<>(loanCreated);
    }

    List<LoanPaymentAppliedEvent> loanPaymentAppliedEvents() {
      return new ArrayList<>(loanPaymentApplied);
    }

    List<LoanSettledEvent> loanSettledEvents() {
      return new ArrayList<>(loanSettled);
    }

    List<PaymentRecordedEvent> paymentRecordedEvents() {
      return new ArrayList<>(paymentRecorded);
    }

    void clear() {
      loanCreated.clear();
      loanPaymentApplied.clear();
      loanSettled.clear();
      paymentRecorded.clear();
    }
  }
}
