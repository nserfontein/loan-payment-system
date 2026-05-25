package com.bancx.lending.payment.infrastructure;

import com.bancx.lending.payment.domain.Payment;
import com.bancx.lending.payment.domain.PaymentId;
import com.bancx.lending.payment.domain.PaymentRepository;
import org.springframework.data.jpa.repository.JpaRepository;

interface PaymentJpaRepository extends PaymentRepository, JpaRepository<Payment, PaymentId> {}
