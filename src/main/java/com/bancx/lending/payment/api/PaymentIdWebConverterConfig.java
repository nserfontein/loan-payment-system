package com.bancx.lending.payment.api;

import com.bancx.lending.payment.domain.PaymentId;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class PaymentIdWebConverterConfig implements WebMvcConfigurer {

  @Override
  public void addFormatters(@NonNull FormatterRegistry registry) {
    registry.addConverter(String.class, PaymentId.class, s -> PaymentId.of(UUID.fromString(s)));
  }
}
