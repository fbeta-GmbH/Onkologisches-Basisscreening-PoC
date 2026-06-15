package de.fbeta.oncology.service;

import de.fbeta.oncology.fhir.FhirService;
import de.fbeta.oncology.model.ScreeningSession;
import org.hl7.fhir.r4.model.*;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
public class PdfReportService {
  private final FhirService fhirService;

  public PdfReportService(FhirService fhirService) {
    this.fhirService = fhirService;
  }

  public byte[] completedQuestionnairePdf(ScreeningSession session) {
    Patient patient = fhirService.getPatient(session.getPatientFhirId());
    Encounter encounter = fhirService.getEncounter(session.getEncounterFhirId());
    Questionnaire questionnaire = fhirService.getQuestionnaire(session.getQuestionnaireFhirId());
    QuestionnaireResponse response = fhirService.getQuestionnaireResponse(session.getQuestionnaireResponseFhirId());

    return new ClinicalQuestionnairePdfRenderer()
        .render(new ReportData(patient, encounter, questionnaire, response, session));
  }

  private record ReportData(
      Patient patient,
      Encounter encounter,
      Questionnaire questionnaire,
      QuestionnaireResponse response,
      ScreeningSession session
  ) {}

  private final class ClinicalQuestionnairePdfRenderer {
    private static final double PAGE_WIDTH = 595;
    private static final double PAGE_HEIGHT = 842;
    private static final double MARGIN = 42;
    private static final double CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN;
    private final List<StringBuilder> pages = new ArrayList<>();
    private StringBuilder current;
    private double y;

    byte[] render(ReportData data) {
      newPage();
      renderHeader(data);
      renderInfoCards(data);
      renderAnswers(data.response());
      renderTechnicalReferences(data);
      return toPdfBytes();
    }

    private void renderHeader(ReportData data) {
      drawPageBackground();
      drawMainHeader();
      drawStatusBadge(PAGE_WIDTH - MARGIN - 128, 782, "ABGESCHLOSSEN");
      y = 724;
    }

    private void renderInfoCards(ReportData data) {
      double cardWidth = (CONTENT_WIDTH - 14) / 2;
      List<KeyValue> patientValues = List.of(
          line("Name", patientName(data.patient())),
          line("Geburtsdatum", birthDate(data.patient())),
          line("FHIR-ID", FhirService.toReference(data.patient()))
      );
      List<KeyValue> questionnaireValues = List.of(
          line("Titel", questionnaireTitle(data.questionnaire())),
          line("Version", data.questionnaire().hasVersion() ? data.questionnaire().getVersion() : "-"),
          line("Ausgefüllt am", authoredDate(data.response(), data.session()))
      );
      double topCardHeight = Math.max(cardHeight(patientValues, cardWidth), cardHeight(questionnaireValues, cardWidth));
      ensureSpace(topCardHeight + 22);
      drawCard(MARGIN, y, cardWidth, topCardHeight, "Patient", patientValues);
      drawCard(MARGIN + cardWidth + 14, y, cardWidth, topCardHeight, "Fragebogen", questionnaireValues);
      y -= topCardHeight + 22;

      List<KeyValue> encounterValues = List.of(
          line("Anlass", encounterReason(data.encounter())),
          line("Status", data.encounter().hasStatus() ? data.encounter().getStatus().toCode() : "-"),
          line("FHIR-ID", FhirService.toReference(data.encounter()))
      );
      double encounterCardHeight = cardHeight(encounterValues, CONTENT_WIDTH);
      ensureSpace(encounterCardHeight + 22);
      drawCard(MARGIN, y, CONTENT_WIDTH, encounterCardHeight, "Encounter", encounterValues);
      y -= encounterCardHeight + 22;
    }

    private void renderAnswers(QuestionnaireResponse response) {
      drawSectionTitle("Antworten");
      if (!response.hasItem()) {
        drawMutedText(MARGIN, y, "Keine Antworten vorhanden.");
        y -= 24;
        return;
      }
      for (QuestionnaireResponse.QuestionnaireResponseItemComponent item : response.getItem()) {
        renderItem(item, 0);
      }
    }

    private void renderItem(QuestionnaireResponse.QuestionnaireResponseItemComponent item, int depth) {
      String question = item.hasText() ? item.getText() : item.getLinkId();
      String answer = item.hasAnswer()
          ? item.getAnswer().stream().map(this::answerText).collect(Collectors.joining(", "))
          : null;

      if (answer == null || answer.isBlank()) {
        if (item.hasItem()) {
          ensureSpace(34);
          drawText(MARGIN + depth * 16, y, "F2", 12, question);
          y -= 22;
        }
      } else {
        drawAnswerCard(question, answer, depth);
      }

      for (QuestionnaireResponse.QuestionnaireResponseItemComponent child : item.getItem()) {
        renderItem(child, depth + 1);
      }
    }

    private void renderTechnicalReferences(ReportData data) {
      y -= 8;
      drawSectionTitle("FHIR-Referenzen");
      List<KeyValue> references = List.of(
          line("QuestionnaireResponse", FhirService.toReference(data.response())),
          line("Questionnaire", FhirService.toReference(data.questionnaire())),
          line("ScreeningSession", data.session().getId().toString())
      );
      double cardHeight = cardHeight(references, CONTENT_WIDTH);
      ensureSpace(cardHeight + 16);
      drawCard(MARGIN, y, CONTENT_WIDTH, cardHeight, "Technische Nachvollziehbarkeit", references);
      y -= cardHeight + 16;
    }

    private double cardHeight(List<KeyValue> values, double width) {
      double labelWidth = labelColumnWidth(width);
      double valueWidth = width - 28 - labelWidth - 16;
      double height = 38;
      for (KeyValue value : values) {
        int labelLines = wrap(value.key().toUpperCase(Locale.GERMAN), labelWidth, 8).size();
        int valueLines = wrap(value.value(), valueWidth, 9.5).size();
        height += Math.max(labelLines, valueLines) * 12 + 8;
      }
      return Math.max(76, height + 10);
    }

    private double labelColumnWidth(double width) {
      if (width >= CONTENT_WIDTH - 1) return 156;
      return 92;
    }

    private void drawCard(double x, double top, double width, double height, String title, List<KeyValue> values) {
      drawRect(x, top - height, width, height, "0.98 0.99 1", "0.78 0.84 0.93");
      drawText(x + 14, top - 23, "F2", 12, title);

      double labelWidth = labelColumnWidth(width);
      double valueX = x + 14 + labelWidth + 16;
      double valueWidth = width - 28 - labelWidth - 16;
      double valueY = top - 45;
      for (KeyValue value : values) {
        List<String> labelLines = wrap(value.key().toUpperCase(Locale.GERMAN), labelWidth, 8);
        List<String> valueLines = wrap(value.value(), valueWidth, 9.5);
        double lineY = valueY;
        for (String labelLine : labelLines) {
          drawText(x + 14, lineY, "F1", 8, labelLine);
          lineY -= 12;
        }
        lineY = valueY;
        for (String valueLine : valueLines) {
          drawText(valueX, lineY, "F1", 9.5, valueLine);
          lineY -= 12;
        }
        valueY -= Math.max(labelLines.size(), valueLines.size()) * 12 + 8;
      }
    }

    private void drawAnswerCard(String question, String answer, int depth) {
      double x = MARGIN + depth * 14;
      double width = CONTENT_WIDTH - depth * 14;
      List<String> questionLines = wrap(question, width - 26, 11);
      List<String> answerLines = wrap(answer, width - 26, 11);
      double height = 24 + questionLines.size() * 13 + answerLines.size() * 14 + 14;
      ensureSpace(height + 10);

      drawRect(x, y - height, width, height, "1 1 1", "0.82 0.86 0.92");
      double textY = y - 18;
      for (String line : questionLines) {
        drawText(x + 13, textY, "F2", 10.5, line);
        textY -= 13;
      }
      textY -= 3;
      drawRect(x + 13, textY - answerLines.size() * 14 - 6, width - 26, answerLines.size() * 14 + 10, "0.94 0.97 1", null);
      textY -= 14;
      for (String line : answerLines) {
        drawText(x + 23, textY, "F1", 11, line);
        textY -= 14;
      }
      y -= height + 10;
    }

    private void drawSectionTitle(String title) {
      ensureSpace(42);
      drawText(MARGIN, y, "F2", 16, title);
      drawLine(MARGIN, y - 10, MARGIN + CONTENT_WIDTH, y - 10, "0.82 0.86 0.92");
      y -= 30;
    }

    private void drawStatusBadge(double x, double y, String text) {
      drawRect(x, y - 20, 128, 30, "0.86 0.95 0.89", null);
      drawColorText(x + 21, y - 8, "F2", 10.5, text, "0.00 0.42 0.18");
    }

    private void drawMutedText(double x, double y, String text) {
      drawColorText(x, y, "F1", 10, text, "0.38 0.44 0.54");
    }

    private void ensureSpace(double neededHeight) {
      if (y - neededHeight < 72) {
        newPage();
        drawPageBackground();
        drawCompactHeader();
        y = 754;
      }
    }

    private void newPage() {
      current = new StringBuilder();
      pages.add(current);
      y = 760;
    }

    private void drawPageBackground() {
      drawRect(0, 0, PAGE_WIDTH, PAGE_HEIGHT, "1 1 1", null);
    }

    private void drawMainHeader() {
      drawRect(0, PAGE_HEIGHT - 96, PAGE_WIDTH, 96, "0.05 0.20 0.42", null);
      drawColorText(MARGIN, 792, "F2", 22, "Onkologisches Basisscreening", "1 1 1");
      drawColorText(MARGIN, 769, "F1", 11, "FHIR R4 QuestionnaireResponse - klinische PDF-Ansicht", "0.86 0.91 0.98");
    }

    private void drawCompactHeader() {
      drawRect(0, PAGE_HEIGHT - 58, PAGE_WIDTH, 58, "0.05 0.20 0.42", null);
      drawColorText(MARGIN, 812, "F2", 13.5, "Onkologisches Basisscreening", "1 1 1");
      drawColorText(MARGIN, 792, "F1", 8.5, "FHIR R4 QuestionnaireResponse - klinische PDF-Ansicht", "0.86 0.91 0.98");
    }

    private void drawWrappedText(String text, double x, double startY, double width, double lineHeight, String font, double fontSize) {
      double currentY = startY;
      for (String line : wrap(text, width, fontSize)) {
        drawText(x, currentY, font, fontSize, line);
        currentY -= lineHeight;
      }
    }

    private List<String> wrap(String text, double width, double fontSize) {
      String clean = text == null || text.isBlank() ? "-" : text.replace('\n', ' ').replace('\r', ' ').trim();
      int maxChars = Math.max(18, (int) Math.floor(width / (fontSize * 0.50)));
      List<String> lines = new ArrayList<>();
      String remaining = clean;
      while (remaining.length() > maxChars) {
        int cut = remaining.lastIndexOf(' ', maxChars);
        if (cut < 12) cut = maxChars;
        lines.add(remaining.substring(0, cut).trim());
        remaining = remaining.substring(cut).trim();
      }
      lines.add(remaining);
      return lines;
    }

    private void drawText(double x, double y, String font, double size, String text) {
      drawColorText(x, y, font, size, text, "0.06 0.09 0.16");
    }

    private void drawColorText(double x, double y, String font, double size, String text, String color) {
      current.append("BT\n")
          .append(color).append(" rg\n")
          .append('/').append(font).append(' ').append(format(size)).append(" Tf\n")
          .append(format(x)).append(' ').append(format(y)).append(" Td\n")
          .append('(').append(escape(text)).append(") Tj\n")
          .append("ET\n");
    }

    private void drawRect(double x, double y, double width, double height, String fillColor, String strokeColor) {
      if (fillColor != null) current.append(fillColor).append(" rg\n");
      if (strokeColor != null) current.append(strokeColor).append(" RG\n");
      current.append(format(x)).append(' ').append(format(y)).append(' ')
          .append(format(width)).append(' ').append(format(height)).append(" re ");
      if (fillColor != null && strokeColor != null) current.append("B\n");
      else if (fillColor != null) current.append("f\n");
      else current.append("S\n");
    }

    private void drawLine(double x1, double y1, double x2, double y2, String strokeColor) {
      current.append(strokeColor).append(" RG\n")
          .append("0.8 w\n")
          .append(format(x1)).append(' ').append(format(y1)).append(" m\n")
          .append(format(x2)).append(' ').append(format(y2)).append(" l S\n");
    }

    private byte[] toPdfBytes() {
      addFooters();
      List<String> objects = new ArrayList<>();
      objects.add("<< /Type /Catalog /Pages 2 0 R >>");

      StringBuilder kids = new StringBuilder();
      for (int i = 0; i < pages.size(); i++) kids.append(3 + i * 2).append(" 0 R ");
      objects.add("<< /Type /Pages /Kids [" + kids + "] /Count " + pages.size() + " >>");

      for (int i = 0; i < pages.size(); i++) {
        int pageObj = 3 + i * 2;
        int contentObj = pageObj + 1;
        objects.add("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 << /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >> /F2 << /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >> >> >> /Contents " + contentObj + " 0 R >>");
        String stream = pages.get(i).toString();
        objects.add("<< /Length " + stream.getBytes(StandardCharsets.ISO_8859_1).length + " >>\nstream\n" + stream + "\nendstream");
      }

      ByteArrayOutputStream out = new ByteArrayOutputStream();
      write(out, "%PDF-1.4\n");
      List<Integer> offsets = new ArrayList<>();
      offsets.add(0);
      for (int i = 0; i < objects.size(); i++) {
        offsets.add(out.size());
        write(out, (i + 1) + " 0 obj\n" + objects.get(i) + "\nendobj\n");
      }
      int xref = out.size();
      write(out, "xref\n0 " + (objects.size() + 1) + "\n0000000000 65535 f \n");
      for (int i = 1; i < offsets.size(); i++) write(out, String.format("%010d 00000 n \n", offsets.get(i)));
      write(out, "trailer\n<< /Size " + (objects.size() + 1) + " /Root 1 0 R >>\nstartxref\n" + xref + "\n%%EOF");
      return out.toByteArray();
    }

    private void addFooters() {
      int total = pages.size();
      for (int i = 0; i < total; i++) {
        StringBuilder page = pages.get(i);
        appendLine(page, MARGIN, 52, MARGIN + CONTENT_WIDTH, 52, "0.86 0.89 0.94", 0.6);
        appendColorText(page, MARGIN, 34, "F1", 8,
            "FHIR R4 QuestionnaireResponse - lesbare PDF-Darstellung der strukturierten FHIR-Daten",
            "0.43 0.49 0.59");
        appendColorText(page, PAGE_WIDTH - MARGIN - 48, 34, "F1", 8,
            "Seite " + (i + 1) + "/" + total,
            "0.43 0.49 0.59");
      }
    }

    private void appendColorText(StringBuilder page, double x, double y, String font, double size, String text, String color) {
      page.append("BT\n")
          .append(color).append(" rg\n")
          .append('/').append(font).append(' ').append(format(size)).append(" Tf\n")
          .append(format(x)).append(' ').append(format(y)).append(" Td\n")
          .append('(').append(escape(text)).append(") Tj\n")
          .append("ET\n");
    }

    private void appendLine(StringBuilder page, double x1, double y1, double x2, double y2, String strokeColor, double width) {
      page.append(strokeColor).append(" RG\n")
          .append(format(width)).append(" w\n")
          .append(format(x1)).append(' ').append(format(y1)).append(" m\n")
          .append(format(x2)).append(' ').append(format(y2)).append(" l S\n");
    }

    private String answerText(QuestionnaireResponse.QuestionnaireResponseItemAnswerComponent answer) {
      if (!answer.hasValue()) return "-";
      Type value = answer.getValue();
      if (value instanceof BooleanType b) return b.booleanValue() ? "Ja" : "Nein";
      if (value instanceof DateType d) return d.asStringValue();
      if (value instanceof DateTimeType d) return d.asStringValue();
      if (value instanceof TimeType t) return t.asStringValue();
      if (value instanceof IntegerType i) return Integer.toString(i.getValue());
      if (value instanceof DecimalType d) return d.asStringValue();
      if (value instanceof StringType s) return s.asStringValue();
      if (value instanceof Coding c) return c.hasDisplay() ? c.getDisplay() : c.getCode();
      if (value instanceof Quantity q) return q.getValue() + (q.hasUnit() ? " " + q.getUnit() : "");
      if (value instanceof Reference r) return r.hasDisplay() ? r.getDisplay() : r.getReference();
      return value.primitiveValue() == null ? value.toString() : value.primitiveValue();
    }

    private String patientName(Patient patient) {
      if (!patient.hasName()) return "-";
      HumanName name = patient.getNameFirstRep();
      String fullName = ((name.hasGiven() ? name.getGivenAsSingleString() + " " : "") + (name.hasFamily() ? name.getFamily() : "")).trim();
      return fullName.isBlank() ? "-" : fullName;
    }

    private String birthDate(Patient patient) {
      return patient.hasBirthDateElement() ? patient.getBirthDateElement().asStringValue() : "-";
    }

    private String questionnaireTitle(Questionnaire questionnaire) {
      return questionnaire.hasTitle() ? questionnaire.getTitle() : FhirService.toReference(questionnaire);
    }

    private String encounterReason(Encounter encounter) {
      if (encounter.hasReasonCode() && encounter.getReasonCodeFirstRep().hasText()) return encounter.getReasonCodeFirstRep().getText();
      return "Behandlungskontakt";
    }

    private String authoredDate(QuestionnaireResponse response, ScreeningSession session) {
      if (response.hasAuthored()) return new SimpleDateFormat("dd.MM.yyyy HH:mm").format(response.getAuthored());
      if (session.getCompletedAt() == null) return "-";
      return DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault()).format(session.getCompletedAt());
    }

    private KeyValue line(String key, String value) {
      return new KeyValue(key, value == null || value.isBlank() ? "-" : value);
    }

    private String format(double value) {
      if (Math.abs(value - Math.rint(value)) < 0.001) return Long.toString(Math.round(value));
      return String.format(Locale.US, "%.2f", value);
    }

    private String escape(String value) {
      String sanitized = value == null ? "-" : value;
      sanitized = sanitized
          .replace("\u2013", "-")
          .replace("\u2014", "-")
          .replace("\u2018", "'")
          .replace("\u2019", "'")
          .replace("\u201C", "\"")
          .replace("\u201D", "\"")
          .replace("\u00B7", "-");
      return sanitized
          .replace("\\", "\\\\")
          .replace("(", "\\(")
          .replace(")", "\\)")
          .replace("\r", " ")
          .replace("\n", " ");
    }

    private void write(ByteArrayOutputStream out, String value) {
      out.writeBytes(value.getBytes(StandardCharsets.ISO_8859_1));
    }
  }

  private record KeyValue(String key, String value) {}
}
