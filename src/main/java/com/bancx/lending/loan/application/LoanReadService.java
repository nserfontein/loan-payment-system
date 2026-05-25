package com.bancx.lending.loan.application;

import com.bancx.lending.loan.api.LoanView;
import com.bancx.lending.loan.domain.LoanId;
import com.bancx.lending.loan.domain.LoanNotFoundException;
import com.bancx.lending.loan.domain.LoanRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LoanReadService {

  private final LoanRepository loanRepository;

  @Transactional(readOnly = true)
  public List<LoanView> findAll() {
    return loanRepository.findAll().stream().map(LoanView::from).toList();
  }

  @Transactional(readOnly = true)
  public LoanView findById(LoanId loanId) {
    return loanRepository
        .findByLoanId(loanId)
        .map(LoanView::from)
        .orElseThrow(() -> new LoanNotFoundException(loanId));
  }
}
