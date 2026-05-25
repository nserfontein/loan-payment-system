package com.bancx.lending.loan.infrastructure;

import com.bancx.lending.loan.domain.LoanId;
import org.springframework.data.jpa.repository.JpaRepository;

interface LoanJpaRepository extends JpaRepository<LoanJpaEntity, LoanId> {}
