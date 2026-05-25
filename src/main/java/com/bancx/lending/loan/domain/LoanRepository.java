package com.bancx.lending.loan.domain;

import java.util.List;
import java.util.Optional;

public interface LoanRepository {

  Optional<Loan> findByLoanId(LoanId loanId);

  List<Loan> findAll();

  void save(Loan loan);
}
