package com.bancx.lending.loan.application;

import com.bancx.lending.loan.api.CreateLoanCommand;
import com.bancx.lending.loan.api.LoanView;
import com.bancx.lending.loan.domain.Loan;
import com.bancx.lending.loan.domain.LoanRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LoanService {

  private final LoanRepository loanRepository;

  @Transactional
  public LoanView createLoan(CreateLoanCommand command) {
    Loan loan = new Loan(command.loanAmount(), command.term());
    loanRepository.save(loan);
    return LoanView.from(loan);
  }
}
