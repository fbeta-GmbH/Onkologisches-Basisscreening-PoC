package de.fbeta.oncology;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class OncologyScreeningApplication {
  private static final Logger log = LoggerFactory.getLogger(OncologyScreeningApplication.class);
  public static void main(String[] args) {
    log.info("Starting Oncology Screening Backend");
    SpringApplication.run(OncologyScreeningApplication.class, args);
    log.info("Oncology Screening Backend started");
  }
}
