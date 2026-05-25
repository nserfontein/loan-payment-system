package com.bancx.lending.loan.api;

import com.bancx.lending.common.domain.Money;
import com.bancx.lending.loan.domain.LoanTerm;

public record CreateLoanCommand(Money loanAmount, LoanTerm term) {}
