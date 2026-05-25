package com.bancx.lending.loan.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

import com.bancx.lending.common.domain.Money;
import com.bancx.lending.loan.api.CreateLoanCommand;
import com.bancx.lending.loan.api.LoanView;
import com.bancx.lending.loan.domain.Loan;
import com.bancx.lending.loan.domain.LoanRepository;
import com.bancx.lending.loan.domain.LoanStatus;
import com.bancx.lending.loan.domain.LoanTerm;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LoanServiceTest {

  @Mock private LoanRepository loanRepository;

  @InjectMocks private LoanService loanService;

  @Test
  @DisplayName("createLoan: persists a new ACTIVE loan and returns the LoanView projection")
  void createLoanPersists() {
    LoanView view =
        loanService.createLoan(
            new CreateLoanCommand(Money.of("10000.00", "ZAR"), LoanTerm.ofMonths(12)));

    verify(loanRepository).save(any(Loan.class));
    assertThat(view.loanId()).isNotNull();
    assertThat(view.loanAmount()).isEqualTo(Money.of("10000.00", "ZAR"));
    assertThat(view.currentBalance()).isEqualTo(Money.of("10000.00", "ZAR"));
    assertThat(view.term()).isEqualTo(LoanTerm.ofMonths(12));
    assertThat(view.status()).isEqualTo(LoanStatus.ACTIVE);
  }
}
