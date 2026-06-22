package de.fbeta.oncology.mapper;

import de.fbeta.oncology.exception.ApiException;
import de.fbeta.oncology.fhir.FhirService;
import de.fbeta.oncology.model.ScreeningSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.hl7.fhir.r4.model.*;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class QuestionnaireResponseMapper {
  private static final Logger log = LoggerFactory.getLogger(QuestionnaireResponseMapper.class);

  public Map<String, Object> extractAnswers(Map<String, Object> questionnaireResponse) {
    log.debug("Extracting answers from QuestionnaireResponse payload keys={}", questionnaireResponse == null ? 0 : questionnaireResponse.size());
    Object itemsObject = questionnaireResponse.get("item");
    if (!(itemsObject instanceof List<?> items)) {
      throw ApiException.validation("questionnaireResponse.item is required");
    }
    Map<String, Object> answers = new HashMap<>();
    extractAnswersFromItems(items, answers);
    log.debug("Extracted {} answers from QuestionnaireResponse payload", answers.size());
    return answers;
  }

  @SuppressWarnings("unchecked")
  private void extractAnswersFromItems(List<?> items, Map<String, Object> answers) {
    for (Object itemObject : items) {
      if (!(itemObject instanceof Map<?, ?> rawItem)) continue;
      Map<String, Object> item = (Map<String, Object>) rawItem;
      Object linkIdObject = item.get("linkId");
      String linkId = linkIdObject == null ? null : String.valueOf(linkIdObject);

      Object answerObject = item.get("answer");
      if (linkId != null && answerObject instanceof List<?> answerList && !answerList.isEmpty()) {
        Object firstAnswer = answerList.get(0);
        if (firstAnswer instanceof Map<?, ?> rawAnswer) {
          Object value = extractAnswerValue((Map<String, Object>) rawAnswer);
          if (value != null) answers.put(linkId, value);
        }
      }

      Object nestedItems = item.get("item");
      if (nestedItems instanceof List<?> nestedList) extractAnswersFromItems(nestedList, answers);
    }
  }

  private Object extractAnswerValue(Map<String, Object> answer) {
    if (answer.containsKey("valueString")) return answer.get("valueString");
    if (answer.containsKey("valueInteger")) return answer.get("valueInteger");
    if (answer.containsKey("valueDecimal")) return answer.get("valueDecimal");
    if (answer.containsKey("valueBoolean")) return answer.get("valueBoolean");
    if (answer.containsKey("valueDate")) return answer.get("valueDate");
    if (answer.containsKey("valueCoding")) {
      Object codingObject = answer.get("valueCoding");
      if (codingObject instanceof Map<?, ?> coding) {
        Object code = coding.get("code");
        Object display = coding.get("display");
        return code != null ? String.valueOf(code) : display == null ? null : String.valueOf(display);
      }
    }
    return null;
  }

  public QuestionnaireResponse map(ScreeningSession session, Questionnaire questionnaire, Map<String, Object> answers) {
    log.debug("Mapping answers to QuestionnaireResponse sessionId={} questionnaire={} answerCount={}", session.getId(), FhirService.toReference(questionnaire), answers.size());
    Map<String, Questionnaire.QuestionnaireItemComponent> itemByLinkId = new HashMap<>();
    for (Questionnaire.QuestionnaireItemComponent item : questionnaire.getItem()) itemByLinkId.put(item.getLinkId(), item);

    for (String key : answers.keySet()) {
      if (!itemByLinkId.containsKey(key)) throw ApiException.validation("Unknown answer linkId: " + key);
    }
    for (Questionnaire.QuestionnaireItemComponent item : questionnaire.getItem()) {
      if (item.getRequired() && !answers.containsKey(item.getLinkId())) throw ApiException.validation("Required answer missing: " + item.getLinkId());
    }

    QuestionnaireResponse qr = new QuestionnaireResponse();
    qr.setStatus(QuestionnaireResponse.QuestionnaireResponseStatus.COMPLETED);
    if (questionnaire.hasUrl()) qr.setQuestionnaire(questionnaire.getUrl() + (questionnaire.hasVersion() ? "|" + questionnaire.getVersion() : ""));
    qr.setSubject(new Reference(session.getPatientFhirId()));
    qr.setEncounter(new Reference(session.getEncounterFhirId()));
    qr.setAuthored(java.util.Date.from(Instant.now()));
    qr.setIdentifier(new Identifier()
        .setSystem("http://localhost:8080/screening-session")
        .setValue(session.getId().toString()));

    for (Questionnaire.QuestionnaireItemComponent item : questionnaire.getItem()) {
      if (!answers.containsKey(item.getLinkId())) continue;
      QuestionnaireResponse.QuestionnaireResponseItemComponent qrItem = qr.addItem();
      qrItem.setLinkId(item.getLinkId());
      qrItem.setText(item.getText());
      qrItem.addAnswer().setValue(toAnswerType(item, answers.get(item.getLinkId())));
    }
    log.debug("Mapped QuestionnaireResponse items={} sessionId={}", qr.getItem().size(), session.getId());
    return qr;
  }

  private Type toAnswerType(Questionnaire.QuestionnaireItemComponent item, Object value) {
    if (value == null) throw ApiException.validation("Null value is not allowed for " + item.getLinkId());
    return switch (item.getType()) {
      case STRING, TEXT -> new StringType(String.valueOf(value));
      case INTEGER -> {
        Integer i = toInteger(value, item.getLinkId());
        if (("pain-level".equals(item.getLinkId()) || "fatigue-level".equals(item.getLinkId())) && (i < 0 || i > 10)) {
          throw ApiException.validation(item.getLinkId() + " must be between 0 and 10");
        }
        yield new IntegerType(i);
      }
      case DECIMAL -> new DecimalType(toBigDecimal(value, item.getLinkId()));
      case BOOLEAN -> new BooleanType(toBoolean(value, item.getLinkId()));
      case CHOICE -> new StringType(String.valueOf(value));
      case DATE -> new DateType(String.valueOf(value));
      default -> throw ApiException.validation("Unsupported questionnaire item type for MVP: " + item.getType().toCode());
    };
  }

  private Integer toInteger(Object value, String linkId) {
    if (value instanceof Integer i) return i;
    if (value instanceof Number n && Math.floor(n.doubleValue()) == n.doubleValue()) return n.intValue();
    throw ApiException.validation(linkId + " must be integer");
  }

  private BigDecimal toBigDecimal(Object value, String linkId) {
    if (value instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
    try { return new BigDecimal(String.valueOf(value)); } catch (Exception e) { throw ApiException.validation(linkId + " must be decimal"); }
  }

  private Boolean toBoolean(Object value, String linkId) {
    if (value instanceof Boolean b) return b;
    throw ApiException.validation(linkId + " must be boolean");
  }
}
