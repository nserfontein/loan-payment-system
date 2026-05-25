package com.bancx.lending.payment.api;

import com.bancx.lending.payment.application.PaymentReadService;
import com.bancx.lending.payment.application.PaymentService;
import com.bancx.lending.payment.application.RecordPaymentOutcome;
import com.bancx.lending.payment.domain.LoanReference;
import com.bancx.lending.payment.domain.PaymentId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
@Validated
@Tag(name = "Payments", description = "Record payments against loans")
public class PaymentController {

  private final PaymentService paymentService;
  private final PaymentReadService paymentReadService;

  @PostMapping
  @Operation(
      summary = "Record a payment against a loan (idempotent when Idempotency-Key is supplied)")
  @ApiResponses({
    @ApiResponse(responseCode = "201", description = "Payment recorded (or idempotent replay)"),
    @ApiResponse(responseCode = "400", description = "Validation failed"),
    @ApiResponse(responseCode = "404", description = "Loan not found"),
    @ApiResponse(
        responseCode = "409",
        description =
            "Conflict (overpayment, settled loan, optimistic lock, or idempotency-key race)"),
    @ApiResponse(
        responseCode = "422",
        description = "Currency mismatch or idempotency-key reused with different body")
  })
  public ResponseEntity<String> recordPayment(
      @Valid @RequestBody PaymentRequest request,
      @RequestHeader(name = "Idempotency-Key", required = false)
          @Size(max = 64, message = "Idempotency-Key must be at most 64 characters")
          String idempotencyKey) {
    RecordPaymentOutcome outcome =
        paymentService.recordPayment(
            new RecordPaymentCommand(
                request.loanId(), request.tender().toMoney(), Optional.ofNullable(idempotencyKey)));

    return ResponseEntity.status(HttpStatus.CREATED)
        .contentType(MediaType.APPLICATION_JSON)
        .header("X-Idempotent-Replay", String.valueOf(outcome.replayed()))
        .body(outcome.responseBody());
  }

  @GetMapping("/{paymentId}")
  @Operation(summary = "Retrieve a payment by ID")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Payment found"),
    @ApiResponse(responseCode = "404", description = "Payment not found")
  })
  public ResponseEntity<PaymentView> getPayment(@PathVariable UUID paymentId) {
    return paymentReadService
        .findById(PaymentId.of(paymentId))
        .map(PaymentView::from)
        .map(ResponseEntity::ok)
        .orElse(ResponseEntity.notFound().build());
  }

  @GetMapping
  @Operation(summary = "List payments for a loan")
  @ApiResponses({@ApiResponse(responseCode = "200", description = "Payments for the loan")})
  public List<PaymentView> getPaymentsByLoan(@RequestParam UUID loanId) {
    return paymentReadService.findByLoanId(LoanReference.of(loanId)).stream()
        .map(PaymentView::from)
        .toList();
  }
}
