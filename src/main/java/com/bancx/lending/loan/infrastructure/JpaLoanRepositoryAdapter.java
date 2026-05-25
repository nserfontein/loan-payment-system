package com.bancx.lending.loan.infrastructure;

import com.bancx.lending.loan.domain.Loan;
import com.bancx.lending.loan.domain.LoanId;
import com.bancx.lending.loan.domain.LoanRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class JpaLoanRepositoryAdapter implements LoanRepository {

  private final LoanJpaRepository springData;
  private final ApplicationEventPublisher eventPublisher;

  @Override
  public Optional<Loan> findByLoanId(LoanId loanId) {
    return springData.findById(loanId).map(LoanJpaEntity::toDomain);
  }

  @Override
  public List<Loan> findAll() {
    return springData.findAll().stream().map(LoanJpaEntity::toDomain).toList();
  }

  @Override
  public void save(Loan loan) {
    LoanJpaEntity entity = LoanJpaEntity.fromDomain(loan);
    springData.save(entity);
    loan.drainEvents().forEach(eventPublisher::publishEvent);
  }
}
