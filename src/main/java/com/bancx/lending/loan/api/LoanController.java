package com.bancx.lending.loan.api;

import com.bancx.lending.loan.application.LoanReadService;
import com.bancx.lending.loan.application.LoanService;
import com.bancx.lending.loan.domain.LoanId;
import com.bancx.lending.loan.domain.LoanTerm;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/loans")
@RequiredArgsConstructor
@Tag(name = "Loans", description = "Loan creation and retrieval")
public class LoanController {

  private final LoanService loanService;
  private final LoanReadService loanReadService;

  @PostMapping
  @Operation(summary = "Create a new loan (command-side)")
  @ApiResponses({
    @ApiResponse(responseCode = "201", description = "Loan created"),
    @ApiResponse(responseCode = "400", description = "Validation failed")
  })
  public ResponseEntity<LoanResponse> createLoan(@Valid @RequestBody LoanRequest request) {
    LoanView view =
        loanService.createLoan(
            new CreateLoanCommand(
                request.loanAmount().toMoney(), LoanTerm.ofMonths(request.termMonths())));
    URI location =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{loanId}")
            .buildAndExpand(view.loanId().value())
            .toUri();
    return ResponseEntity.created(location).body(LoanResponse.from(view));
  }

  @GetMapping
  @Operation(summary = "List all loans (query-side)")
  @ApiResponses({@ApiResponse(responseCode = "200", description = "All loans")})
  public List<LoanResponse> listLoans() {
    return loanReadService.findAll().stream().map(LoanResponse::from).toList();
  }

  @GetMapping("/{loanId}")
  @Operation(summary = "Retrieve loan details by ID (query-side)")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Loan found"),
    @ApiResponse(responseCode = "404", description = "Loan not found")
  })
  public LoanResponse getLoan(@PathVariable LoanId loanId) {
    return LoanResponse.from(loanReadService.findById(loanId));
  }
}
