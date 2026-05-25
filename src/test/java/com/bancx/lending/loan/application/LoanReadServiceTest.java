package com.bancx.lending.loan.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.bancx.lending.common.domain.Money;
import com.bancx.lending.loan.api.LoanView;
import com.bancx.lending.loan.domain.Loan;
import com.bancx.lending.loan.domain.LoanId;
import com.bancx.lending.loan.domain.LoanNotFoundException;
import com.bancx.lending.loan.domain.LoanRepository;
import com.bancx.lending.loan.domain.LoanStatus;
import com.bancx.lending.loan.domain.LoanTerm;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LoanReadServiceTest {

  @Mock private LoanRepository loanRepository;

  @InjectMocks private LoanReadService loanReadService;

  @Test
  @DisplayName("findById: returns the typed LoanView projection")
  void findByIdReturnsView() {
    Loan loan = new Loan(Money.of("1000.00", "ZAR"), LoanTerm.ofMonths(12));
    when(loanRepository.findByLoanId(loan.getLoanId())).thenReturn(Optional.of(loan));

    LoanView view = loanReadService.findById(loan.getLoanId());

    assertThat(view.loanId()).isEqualTo(loan.getLoanId());
    assertThat(view.loanAmount()).isEqualTo(Money.of("1000.00", "ZAR"));
    assertThat(view.currentBalance()).isEqualTo(Money.of("1000.00", "ZAR"));
    assertThat(view.term()).isEqualTo(LoanTerm.ofMonths(12));
    assertThat(view.status()).isEqualTo(LoanStatus.ACTIVE);
  }

  @Test
  @DisplayName("findAll: returns all loans as LoanView projections")
  void findAllReturnsViews() {
    Loan loan1 = new Loan(Money.of("1000.00", "ZAR"), LoanTerm.ofMonths(12));
    Loan loan2 = new Loan(Money.of("500.00", "ZAR"), LoanTerm.ofMonths(6));
    when(loanRepository.findAll()).thenReturn(List.of(loan1, loan2));

    List<LoanView> views = loanReadService.findAll();

    assertThat(views).hasSize(2);
    assertThat(views)
        .extracting(LoanView::loanId)
        .containsExactly(loan1.getLoanId(), loan2.getLoanId());
  }

  @Test
  @DisplayName("findById: throws LoanNotFoundException when missing")
  void throwsWhenMissing() {
    LoanId missing = LoanId.generate();
    when(loanRepository.findByLoanId(missing)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> loanReadService.findById(missing))
        .isInstanceOf(LoanNotFoundException.class);
  }
}
