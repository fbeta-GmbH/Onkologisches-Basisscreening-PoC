package de.fbeta.oncology.service;

import de.fbeta.oncology.fhir.FhirService;
import de.fbeta.oncology.model.ScreeningSession;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentCatalog;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDMetadata;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.color.PDOutputIntent;
import org.apache.xmpbox.XMPMetadata;
import org.apache.xmpbox.schema.PDFAIdentificationSchema;
import org.apache.xmpbox.xml.XmpSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.hl7.fhir.r4.model.BooleanType;
import org.hl7.fhir.r4.model.Coding;
import org.hl7.fhir.r4.model.DateTimeType;
import org.hl7.fhir.r4.model.DateType;
import org.hl7.fhir.r4.model.DecimalType;
import org.hl7.fhir.r4.model.Encounter;
import org.hl7.fhir.r4.model.HumanName;
import org.hl7.fhir.r4.model.IntegerType;
import org.hl7.fhir.r4.model.Patient;
import org.hl7.fhir.r4.model.Quantity;
import org.hl7.fhir.r4.model.Questionnaire;
import org.hl7.fhir.r4.model.QuestionnaireResponse;
import org.hl7.fhir.r4.model.Reference;
import org.hl7.fhir.r4.model.StringType;
import org.hl7.fhir.r4.model.TimeType;
import org.hl7.fhir.r4.model.Type;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.awt.color.ColorSpace;
import java.awt.color.ICC_Profile;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
public class PdfReportService {
  private static final Logger log = LoggerFactory.getLogger(PdfReportService.class);
  private final FhirService fhirService;

  public PdfReportService(FhirService fhirService) {
    this.fhirService = fhirService;
  }

  public byte[] completedQuestionnairePdf(ScreeningSession session) {
    log.info("Rendering completed questionnaire PDF sessionId={} questionnaireResponse={}", session.getId(), session.getQuestionnaireResponseFhirId());
    Patient patient = fhirService.getPatient(session.getPatientFhirId());
    Encounter encounter = fhirService.getEncounter(session.getEncounterFhirId());
    Questionnaire questionnaire = fhirService.getQuestionnaire(session.getQuestionnaireFhirId());
    QuestionnaireResponse response = fhirService.getQuestionnaireResponse(
        session.getQuestionnaireResponseFhirId()
    );

    try {
      byte[] pdf = new ClinicalQuestionnairePdfRenderer()
          .render(new ReportData(patient, encounter, questionnaire, response, session));
      log.info("Rendered completed questionnaire PDF sessionId={} bytes={}", session.getId(), pdf.length);
      return pdf;
    } catch (Exception e) {
      log.info("Could not render PDF/A report sessionId={}", session.getId());
      log.debug("PDF/A rendering failed", e);
      throw new IllegalStateException("Could not render PDF/A report", e);
    }
  }

  private record ReportData(
      Patient patient,
      Encounter encounter,
      Questionnaire questionnaire,
      QuestionnaireResponse response,
      ScreeningSession session
  ) {}

  private final class ClinicalQuestionnairePdfRenderer {
    private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
    private static final float PAGE_HEIGHT = PDRectangle.A4.getHeight();
    private static final float MARGIN = 42f;
    private static final float CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN;

    private static final String REGULAR_FONT_RESOURCE = "fonts/NotoSans-Regular.ttf";
    private static final String BOLD_FONT_RESOURCE = "fonts/NotoSans-Bold.ttf";

    private final Color darkBlue = new Color(13, 51, 107);
    private final Color textColor = new Color(15, 23, 42);
    private final Color mutedColor = new Color(100, 116, 139);
    private final Color borderColor = new Color(203, 213, 225);
    private final Color lightBlue = new Color(239, 246, 255);
    private final Color cardBackground = new Color(248, 250, 252);
    private final Color successBackground = new Color(220, 252, 231);
    private final Color successText = new Color(22, 101, 52);

    private PDDocument document;
    private PDPageContentStream content;
    private PDFont regularFont;
    private PDFont boldFont;
    private float y;
    private int pageNumber;

    byte[] render(ReportData data) throws Exception {
      log.debug("Starting PDF renderer sessionId={} responseItems={}", data.session().getId(), data.response().getItem().size());
      document = new PDDocument();
      document.setVersion(1.7f);

      setupPdfA(document);
      loadFonts();

      newPage(true);
      renderInfoCards(data);
      renderAnswers(data.response());
      renderTechnicalReferences(data);

      closeContent();

      ByteArrayOutputStream out = new ByteArrayOutputStream();
      document.save(out);
      document.close();

      log.debug("Finished PDF renderer sessionId={} pages={} bytes={}", data.session().getId(), pageNumber, out.size());
      return out.toByteArray();
    }

    private void setupPdfA(PDDocument document) throws Exception {
      PDDocumentInformation information = new PDDocumentInformation();
      information.setTitle("Onkologisches Basisscreening PDF-Bericht");
      information.setSubject("FHIR R4 QuestionnaireResponse als klinischer PDF/A-Bericht");
      information.setCreator("Oncology Screening Demo App");
      information.setProducer("Apache PDFBox");
      document.setDocumentInformation(information);

      PDDocumentCatalog catalog = document.getDocumentCatalog();
      catalog.setLanguage("de-DE");

      ICC_Profile profile = ICC_Profile.getInstance(ColorSpace.CS_sRGB);
      try (InputStream colorProfile = new ByteArrayInputStream(profile.getData())) {
        PDOutputIntent outputIntent = new PDOutputIntent(document, colorProfile);
        outputIntent.setInfo("sRGB IEC61966-2.1");
        outputIntent.setOutputCondition("sRGB IEC61966-2.1");
        outputIntent.setOutputConditionIdentifier("sRGB IEC61966-2.1");
        outputIntent.setRegistryName("http://www.color.org");
        catalog.addOutputIntent(outputIntent);
      }

      XMPMetadata xmp = XMPMetadata.createXMPMetadata();
      PDFAIdentificationSchema pdfa = xmp.createAndAddPDFAIdentificationSchema();
      pdfa.setPart(2);
      pdfa.setConformance("B");

      ByteArrayOutputStream xmpOut = new ByteArrayOutputStream();
      new XmpSerializer().serialize(xmp, xmpOut, true);

      PDMetadata metadata = new PDMetadata(document);
      metadata.importXMPMetadata(xmpOut.toByteArray());
      catalog.setMetadata(metadata);
    }

    private void loadFonts() throws IOException {
      try (InputStream regular = resource(REGULAR_FONT_RESOURCE);
          InputStream bold = resource(BOLD_FONT_RESOURCE)) {
        regularFont = PDType0Font.load(document, regular, true);
        boldFont = PDType0Font.load(document, bold, true);
      }
    }

    private InputStream resource(String path) throws IOException {
      InputStream in = PdfReportService.class.getClassLoader().getResourceAsStream(path);
      if (in == null) {
        throw new FileNotFoundException(
            "Missing PDF/A resource: src/main/resources/" + path
        );
      }
      return in;
    }

    private void renderInfoCards(ReportData data) throws IOException {
      float cardWidth = (CONTENT_WIDTH - 14f) / 2f;

      List<KeyValue> patientValues = List.of(
          line("Name", patientName(data.patient())),
          line("Geburtsdatum", birthDate(data.patient())),
          line("FHIR-ID", FhirService.toReference(data.patient()))
      );

      List<KeyValue> questionnaireValues = List.of(
          line("Titel", questionnaireTitle(data.questionnaire())),
          line("Version", data.questionnaire().hasVersion()
              ? data.questionnaire().getVersion()
              : "-"),
          line("Ausgefüllt am", authoredDate(data.response(), data.session()))
      );

      float topCardHeight = Math.max(
          cardHeight(patientValues, cardWidth),
          cardHeight(questionnaireValues, cardWidth)
      );

      ensureSpace(topCardHeight + 22f);
      drawCard(MARGIN, y, cardWidth, topCardHeight, "Patient", patientValues);
      drawCard(
          MARGIN + cardWidth + 14f,
          y,
          cardWidth,
          topCardHeight,
          "Fragebogen",
          questionnaireValues
      );
      y -= topCardHeight + 22f;

      List<KeyValue> encounterValues = List.of(
          line("Anlass", encounterReason(data.encounter())),
          line("Status", data.encounter().hasStatus()
              ? data.encounter().getStatus().toCode()
              : "-"),
          line("FHIR-ID", FhirService.toReference(data.encounter()))
      );

      float encounterCardHeight = cardHeight(encounterValues, CONTENT_WIDTH);
      ensureSpace(encounterCardHeight + 22f);
      drawCard(MARGIN, y, CONTENT_WIDTH, encounterCardHeight, "Encounter", encounterValues);
      y -= encounterCardHeight + 22f;
    }

    private void renderAnswers(QuestionnaireResponse response) throws IOException {
      drawSectionTitle("Antworten");

      if (!response.hasItem()) {
        drawText(MARGIN, y, regularFont, 10f, "Keine Antworten vorhanden.", mutedColor);
        y -= 24f;
        return;
      }

      for (QuestionnaireResponse.QuestionnaireResponseItemComponent item : response.getItem()) {
        renderItem(item, 0);
      }
    }

    private void renderItem(
        QuestionnaireResponse.QuestionnaireResponseItemComponent item,
        int depth
    ) throws IOException {
      String question = item.hasText() ? item.getText() : item.getLinkId();
      String answer = item.hasAnswer()
          ? item.getAnswer().stream()
          .map(this::answerText)
          .collect(Collectors.joining(", "))
          : null;

      if (answer == null || answer.isBlank()) {
        if (item.hasItem()) {
          ensureSpace(34f);
          drawText(MARGIN + depth * 16f, y, boldFont, 12f, question, textColor);
          y -= 22f;
        }
      } else {
        drawAnswerCard(question, answer, depth);
      }

      for (QuestionnaireResponse.QuestionnaireResponseItemComponent child : item.getItem()) {
        renderItem(child, depth + 1);
      }
    }

    private void renderTechnicalReferences(ReportData data) throws IOException {
      y -= 8f;
      drawSectionTitle("FHIR-Referenzen");

      List<KeyValue> references = List.of(
          line("QuestionnaireResponse", FhirService.toReference(data.response())),
          line("Questionnaire", FhirService.toReference(data.questionnaire())),
          line("ScreeningSession", data.session().getId().toString())
      );

      float height = cardHeight(references, CONTENT_WIDTH);
      ensureSpace(height + 16f);
      drawCard(MARGIN, y, CONTENT_WIDTH, height, "Technische Nachvollziehbarkeit", references);
      y -= height + 16f;
    }

    private void newPage(boolean mainHeader) throws IOException {
      closeContent();

      PDPage page = new PDPage(PDRectangle.A4);
      document.addPage(page);
      content = new PDPageContentStream(document, page);
      pageNumber++;

      fillRect(0f, 0f, PAGE_WIDTH, PAGE_HEIGHT, Color.WHITE);

      if (mainHeader) {
        drawMainHeader();
        y = 724f;
      } else {
        drawCompactHeader();
        y = 754f;
      }

      drawFooter();
    }

    private void closeContent() throws IOException {
      if (content != null) {
        content.close();
        content = null;
      }
    }

    private void drawMainHeader() throws IOException {
      fillRect(0f, PAGE_HEIGHT - 96f, PAGE_WIDTH, 96f, darkBlue);
      drawText(MARGIN, 792f, boldFont, 22f, "Onkologisches Basisscreening", Color.WHITE);
      drawText(
          MARGIN,
          769f,
          regularFont,
          11f,
          "FHIR R4 QuestionnaireResponse - klinische PDF/A-Ansicht",
          new Color(219, 234, 254)
      );
      drawStatusBadge(PAGE_WIDTH - MARGIN - 128f, 782f, "ABGESCHLOSSEN");
    }

    private void drawCompactHeader() throws IOException {
      fillRect(0f, PAGE_HEIGHT - 58f, PAGE_WIDTH, 58f, darkBlue);
      drawText(MARGIN, 812f, boldFont, 13.5f, "Onkologisches Basisscreening", Color.WHITE);
      drawText(
          MARGIN,
          792f,
          regularFont,
          8.5f,
          "FHIR R4 QuestionnaireResponse - klinische PDF/A-Ansicht",
          new Color(219, 234, 254)
      );
    }

    private void drawStatusBadge(float x, float y, String text) throws IOException {
      fillRect(x, y - 20f, 128f, 30f, successBackground);
      drawText(x + 21f, y - 8f, boldFont, 10.5f, text, successText);
    }

    private void drawFooter() throws IOException {
      drawLine(MARGIN, 52f, MARGIN + CONTENT_WIDTH, 52f, new Color(226, 232, 240), 0.6f);
      drawText(
          MARGIN,
          34f,
          regularFont,
          8f,
          "FHIR R4 QuestionnaireResponse - lesbare PDF/A-Darstellung der strukturierten FHIR-Daten",
          mutedColor
      );
      drawText(
          PAGE_WIDTH - MARGIN - 44f,
          34f,
          regularFont,
          8f,
          "Seite " + pageNumber,
          mutedColor
      );
    }

    private void ensureSpace(float neededHeight) throws IOException {
      if (y - neededHeight < 72f) {
        newPage(false);
      }
    }

    private float cardHeight(List<KeyValue> values, float width) throws IOException {
      float labelWidth = labelColumnWidth(width);
      float valueWidth = width - 28f - labelWidth - 16f;
      float height = 38f;

      for (KeyValue value : values) {
        int labelLines = wrap(
            value.key().toUpperCase(Locale.GERMAN),
            labelWidth,
            regularFont,
            8f
        ).size();

        int valueLines = wrap(value.value(), valueWidth, regularFont, 9.5f).size();
        height += Math.max(labelLines, valueLines) * 12f + 8f;
      }

      return Math.max(76f, height + 10f);
    }

    private float labelColumnWidth(float width) {
      if (width >= CONTENT_WIDTH - 1f) {
        return 156f;
      }
      return 92f;
    }

    private void drawCard(
        float x,
        float top,
        float width,
        float height,
        String title,
        List<KeyValue> values
    ) throws IOException {
      drawRect(x, top - height, width, height, cardBackground, borderColor);
      drawText(x + 14f, top - 23f, boldFont, 12f, title, textColor);

      float labelWidth = labelColumnWidth(width);
      float valueX = x + 14f + labelWidth + 16f;
      float valueWidth = width - 28f - labelWidth - 16f;
      float valueY = top - 45f;

      for (KeyValue value : values) {
        List<String> labelLines = wrap(
            value.key().toUpperCase(Locale.GERMAN),
            labelWidth,
            regularFont,
            8f
        );
        List<String> valueLines = wrap(value.value(), valueWidth, regularFont, 9.5f);

        float lineY = valueY;
        for (String labelLine : labelLines) {
          drawText(x + 14f, lineY, regularFont, 8f, labelLine, mutedColor);
          lineY -= 12f;
        }

        lineY = valueY;
        for (String valueLine : valueLines) {
          drawText(valueX, lineY, regularFont, 9.5f, valueLine, textColor);
          lineY -= 12f;
        }

        valueY -= Math.max(labelLines.size(), valueLines.size()) * 12f + 8f;
      }
    }

    private void drawAnswerCard(String question, String answer, int depth) throws IOException {
      float x = MARGIN + depth * 14f;
      float width = CONTENT_WIDTH - depth * 14f;

      List<String> questionLines = wrap(question, width - 26f, boldFont, 10.5f);
      List<String> answerLines = wrap(answer, width - 46f, regularFont, 11f);

      float height = 24f + questionLines.size() * 13f + answerLines.size() * 14f + 14f;
      ensureSpace(height + 10f);

      drawRect(x, y - height, width, height, Color.WHITE, borderColor);

      float textY = y - 18f;
      for (String line : questionLines) {
        drawText(x + 13f, textY, boldFont, 10.5f, line, textColor);
        textY -= 13f;
      }

      textY -= 3f;
      float answerBoxHeight = answerLines.size() * 14f + 10f;
      fillRect(x + 13f, textY - answerBoxHeight + 4f, width - 26f, answerBoxHeight, lightBlue);

      textY -= 14f;
      for (String line : answerLines) {
        drawText(x + 23f, textY, regularFont, 11f, line, textColor);
        textY -= 14f;
      }

      y -= height + 10f;
    }

    private void drawSectionTitle(String title) throws IOException {
      ensureSpace(42f);
      drawText(MARGIN, y, boldFont, 16f, title, textColor);
      drawLine(MARGIN, y - 10f, MARGIN + CONTENT_WIDTH, y - 10f, borderColor, 0.8f);
      y -= 30f;
    }

    private void fillRect(float x, float y, float width, float height, Color fill) throws IOException {
      content.setNonStrokingColor(fill);
      content.addRect(x, y, width, height);
      content.fill();
    }

    private void drawRect(
        float x,
        float y,
        float width,
        float height,
        Color fill,
        Color stroke
    ) throws IOException {
      if (fill != null) {
        content.setNonStrokingColor(fill);
      }
      if (stroke != null) {
        content.setStrokingColor(stroke);
      }

      content.addRect(x, y, width, height);

      if (fill != null && stroke != null) {
        content.fillAndStroke();
      } else if (fill != null) {
        content.fill();
      } else {
        content.stroke();
      }
    }

    private void drawLine(
        float x1,
        float y1,
        float x2,
        float y2,
        Color color,
        float width
    ) throws IOException {
      content.setStrokingColor(color);
      content.setLineWidth(width);
      content.moveTo(x1, y1);
      content.lineTo(x2, y2);
      content.stroke();
    }

    private void drawText(
        float x,
        float y,
        PDFont font,
        float size,
        String text,
        Color color
    ) throws IOException {
      content.beginText();
      content.setNonStrokingColor(color);
      content.setFont(font, size);
      content.newLineAtOffset(x, y);
      content.showText(normalizeText(text));
      content.endText();
    }

    private List<String> wrap(
        String text,
        float maxWidth,
        PDFont font,
        float fontSize
    ) throws IOException {
      String clean = normalizeText(text);
      if (clean.isBlank()) {
        return List.of("-");
      }

      List<String> lines = new ArrayList<>();
      String[] words = clean.split("\\s+");
      StringBuilder line = new StringBuilder();

      for (String word : words) {
        if (line.isEmpty()) {
          if (textWidth(word, font, fontSize) <= maxWidth) {
            line.append(word);
          } else {
            lines.addAll(splitLongWord(word, maxWidth, font, fontSize));
          }
          continue;
        }

        String candidate = line + " " + word;
        if (textWidth(candidate, font, fontSize) <= maxWidth) {
          line.append(' ').append(word);
        } else {
          lines.add(line.toString());
          line.setLength(0);

          if (textWidth(word, font, fontSize) <= maxWidth) {
            line.append(word);
          } else {
            lines.addAll(splitLongWord(word, maxWidth, font, fontSize));
          }
        }
      }

      if (!line.isEmpty()) {
        lines.add(line.toString());
      }

      return lines.isEmpty() ? List.of("-") : lines;
    }

    private List<String> splitLongWord(
        String word,
        float maxWidth,
        PDFont font,
        float fontSize
    ) throws IOException {
      List<String> parts = new ArrayList<>();
      String remaining = word;

      while (!remaining.isEmpty()) {
        int cut = remaining.length();

        while (cut > 1 && textWidth(remaining.substring(0, cut), font, fontSize) > maxWidth) {
          cut--;
        }

        parts.add(remaining.substring(0, cut));
        remaining = remaining.substring(cut);
      }

      return parts;
    }

    private float textWidth(String text, PDFont font, float size) throws IOException {
      return font.getStringWidth(normalizeText(text)) / 1000f * size;
    }

    private String normalizeText(String value) {
      if (value == null || value.isBlank()) {
        return "-";
      }

      return value
          .replace('\n', ' ')
          .replace('\r', ' ')
          .replace("\u2013", "-")
          .replace("\u2014", "-")
          .replace("\u2018", "'")
          .replace("\u2019", "'")
          .replace("\u201C", "\"")
          .replace("\u201D", "\"")
          .replace("\u00B7", "-")
          .trim();
    }

    private String answerText(QuestionnaireResponse.QuestionnaireResponseItemAnswerComponent answer) {
      if (!answer.hasValue()) {
        return "-";
      }

      Type value = answer.getValue();

      if (value instanceof BooleanType b) {
        return b.booleanValue() ? "Ja" : "Nein";
      }
      if (value instanceof DateType d) {
        return d.asStringValue();
      }
      if (value instanceof DateTimeType d) {
        return d.asStringValue();
      }
      if (value instanceof TimeType t) {
        return t.asStringValue();
      }
      if (value instanceof IntegerType i) {
        return Integer.toString(i.getValue());
      }
      if (value instanceof DecimalType d) {
        return d.asStringValue();
      }
      if (value instanceof StringType s) {
        return s.asStringValue();
      }
      if (value instanceof Coding c) {
        return c.hasDisplay() ? c.getDisplay() : c.getCode();
      }
      if (value instanceof Quantity q) {
        return q.getValue() + (q.hasUnit() ? " " + q.getUnit() : "");
      }
      if (value instanceof Reference r) {
        return r.hasDisplay() ? r.getDisplay() : r.getReference();
      }

      return value.primitiveValue() == null ? value.toString() : value.primitiveValue();
    }

    private String patientName(Patient patient) {
      if (!patient.hasName()) {
        return "-";
      }

      HumanName name = patient.getNameFirstRep();
      String fullName = (
          (name.hasGiven() ? name.getGivenAsSingleString() + " " : "")
              + (name.hasFamily() ? name.getFamily() : "")
      ).trim();

      return fullName.isBlank() ? "-" : fullName;
    }

    private String birthDate(Patient patient) {
      return patient.hasBirthDateElement()
          ? patient.getBirthDateElement().asStringValue()
          : "-";
    }

    private String questionnaireTitle(Questionnaire questionnaire) {
      return questionnaire.hasTitle()
          ? questionnaire.getTitle()
          : FhirService.toReference(questionnaire);
    }

    private String encounterReason(Encounter encounter) {
      if (encounter.hasReasonCode() && encounter.getReasonCodeFirstRep().hasText()) {
        return encounter.getReasonCodeFirstRep().getText();
      }
      return "Behandlungskontakt";
    }

    private String authoredDate(QuestionnaireResponse response, ScreeningSession session) {
      if (response.hasAuthored()) {
        return new SimpleDateFormat("dd.MM.yyyy HH:mm").format(response.getAuthored());
      }

      if (session.getCompletedAt() == null) {
        return "-";
      }

      return DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
          .withZone(ZoneId.systemDefault())
          .format(session.getCompletedAt());
    }

    private KeyValue line(String key, String value) {
      return new KeyValue(key, value == null || value.isBlank() ? "-" : value);
    }
  }

  private record KeyValue(String key, String value) {}
}
