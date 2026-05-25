package com.bancx.lending.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.bancx.lending.common.api.MoneyDto;
import com.bancx.lending.loan.api.LoanRequest;
import com.bancx.lending.payment.api.PaymentRequest;
import com.bancx.lending.payment.domain.LoanReference;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class RealServerSmokeTest {

  @LocalServerPort int port;
  @Autowired TestRestTemplate rest;
  @Autowired ObjectMapper objectMapper;

  private String url(String path) {
    return "http://localhost:" + port + path;
  }

  private JsonNode tree(String body) throws Exception {
    return objectMapper.readTree(body);
  }

  @Test
  @DisplayName(
      "Currency mismatch on POST /payments -> 422 with problem+json title 'Currency Mismatch'")
  void currencyMismatchHits422WithProblemDetail() throws Exception {
    ResponseEntity<String> create =
        rest.postForEntity(
            url("/loans"),
            new LoanRequest(new MoneyDto(new BigDecimal("100.00"), "ZAR"), 6),
            String.class);
    assertThat(create.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    UUID loanId = UUID.fromString(tree(create.getBody()).get("loanId").stringValue());

    ResponseEntity<String> response =
        rest.postForEntity(
            url("/payments"),
            new PaymentRequest(
                LoanReference.of(loanId), new MoneyDto(new BigDecimal("10.00"), "USD")),
            String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    JsonNode body = tree(response.getBody());
    assertThat(body.get("title").stringValue()).isEqualTo("Currency Mismatch");
    assertThat(body.get("type").stringValue()).isEqualTo("urn:problem-type:currency-mismatch");
  }

  @Test
  @DisplayName(
      "Invalid loan body on POST /loans -> 400 with problem+json title 'Validation Failed' + errors map")
  void invalidLoanBodyHits400WithProblemDetail() throws Exception {
    ResponseEntity<String> response =
        rest.postForEntity(
            url("/loans"),
            new LoanRequest(new MoneyDto(new BigDecimal("0"), "ZAR"), 0),
            String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    JsonNode body = tree(response.getBody());
    assertThat(body.get("title").stringValue()).isEqualTo("Validation Failed");
    assertThat(body.get("errors")).isNotNull();
  }

  @Test
  @DisplayName(
      "Idempotency-Key longer than 64 chars on POST /payments -> 400 'Validation Failed' (method-level @Size)")
  void oversizeIdempotencyKeyHits400() throws Exception {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    headers.add("Idempotency-Key", "x".repeat(65));
    HttpEntity<String> entity =
        new HttpEntity<>(
            objectMapper.writeValueAsString(
                new PaymentRequest(
                    LoanReference.of(UUID.randomUUID()),
                    new MoneyDto(new BigDecimal("1.00"), "ZAR"))),
            headers);

    ResponseEntity<String> response =
        rest.exchange(url("/payments"), HttpMethod.POST, entity, String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    JsonNode body = tree(response.getBody());
    assertThat(body.get("title").stringValue()).isEqualTo("Validation Failed");
  }

  @Test
  @DisplayName(
      "JSON-scale consistency: balance amount is currency-normalized on both POST /payments and GET /loans/{id}")
  void moneyJsonScaleIsConsistentAcrossPaths() throws Exception {
    ResponseEntity<String> create =
        rest.postForEntity(
            url("/loans"),
            new LoanRequest(new MoneyDto(new BigDecimal("100.00"), "ZAR"), 6),
            String.class);
    UUID loanId = UUID.fromString(tree(create.getBody()).get("loanId").stringValue());

    ResponseEntity<String> pay =
        rest.postForEntity(
            url("/payments"),
            new PaymentRequest(
                LoanReference.of(loanId), new MoneyDto(new BigDecimal("100.00"), "ZAR")),
            String.class);
    assertThat(pay.getStatusCode()).isEqualTo(HttpStatus.CREATED);

    ResponseEntity<String> get = rest.getForEntity(url("/loans/" + loanId), String.class);
    assertThat(get.getStatusCode()).isEqualTo(HttpStatus.OK);

    // Assert on the raw JSON text (Jackson's default JsonNode parser strips trailing
    // zeros from numeric values; we care about the wire shape, not the parsed value).
    // ZAR has 2 fractional digits; both response paths must agree on that scale.
    assertThat(pay.getBody()).contains("\"remainingBalance\":{\"amount\":0.00,");
    assertThat(get.getBody()).contains("\"currentBalance\":{\"amount\":0.00,");
  }
}
