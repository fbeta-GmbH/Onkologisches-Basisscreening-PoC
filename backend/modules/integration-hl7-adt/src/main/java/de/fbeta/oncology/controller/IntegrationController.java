package de.fbeta.oncology.controller;

import de.fbeta.oncology.config.AppProperties;
import de.fbeta.oncology.dto.Hl7AdtImportResponse;
import de.fbeta.oncology.exception.ApiException;
import de.fbeta.oncology.integration.hl7.Hl7AdtImportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/integration")
public class IntegrationController {
  private static final Logger log = LoggerFactory.getLogger(IntegrationController.class);
  private final AppProperties properties;
  private final Hl7AdtImportService hl7AdtImportService;

  public IntegrationController(AppProperties properties, Hl7AdtImportService hl7AdtImportService) {
    this.properties = properties;
    this.hl7AdtImportService = hl7AdtImportService;
  }

  @PostMapping(value = "/hl7v2/adt", consumes = MediaType.TEXT_PLAIN_VALUE)
  public Hl7AdtImportResponse importHl7Adt(
      @RequestBody String rawMessage,
      @RequestHeader(value = "X-Mirth-Secret", required = false) String sharedSecret
  ) {
    log.info("POST /api/integration/hl7v2/adt size={} chars secretPresent={}", rawMessage == null ? 0 : rawMessage.length(), sharedSecret != null && !sharedSecret.isBlank());
    AppProperties.MirthIntegration mirth = properties.getMirthIntegration();
    if (mirth == null || !mirth.isEnabled()) {
      log.info("Rejected HL7 ADT import because Mirth integration is disabled");
      throw ApiException.disabled("Mirth/HL7 v2 integration is disabled");
    }
    if (mirth.getSharedSecret() != null && !mirth.getSharedSecret().isBlank()
        && !mirth.getSharedSecret().equals(sharedSecret)) {
      log.info("Rejected HL7 ADT import because shared secret is invalid");
      throw ApiException.forbidden("Invalid Mirth integration secret");
    }
    return hl7AdtImportService.importAdt(rawMessage);
  }
}
