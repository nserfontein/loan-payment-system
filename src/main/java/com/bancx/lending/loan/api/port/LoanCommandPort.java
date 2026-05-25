package com.bancx.lending.loan.api.port;

import com.bancx.lending.common.domain.Money;
import java.util.UUID;

public interface LoanCommandPort {

  LoanSnapshot applyPayment(UUID loanId, Money tender);
}
