package com.bancx.lending.loan.api;

import com.bancx.lending.loan.domain.LoanId;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class LoanIdWebConverterConfig implements WebMvcConfigurer {

  @Override
  public void addFormatters(@NonNull FormatterRegistry registry) {
    registry.addConverter(String.class, LoanId.class, s -> LoanId.of(UUID.fromString(s)));
  }
}
