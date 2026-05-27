package de.fbeta.oncology.config;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.rest.client.api.IGenericClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FhirClientConfig {
  @Bean
  FhirContext fhirContext() {
    return FhirContext.forR4();
  }

  @Bean
  IGenericClient fhirClient(FhirContext context, AppProperties properties) {
    return context.newRestfulGenericClient(properties.getFhirServerBaseUrl());
  }
}
