package de.fbeta.oncology.controller;

import de.fbeta.oncology.exception.ApiException;
import de.fbeta.oncology.model.ScreeningSession;
import de.fbeta.oncology.model.ScreeningSessionStatus;
import de.fbeta.oncology.service.PdfReportService;
import de.fbeta.oncology.service.ScreeningSessionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/staff")
public class StaffPdfController {
  private static final Logger log = LoggerFactory.getLogger(StaffPdfController.class);
  private final ScreeningSessionService screeningSessionService;
  private final PdfReportService pdfReportService;

  public StaffPdfController(ScreeningSessionService screeningSessionService, PdfReportService pdfReportService) {
    this.screeningSessionService = screeningSessionService;
    this.pdfReportService = pdfReportService;
  }

  @GetMapping(value = "/screening-sessions/{id}/response.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
  public ResponseEntity<byte[]> getResponsePdf(@PathVariable("id") UUID id) {
    log.info("GET /api/staff/screening-sessions/{}/response.pdf", id);
    ScreeningSession session = screeningSessionService.get(id);
    if (session.getStatus() != ScreeningSessionStatus.COMPLETED || session.getQuestionnaireResponseFhirId() == null) {
      throw ApiException.validation("Only completed ScreeningSessions can be downloaded as PDF");
    }
    byte[] pdf = pdfReportService.completedQuestionnairePdf(session);
    log.info("Generated PDF for screening session id={} bytes={}", id, pdf.length);
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=questionnaire-" + session.getId() + ".pdf")
        .contentType(MediaType.APPLICATION_PDF)
        .body(pdf);
  }
}
