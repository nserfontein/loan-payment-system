package com.bancx.lending.loan.application;

import com.bancx.lending.common.domain.Money;
import com.bancx.lending.loan.api.port.LoanCommandPort;
import com.bancx.lending.loan.api.port.LoanSnapshot;
import com.bancx.lending.loan.domain.Loan;
import com.bancx.lending.loan.domain.LoanId;
import com.bancx.lending.loan.domain.LoanNotFoundException;
import com.bancx.lending.loan.domain.LoanRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LoanCommandService implements LoanCommandPort {

  private final LoanRepository loanRepository;

  @Override
  @Transactional
  public LoanSnapshot applyPayment(UUID loanId, Money tender) {
    LoanId typedId = LoanId.of(loanId);
    Loan loan =
        loanRepository.findByLoanId(typedId).orElseThrow(() -> new LoanNotFoundException(typedId));
    loan.applyPayment(tender);
    loanRepository.save(loan);
    return LoanSnapshot.from(loan);
  }
}
