package com.bancx.lending.common.web;

import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

public final class ProblemDetails {

  private static final String PROBLEM_BASE = "urn:problem-type:";

  private ProblemDetails() {}

  public static ProblemDetail of(HttpStatus status, String title, String slug, String detail) {
    ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
    pd.setTitle(title);
    pd.setType(URI.create(PROBLEM_BASE + slug));
    return pd;
  }
}
