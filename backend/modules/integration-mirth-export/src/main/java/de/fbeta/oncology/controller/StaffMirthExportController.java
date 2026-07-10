package de.fbeta.oncology.controller;

import de.fbeta.oncology.dto.MirthExportResponse;
import de.fbeta.oncology.mirth.MirthQuestionnaireResponseExportService;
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
public class StaffMirthExportController {
  private static final Logger log = LoggerFactory.getLogger(StaffMirthExportController.class);
  private final ScreeningSessionService screeningSessionService;
  private final MirthQuestionnaireResponseExportService mirthExportService;

  public StaffMirthExportController(
      ScreeningSessionService screeningSessionService,
      MirthQuestionnaireResponseExportService mirthExportService
  ) {
    this.screeningSessionService = screeningSessionService;
    this.mirthExportService = mirthExportService;
  }

  @PostMapping("/screening-sessions/{id}/export-to-mirth")
  public MirthExportResponse exportToMirth(@PathVariable("id") UUID id) {
    log.info("POST /api/staff/screening-sessions/{}/export-to-mirth", id);
    ScreeningSession session = screeningSessionService.get(id);
    return mirthExportService.exportQuestionnaireResponse(session);
  }
}
