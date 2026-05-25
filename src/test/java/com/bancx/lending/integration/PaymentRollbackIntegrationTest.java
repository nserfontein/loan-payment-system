package com.bancx.lending.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bancx.lending.common.domain.Money;
import com.bancx.lending.common.eventstore.DomainEventRecordRepository;
import com.bancx.lending.loan.api.CreateLoanCommand;
import com.bancx.lending.loan.api.LoanView;
import com.bancx.lending.loan.application.LoanService;
import com.bancx.lending.loan.domain.LoanTerm;
import com.bancx.lending.loan.domain.OverpaymentException;
import com.bancx.lending.payment.api.RecordPaymentCommand;
import com.bancx.lending.payment.application.PaymentService;
import com.bancx.lending.payment.domain.LoanReference;
import com.bancx.lending.payment.domain.PaymentRepository;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class PaymentRollbackIntegrationTest {

  @Autowired private LoanService loanService;
  @Autowired private PaymentService paymentService;
  @Autowired private PaymentRepository paymentRepository;
  @Autowired private DomainEventRecordRepository eventStore;

  @Test
  @DisplayName("overpayment rolls back the Payment row and the PaymentRecordedEvent row")
  void overpaymentRollsBackPaymentAndEvent() {
    LoanView loan =
        loanService.createLoan(
            new CreateLoanCommand(Money.of("100.00", "ZAR"), LoanTerm.ofMonths(6)));

    long paymentsBefore = paymentRepository.count();
    long eventsBefore = eventStore.count();

    assertThatThrownBy(
            () ->
                paymentService.recordPayment(
                    new RecordPaymentCommand(
                        LoanReference.of(loan.loanId().value()),
                        Money.of("999.00", "ZAR"),
                        Optional.empty())))
        .isInstanceOf(OverpaymentException.class);

    assertThat(paymentRepository.count()).isEqualTo(paymentsBefore);
    assertThat(eventStore.count()).isEqualTo(eventsBefore);
  }
}
