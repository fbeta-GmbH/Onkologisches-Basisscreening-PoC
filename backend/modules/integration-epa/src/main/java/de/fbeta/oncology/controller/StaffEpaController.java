package de.fbeta.oncology.controller;

import de.fbeta.oncology.dto.EpaWriteResponse;
import de.fbeta.oncology.model.ScreeningSession;
import de.fbeta.oncology.service.EpaWriteService;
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
public class StaffEpaController {
  private static final Logger log = LoggerFactory.getLogger(StaffEpaController.class);
  private final ScreeningSessionService screeningSessionService;
  private final EpaWriteService epaWriteService;

  public StaffEpaController(ScreeningSessionService screeningSessionService, EpaWriteService epaWriteService) {
    this.screeningSessionService = screeningSessionService;
    this.epaWriteService = epaWriteService;
  }

  @PostMapping("/screening-sessions/{id}/write-to-epa")
  public EpaWriteResponse writePdfToEpa(@PathVariable UUID id) {
    log.info("POST /api/staff/screening-sessions/{}/write-to-epa", id);
    ScreeningSession session = screeningSessionService.get(id);
    return epaWriteService.writeScreeningPdf(session);
  }
}
