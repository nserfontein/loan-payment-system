package com.bancx.lending.loan.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bancx.lending.common.domain.Money;
import com.bancx.lending.loan.domain.Loan;
import com.bancx.lending.loan.domain.LoanId;
import com.bancx.lending.loan.domain.LoanRepository;
import com.bancx.lending.loan.domain.LoanStatus;
import com.bancx.lending.loan.domain.LoanTerm;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@DataJpaTest
@Import(JpaLoanRepositoryAdapter.class)
class LoanJpaRepositoryTest {

  @Autowired private LoanRepository repository;

  @Autowired private TestEntityManager entityManager;

  @MockitoBean private ApplicationEventPublisher eventPublisher;

  @Test
  @DisplayName("save + findByLoanId round-trip preserves all fields incl. Money currency")
  void savesAndRetrieves() {
    Loan loan = new Loan(Money.of("1234.56", "ZAR"), LoanTerm.ofMonths(24));

    repository.save(loan);

    Optional<Loan> found = repository.findByLoanId(loan.getLoanId());
    assertThat(found).isPresent();
    assertThat(found.get().getLoanAmount()).isEqualTo(Money.of("1234.56", "ZAR"));
    assertThat(found.get().getCurrentBalance()).isEqualTo(Money.of("1234.56", "ZAR"));
    assertThat(found.get().getTerm()).isEqualTo(LoanTerm.ofMonths(24));
    assertThat(found.get().getStatus()).isEqualTo(LoanStatus.ACTIVE);
  }

  @Test
  @DisplayName("findByLoanId returns empty for unknown id")
  void emptyForUnknown() {
    assertThat(repository.findByLoanId(LoanId.generate())).isEmpty();
  }

  @Test
  @DisplayName(
      "concurrent payment writes: second writer with stale @Version throws ObjectOptimisticLockingFailureException")
  void optimisticLockCollisionRejectsStaleWriter() {
    Loan original = new Loan(Money.of("100.00", "ZAR"), LoanTerm.ofMonths(6));
    repository.save(original);
    entityManager.flush();
    entityManager.clear();

    Loan staleReader = repository.findByLoanId(original.getLoanId()).orElseThrow();
    entityManager.clear();

    Loan freshWriter = repository.findByLoanId(original.getLoanId()).orElseThrow();
    freshWriter.applyPayment(Money.of("10.00", "ZAR"));
    repository.save(freshWriter);
    entityManager.flush();
    entityManager.clear();

    staleReader.applyPayment(Money.of("5.00", "ZAR"));
    assertThatThrownBy(
            () -> {
              repository.save(staleReader);
              entityManager.flush();
            })
        .isInstanceOf(ObjectOptimisticLockingFailureException.class);
  }
}
