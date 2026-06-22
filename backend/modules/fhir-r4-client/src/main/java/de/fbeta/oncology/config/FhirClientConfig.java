package de.fbeta.oncology.config;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.rest.client.api.IGenericClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FhirClientConfig {
  private static final Logger log = LoggerFactory.getLogger(FhirClientConfig.class);
  @Bean
  FhirContext fhirContext() {
    log.debug("Creating FHIR R4 context");
    return FhirContext.forR4();
  }

  @Bean
  IGenericClient fhirClient(FhirContext context, AppProperties properties) {
    log.info("Configuring FHIR client with baseUrl={}", properties.getFhirServerBaseUrl());
    return context.newRestfulGenericClient(properties.getFhirServerBaseUrl());
  }
}
