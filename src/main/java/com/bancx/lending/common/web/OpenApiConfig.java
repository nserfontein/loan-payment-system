package com.bancx.lending.common.web;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

  @Bean
  public OpenAPI lendingOpenAPI(@Value("${info.app.version}") String version) {
    return new OpenAPI()
        .info(
            new Info()
                .title("Lending Service API")
                .description("BancX / Radix tech assessment - Loan origination + Payment recording")
                .version(version));
  }
}
