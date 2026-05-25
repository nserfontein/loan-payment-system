package com.bancx.lending.loan.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.bancx.lending.common.domain.Money;
import com.bancx.lending.loan.api.port.LoanSnapshot;
import com.bancx.lending.loan.domain.Loan;
import com.bancx.lending.loan.domain.LoanId;
import com.bancx.lending.loan.domain.LoanRepository;
import com.bancx.lending.loan.domain.LoanTerm;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LoanQueryServiceTest {

  @Mock private LoanRepository loanRepository;

  @InjectMocks private LoanQueryService loanQueryService;

  @Test
  @DisplayName("findLoanById: returns minimal snapshot keyed by raw UUID (cross-context surface)")
  void findLoanByIdReturnsSnapshot() {
    Loan loan = new Loan(Money.of("500.00", "ZAR"), LoanTerm.ofMonths(6));
    when(loanRepository.findByLoanId(loan.getLoanId())).thenReturn(Optional.of(loan));

    Optional<LoanSnapshot> result = loanQueryService.findLoanById(loan.getLoanId().asUuid());

    assertThat(result).isPresent();
    LoanSnapshot snapshot = result.orElseThrow();
    assertThat(snapshot.loanId()).isEqualTo(loan.getLoanId().asUuid());
    assertThat(snapshot.outstandingBalance()).isEqualTo(Money.of("500.00", "ZAR"));
    assertThat(snapshot.status()).isEqualTo("ACTIVE");
  }

  @Test
  @DisplayName(
      "findLoanById: returns empty when missing (no Loan-domain exception across the port)")
  void returnsEmptyWhenMissing() {
    UUID missing = UUID.randomUUID();
    when(loanRepository.findByLoanId(LoanId.of(missing))).thenReturn(Optional.empty());

    assertThat(loanQueryService.findLoanById(missing)).isEmpty();
  }
}
