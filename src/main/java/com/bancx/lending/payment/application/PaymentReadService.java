package com.bancx.lending.payment.application;

import com.bancx.lending.payment.domain.LoanReference;
import com.bancx.lending.payment.domain.Payment;
import com.bancx.lending.payment.domain.PaymentId;
import com.bancx.lending.payment.domain.PaymentRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PaymentReadService {

  private final PaymentRepository paymentRepository;

  @Transactional(readOnly = true)
  public Optional<Payment> findById(PaymentId paymentId) {
    return paymentRepository.findByPaymentId(paymentId);
  }

  @Transactional(readOnly = true)
  public List<Payment> findByLoanId(LoanReference loanReference) {
    return paymentRepository.findByLoanReferenceOrderByCreatedAtAsc(loanReference);
  }
}
