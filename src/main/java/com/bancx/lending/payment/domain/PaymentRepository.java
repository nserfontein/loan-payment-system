package com.bancx.lending.payment.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.NoRepositoryBean;

@NoRepositoryBean
public interface PaymentRepository extends CrudRepository<Payment, PaymentId> {

  default Optional<Payment> findByPaymentId(PaymentId paymentId) {
    return findById(paymentId);
  }

  List<Payment> findByLoanReferenceOrderByCreatedAtAsc(LoanReference loanReference);
}
