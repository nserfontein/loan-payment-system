package com.bancx.lending.loan.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bancx.lending.common.api.MoneyDto;
import com.bancx.lending.common.domain.Money;
import com.bancx.lending.common.web.GlobalExceptionHandler;
import com.bancx.lending.loan.application.LoanReadService;
import com.bancx.lending.loan.application.LoanService;
import com.bancx.lending.loan.domain.Loan;
import com.bancx.lending.loan.domain.LoanId;
import com.bancx.lending.loan.domain.LoanNotFoundException;
import com.bancx.lending.loan.domain.LoanTerm;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.AutoConfigureJson;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@WebMvcTest(LoanController.class)
@AutoConfigureJson
@Import({GlobalExceptionHandler.class, LoanExceptionHandler.class, LoanIdWebConverterConfig.class})
class LoanControllerTest {

  @Autowired private MockMvc mockMvc;

  @Autowired private ObjectMapper objectMapper;

  @MockitoBean private LoanService loanService;

  @MockitoBean private LoanReadService loanReadService;

  @Test
  @DisplayName("POST /loans: returns 201 with Location header on success")
  void postCreatesLoan() throws Exception {
    Loan loan = new Loan(Money.of("10000.00", "ZAR"), LoanTerm.ofMonths(12));
    when(loanService.createLoan(any(CreateLoanCommand.class))).thenReturn(LoanView.from(loan));

    String body =
        objectMapper.writeValueAsString(
            new LoanRequest(new MoneyDto(new BigDecimal("10000.00"), "ZAR"), 12));

    mockMvc
        .perform(post("/loans").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isCreated())
        .andExpect(header().exists("Location"))
        .andExpect(jsonPath("$.loanId").value(loan.getLoanId().value().toString()))
        .andExpect(jsonPath("$.status").value("ACTIVE"))
        .andExpect(jsonPath("$.currentBalance.amount").value(10000.00))
        .andExpect(jsonPath("$.currentBalance.currency").value("ZAR"));
  }

  @Test
  @DisplayName("POST /loans: returns 400 with field errors on invalid amount")
  void postRejectsInvalidAmount() throws Exception {
    String body =
        """
        { "loanAmount": { "amount": 0, "currency": "ZAR" }, "termMonths": 12 }
        """;

    mockMvc
        .perform(post("/loans").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors['loanAmount.amount']").exists());
  }

  @Test
  @DisplayName("POST /loans: returns 400 on missing termMonths")
  void postRejectsMissingTerm() throws Exception {
    String body =
        """
        { "loanAmount": { "amount": 1000, "currency": "ZAR" } }
        """;

    mockMvc
        .perform(post("/loans").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.termMonths").exists());
  }

  @Test
  @DisplayName(
      "POST /loans: returns 400 with a field error when amount exceeds the storage cap (DECIMAL(19,4))")
  void postRejectsAmountAboveStorageCap() throws Exception {
    String body =
        """
        { "loanAmount": { "amount": 9999999999999999.99, "currency": "ZAR" }, "termMonths": 12 }
        """;

    mockMvc
        .perform(post("/loans").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors['loanAmount.amount']").exists());
  }

  @Test
  @DisplayName("POST /loans: returns 400 on unknown currency")
  void postRejectsUnknownCurrency() throws Exception {
    String body =
        """
        { "loanAmount": { "amount": 1000, "currency": "XX" }, "termMonths": 12 }
        """;

    mockMvc
        .perform(post("/loans").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("GET /loans/{id}: returns 200 with loan details")
  void getReturnsLoan() throws Exception {
    Loan loan = new Loan(Money.of("500.00", "ZAR"), LoanTerm.ofMonths(6));
    when(loanReadService.findById(eq(loan.getLoanId()))).thenReturn(LoanView.from(loan));

    mockMvc
        .perform(get("/loans/{id}", loan.getLoanId().value()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.loanId").value(loan.getLoanId().value().toString()))
        .andExpect(jsonPath("$.loanAmount.amount").value(500.00))
        .andExpect(jsonPath("$.loanAmount.currency").value("ZAR"))
        .andExpect(jsonPath("$.status").value("ACTIVE"));
  }

  @Test
  @DisplayName("GET /loans: returns 200 with a list of all loans")
  void listReturnsAllLoans() throws Exception {
    Loan loan1 = new Loan(Money.of("1000.00", "ZAR"), LoanTerm.ofMonths(12));
    Loan loan2 = new Loan(Money.of("500.00", "ZAR"), LoanTerm.ofMonths(6));
    when(loanReadService.findAll()).thenReturn(List.of(LoanView.from(loan1), LoanView.from(loan2)));

    mockMvc
        .perform(get("/loans"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[0].loanId").value(loan1.getLoanId().value().toString()))
        .andExpect(jsonPath("$[1].loanId").value(loan2.getLoanId().value().toString()));
  }

  @Test
  @DisplayName("GET /loans/{id}: returns 404 when loan not found")
  void getReturns404() throws Exception {
    LoanId id = LoanId.generate();
    when(loanReadService.findById(eq(id))).thenThrow(new LoanNotFoundException(id));

    mockMvc
        .perform(get("/loans/{id}", id.value()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.title").value("Loan Not Found"));
  }
}
