package de.fbeta.oncology;

import ca.uhn.fhir.context.FhirContext;
import de.fbeta.oncology.exception.ApiException;
import de.fbeta.oncology.mapper.QuestionnaireResponseMapper;
import de.fbeta.oncology.model.ScreeningSession;
import org.hl7.fhir.r4.model.Coding;
import org.hl7.fhir.r4.model.Questionnaire;
import org.hl7.fhir.r4.model.QuestionnaireResponse;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ObsQuestionnaireIntegrationTest {
  private final QuestionnaireResponseMapper mapper = new QuestionnaireResponseMapper();

  private Questionnaire bundledQuestionnaire() throws Exception {
    try (InputStream stream = getClass().getResourceAsStream("/questionnaires/onko-basisscreening.json")) {
      assertNotNull(stream, "Bundled Questionnaire must be on the application classpath");
      Questionnaire q = (Questionnaire) FhirContext.forR4Cached().newJsonParser()
          .parseResource(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
      assertEquals("0.3.0", q.getVersion());
      assertEquals("qst-onko-basisscreening-tx-full-coded-lhc-preview", q.getIdElement().getIdPart());
      return q;
    }
  }

  private ScreeningSession session() {
    ScreeningSession session = new ScreeningSession();
    session.setId(UUID.randomUUID());
    session.setPatientFhirId("Patient/verified");
    session.setEncounterFhirId("Encounter/verified");
    return session;
  }

  private void collectRequiredAnswers(List<Questionnaire.QuestionnaireItemComponent> items,
      List<Map<String, Object>> result) {
    for (Questionnaire.QuestionnaireItemComponent item : items) {
      if (item.getRequired() && item.hasAnswerOption()) {
        Coding code = (Coding) item.getAnswerOptionFirstRep().getValue();
        result.add(Map.of("linkId", item.getLinkId(), "answer", List.of(Map.of(
            "valueCoding", Map.of("system", code.getSystem(), "code", code.getCode())))));
      }
      collectRequiredAnswers(item.getItem(), result);
    }
  }

  private Map<String, Object> input(Questionnaire questionnaire) {
    List<Map<String, Object>> items = new ArrayList<>();
    collectRequiredAnswers(questionnaire.getItem(), items);
    assertEquals(23, items.size(), "All required PRO-CTCAE items are covered");
    Map<String, Object> response = new HashMap<>();
    response.put("resourceType", "QuestionnaireResponse");
    response.put("status", "completed");
    response.put("subject", Map.of("reference", "Patient/forged"));
    response.put("encounter", Map.of("reference", "Encounter/forged"));
    response.put("item", items);
    return response;
  }

  private QuestionnaireResponse.QuestionnaireResponseItemComponent find(
      List<QuestionnaireResponse.QuestionnaireResponseItemComponent> items, String linkId) {
    for (QuestionnaireResponse.QuestionnaireResponseItemComponent item : items) {
      if (linkId.equals(item.getLinkId())) return item;
      QuestionnaireResponse.QuestionnaireResponseItemComponent found = find(item.getItem(), linkId);
      if (found != null) return found;
    }
    return null;
  }

  @Test
  void preservesAllCodedAnswersAndReplacesClientIdentity() throws Exception {
    Questionnaire questionnaire = bundledQuestionnaire();
    Map<String, Object> payload = input(questionnaire);
    QuestionnaireResponse result = mapper.mapFromFhirResponse(session(), questionnaire, payload);
    assertEquals("Patient/verified", result.getSubject().getReference());
    assertEquals("Encounter/verified", result.getEncounter().getReference());
    assertEquals(questionnaire.getUrl() + "|0.3.0", result.getQuestionnaire());
    var pain = find(result.getItem(), "proctcae-48a-frq");
    assertNotNull(pain);
    assertTrue(pain.getAnswerFirstRep().getValue() instanceof Coding);
    assertEquals("proctcae-frequency-0", pain.getAnswerFirstRep().getValueCoding().getCode());
  }

  @Test
  void preservesMultiplePsks26Codes() throws Exception {
    Questionnaire questionnaire = bundledQuestionnaire();
    Map<String, Object> payload = input(questionnaire);
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> items = (List<Map<String, Object>>) payload.get("item");
    String system = "https://fbeta.de/fhir/CodeSystem/onko-questionnaire-answer-codes";
    items.add(Map.of("linkId", "psks26.needs", "answer", List.of(
        Map.of("valueCoding", Map.of("system", system, "code", "social-care-support")),
        Map.of("valueCoding", Map.of("system", system, "code", "social-rehabilitation"))
    )));
    QuestionnaireResponse result = mapper.mapFromFhirResponse(session(), questionnaire, payload);
    var psks = find(result.getItem(), "psks26.needs");
    assertNotNull(psks);
    assertEquals(2, psks.getAnswer().size());
    assertEquals("social-care-support", psks.getAnswer().get(0).getValueCoding().getCode());
    assertEquals("social-rehabilitation", psks.getAnswer().get(1).getValueCoding().getCode());
  }

  @Test
  void rejectsUnknownLinkIdsAndInvalidCodedOptions() throws Exception {
    Questionnaire q = bundledQuestionnaire();
    Map<String, Object> unknown = input(q);
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> unknownItems = (List<Map<String, Object>>) unknown.get("item");
    unknownItems.add(Map.of("linkId", "fake-item", "answer", List.of(Map.of("valueString", "x"))));
    assertThrows(ApiException.class, () -> mapper.mapFromFhirResponse(session(), q, unknown));

    Map<String, Object> badCoding = input(q);
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> codedItems = (List<Map<String, Object>>) badCoding.get("item");
    codedItems.set(0, Map.of("linkId", "proctcae-48a-frq", "answer", List.of(Map.of(
        "valueCoding", Map.of("system", "https://fake.example", "code", "not-allowed")))));
    assertThrows(ApiException.class, () -> mapper.mapFromFhirResponse(session(), q, badCoding));
  }

  @Test
  void rejectsMissingMandatorySymptomAnswer() throws Exception {
    Questionnaire q = bundledQuestionnaire();
    Map<String, Object> payload = input(q);
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> items = (List<Map<String, Object>>) payload.get("item");
    items.removeIf(i -> "proctcae-48a-frq".equals(i.get("linkId")));
    assertThrows(ApiException.class, () -> mapper.mapFromFhirResponse(session(), q, payload));
  }
}
