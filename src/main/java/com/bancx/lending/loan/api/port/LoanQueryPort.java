package com.bancx.lending.loan.api.port;

import java.util.Optional;
import java.util.UUID;

public interface LoanQueryPort {

  Optional<LoanSnapshot> findLoanById(UUID loanId);
}
