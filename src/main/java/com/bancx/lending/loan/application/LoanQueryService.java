package com.bancx.lending.loan.application;

import com.bancx.lending.loan.api.port.LoanQueryPort;
import com.bancx.lending.loan.api.port.LoanSnapshot;
import com.bancx.lending.loan.domain.LoanId;
import com.bancx.lending.loan.domain.LoanRepository;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LoanQueryService implements LoanQueryPort {

  private final LoanRepository loanRepository;

  @Override
  @Transactional(readOnly = true)
  public Optional<LoanSnapshot> findLoanById(UUID loanId) {
    return loanRepository.findByLoanId(LoanId.of(loanId)).map(LoanSnapshot::from);
  }
}
