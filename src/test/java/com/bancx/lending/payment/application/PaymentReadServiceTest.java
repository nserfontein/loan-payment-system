package com.bancx.lending.payment.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.bancx.lending.common.domain.Money;
import com.bancx.lending.payment.domain.LoanReference;
import com.bancx.lending.payment.domain.Payment;
import com.bancx.lending.payment.domain.PaymentId;
import com.bancx.lending.payment.domain.PaymentRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentReadServiceTest {

  @Mock private PaymentRepository paymentRepository;

  @InjectMocks private PaymentReadService paymentReadService;

  @Test
  @DisplayName("findById: returns payment when it exists")
  void findByIdReturnsPayment() {
    Payment payment = new Payment(LoanReference.of(UUID.randomUUID()), Money.of("250.00", "ZAR"));
    when(paymentRepository.findByPaymentId(payment.getPaymentId()))
        .thenReturn(Optional.of(payment));

    Optional<Payment> result = paymentReadService.findById(payment.getPaymentId());

    assertThat(result).isPresent();
    assertThat(result.get().getPaymentId()).isEqualTo(payment.getPaymentId());
  }

  @Test
  @DisplayName("findById: returns empty when payment does not exist")
  void findByIdReturnsEmptyWhenMissing() {
    PaymentId missing = PaymentId.generate();
    when(paymentRepository.findByPaymentId(missing)).thenReturn(Optional.empty());

    assertThat(paymentReadService.findById(missing)).isEmpty();
  }

  @Test
  @DisplayName("findByLoanId: returns payments ordered by createdAt")
  void findByLoanIdReturnsPayments() {
    LoanReference loanRef = LoanReference.of(UUID.randomUUID());
    Payment p1 = new Payment(loanRef, Money.of("100.00", "ZAR"));
    Payment p2 = new Payment(loanRef, Money.of("200.00", "ZAR"));
    when(paymentRepository.findByLoanReferenceOrderByCreatedAtAsc(loanRef))
        .thenReturn(List.of(p1, p2));

    List<Payment> result = paymentReadService.findByLoanId(loanRef);

    assertThat(result).hasSize(2);
    assertThat(result.get(0).getTender()).isEqualTo(Money.of("100.00", "ZAR"));
    assertThat(result.get(1).getTender()).isEqualTo(Money.of("200.00", "ZAR"));
  }

  @Test
  @DisplayName("findByLoanId: returns empty list when no payments exist")
  void findByLoanIdReturnsEmptyList() {
    LoanReference loanRef = LoanReference.of(UUID.randomUUID());
    when(paymentRepository.findByLoanReferenceOrderByCreatedAtAsc(loanRef)).thenReturn(List.of());

    assertThat(paymentReadService.findByLoanId(loanRef)).isEmpty();
  }
}
