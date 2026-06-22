package de.fbeta.oncology.controller;

import de.fbeta.oncology.dto.IsikDocumentPublishResponse;
import de.fbeta.oncology.isik.IsikDocumentExchangeService;
import de.fbeta.oncology.model.ScreeningSession;
import de.fbeta.oncology.service.ScreeningSessionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/staff")
public class StaffIsikDocumentController {
  private static final Logger log = LoggerFactory.getLogger(StaffIsikDocumentController.class);
  private final ScreeningSessionService screeningSessionService;
  private final IsikDocumentExchangeService isikDocumentExchangeService;

  public StaffIsikDocumentController(
      ScreeningSessionService screeningSessionService,
      IsikDocumentExchangeService isikDocumentExchangeService
  ) {
    this.screeningSessionService = screeningSessionService;
    this.isikDocumentExchangeService = isikDocumentExchangeService;
  }

  @PostMapping("/screening-sessions/{id}/publish-isik-document")
  public IsikDocumentPublishResponse publishIsikDocument(@PathVariable("id") UUID id) {
    log.info("POST /api/staff/screening-sessions/{}/publish-isik-document", id);
    ScreeningSession session = screeningSessionService.get(id);
    return isikDocumentExchangeService.publishScreeningPdf(session);
  }
}
