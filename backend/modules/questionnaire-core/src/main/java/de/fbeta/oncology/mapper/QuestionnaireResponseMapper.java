package de.fbeta.oncology.mapper;

import ca.uhn.fhir.context.FhirContext;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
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

  /**
   * Map a full FHIR R4 QuestionnaireResponse produced by LHC-Forms. Values stay
   * typed (especially valueCoding), and repeating choice answers are retained.
   * We rebuild the response from the server-stored Questionnaire so that no
   * client-supplied patient, encounter, identifier or questionnaire reference
   * is accepted.
   */
  public QuestionnaireResponse mapFromFhirResponse(
      ScreeningSession session,
      Questionnaire questionnaire,
      Map<String, Object> input
  ) {
    if (!"QuestionnaireResponse".equals(input.get("resourceType"))) {
      throw ApiException.validation("resourceType must be QuestionnaireResponse");
    }
    QuestionnaireResponse submitted;
    try {
      String json = new ObjectMapper().writeValueAsString(input);
      submitted = (QuestionnaireResponse) FhirContext.forR4Cached()
          .newJsonParser().parseResource(json);
    } catch (Exception e) {
      throw ApiException.validation("Invalid FHIR QuestionnaireResponse JSON");
    }

    Map<String, Questionnaire.QuestionnaireItemComponent> definitions = new HashMap<>();
    indexItems(questionnaire.getItem(), definitions);
    Map<String, List<Type>> submittedAnswers = new HashMap<>();
    Set<String> seenItems = new HashSet<>();
    gatherTypedAnswers(submitted.getItem(), definitions, submittedAnswers, seenItems);
    validateRequiredTypedItems(questionnaire.getItem(), submittedAnswers);

    QuestionnaireResponse result = new QuestionnaireResponse();
    result.setStatus(QuestionnaireResponse.QuestionnaireResponseStatus.COMPLETED);
    if (questionnaire.hasUrl()) {
      result.setQuestionnaire(questionnaire.getUrl()
          + (questionnaire.hasVersion() ? "|" + questionnaire.getVersion() : ""));
    }
    result.setSubject(new Reference(session.getPatientFhirId()));
    result.setEncounter(new Reference(session.getEncounterFhirId()));
    result.setAuthored(java.util.Date.from(Instant.now()));
    result.setIdentifier(new Identifier()
        .setSystem("http://localhost:8080/screening-session")
        .setValue(session.getId().toString()));
    addTypedResponseItems(questionnaire.getItem(), result.getItem(), submittedAnswers);
    return result;
  }

  private void gatherTypedAnswers(
      List<QuestionnaireResponse.QuestionnaireResponseItemComponent> items,
      Map<String, Questionnaire.QuestionnaireItemComponent> definitions,
      Map<String, List<Type>> answers,
      Set<String> seenItems
  ) {
    for (QuestionnaireResponse.QuestionnaireResponseItemComponent item : items) {
      String linkId = item.getLinkId();
      Questionnaire.QuestionnaireItemComponent definition = definitions.get(linkId);
      if (definition == null) {
        throw ApiException.validation("Unknown answer linkId: " + linkId);
      }
      if (!seenItems.add(linkId)) {
        throw ApiException.validation("Duplicate response linkId: " + linkId);
      }
      if (item.hasAnswer()) {
        if (!isAnswerable(definition)) {
          throw ApiException.validation("Cannot answer display/group item: " + linkId);
        }
        if (!definition.getRepeats() && item.getAnswer().size() > 1) {
          throw ApiException.validation("Multiple answers not allowed for: " + linkId);
        }
        List<Type> values = new ArrayList<>();
        for (QuestionnaireResponse.QuestionnaireResponseItemAnswerComponent answer : item.getAnswer()) {
          Type value = answer.getValue();
          validateTypedValue(definition, value);
          values.add(value.copy());
          // Answer.item nesting is not used by the bundled questionnaire.
          if (answer.hasItem()) {
            throw ApiException.validation("Nested answer items are unsupported: " + linkId);
          }
        }
        answers.put(linkId, values);
      }
      gatherTypedAnswers(item.getItem(), definitions, answers, seenItems);
    }
  }

  private void validateTypedValue(Questionnaire.QuestionnaireItemComponent item, Type value) {
    if (value == null) {
      throw ApiException.validation("Missing answer value for: " + item.getLinkId());
    }
    boolean valid = switch (item.getType()) {
      case CHOICE, OPENCHOICE -> value instanceof Coding || value instanceof StringType;
      case DECIMAL -> value instanceof DecimalType;
      case INTEGER -> value instanceof IntegerType;
      case BOOLEAN -> value instanceof BooleanType;
      case STRING, TEXT -> value instanceof StringType;
      case DATE -> value instanceof DateType;
      case DATETIME -> value instanceof DateTimeType;
      default -> false;
    };
    if (!valid) {
      throw ApiException.validation("Invalid answer type for " + item.getLinkId());
    }
    if (item.hasAnswerOption()) {
      // For coded choice questions, only accept one of the defined system/code pairs.
      // Open choices may additionally accept free text.
      boolean allowed = item.getAnswerOption().stream().anyMatch(option -> {
        Type expected = option.getValue();
        if (expected instanceof Coding candidate && value instanceof Coding selected) {
          return candidate.getSystem().equals(selected.getSystem())
              && candidate.getCode().equals(selected.getCode());
        }
        return expected.equalsDeep(value);
      });
      if (!allowed && !(item.getType() == Questionnaire.QuestionnaireItemType.OPENCHOICE
          && value instanceof StringType)) {
        throw ApiException.validation("Answer is not in the defined options: " + item.getLinkId());
      }
    }
  }

  private void validateRequiredTypedItems(
      List<Questionnaire.QuestionnaireItemComponent> items,
      Map<String, List<Type>> answers
  ) {
    for (Questionnaire.QuestionnaireItemComponent item : items) {
      if (item.getRequired() && isAnswerable(item)
          && (answers.get(item.getLinkId()) == null || answers.get(item.getLinkId()).isEmpty())) {
        throw ApiException.validation("Required answer missing: " + item.getLinkId());
      }
      validateRequiredTypedItems(item.getItem(), answers);
    }
  }

  private void addTypedResponseItems(
      List<Questionnaire.QuestionnaireItemComponent> definitions,
      List<QuestionnaireResponse.QuestionnaireResponseItemComponent> output,
      Map<String, List<Type>> answers
  ) {
    for (Questionnaire.QuestionnaireItemComponent definition : definitions) {
      List<Type> values = answers.get(definition.getLinkId());
      QuestionnaireResponse.QuestionnaireResponseItemComponent result =
          new QuestionnaireResponse.QuestionnaireResponseItemComponent();
      result.setLinkId(definition.getLinkId());
      result.setText(definition.getText());
      if (values != null) {
        for (Type value : values) {
          result.addAnswer().setValue(value.copy());
        }
      }
      addTypedResponseItems(definition.getItem(), result.getItem(), answers);
      if (result.hasAnswer() || result.hasItem()) {
        output.add(result);
      }
    }
  }

  public QuestionnaireResponse map(
      ScreeningSession session,
      Questionnaire questionnaire,
      Map<String, Object> answers
  ) {
    log.debug(
        "Mapping answers to QuestionnaireResponse sessionId={} questionnaire={} answerCount={}",
        session.getId(),
        FhirService.toReference(questionnaire),
        answers.size()
    );

    Map<String, Questionnaire.QuestionnaireItemComponent> itemByLinkId = new HashMap<>();
    indexItems(questionnaire.getItem(), itemByLinkId);

    for (String key : answers.keySet()) {
      if (!itemByLinkId.containsKey(key)) {
        throw ApiException.validation("Unknown answer linkId: " + key);
      }
    }

    validateRequiredItems(questionnaire.getItem(), answers);

    QuestionnaireResponse qr = new QuestionnaireResponse();
    qr.setStatus(QuestionnaireResponse.QuestionnaireResponseStatus.COMPLETED);

    if (questionnaire.hasUrl()) {
      qr.setQuestionnaire(
          questionnaire.getUrl() +
              (questionnaire.hasVersion() ? "|" + questionnaire.getVersion() : "")
      );
    }

    qr.setSubject(new Reference(session.getPatientFhirId()));
    qr.setEncounter(new Reference(session.getEncounterFhirId()));
    qr.setAuthored(java.util.Date.from(Instant.now()));
    qr.setIdentifier(new Identifier()
        .setSystem("http://localhost:8080/screening-session")
        .setValue(session.getId().toString()));

    addResponseItems(questionnaire.getItem(), qr.getItem(), answers);

    log.debug("Mapped QuestionnaireResponse items={} sessionId={}", qr.getItem().size(), session.getId());
    return qr;
  }

  private void indexItems(
      List<Questionnaire.QuestionnaireItemComponent> items,
      Map<String, Questionnaire.QuestionnaireItemComponent> itemByLinkId
  ) {
    for (Questionnaire.QuestionnaireItemComponent item : items) {
      if (item.hasLinkId()) {
        if (itemByLinkId.put(item.getLinkId(), item) != null) {
          throw ApiException.validation("Duplicate questionnaire linkId: " + item.getLinkId());
        }
      }

      if (item.hasItem()) {
        indexItems(item.getItem(), itemByLinkId);
      }
    }
  }

  private void validateRequiredItems(
      List<Questionnaire.QuestionnaireItemComponent> items,
      Map<String, Object> answers
  ) {
    for (Questionnaire.QuestionnaireItemComponent item : items) {
      if (item.getRequired() && isAnswerable(item) && !answers.containsKey(item.getLinkId())) {
        throw ApiException.validation("Required answer missing: " + item.getLinkId());
      }

      if (item.hasItem()) {
        validateRequiredItems(item.getItem(), answers);
      }
    }
  }

  private boolean isAnswerable(Questionnaire.QuestionnaireItemComponent item) {
    return item.getType() != Questionnaire.QuestionnaireItemType.GROUP
        && item.getType() != Questionnaire.QuestionnaireItemType.DISPLAY
        && item.getType() != Questionnaire.QuestionnaireItemType.NULL;
  }

  private void addResponseItems(
      List<Questionnaire.QuestionnaireItemComponent> questionnaireItems,
      List<QuestionnaireResponse.QuestionnaireResponseItemComponent> responseItems,
      Map<String, Object> answers
  ) {
    for (Questionnaire.QuestionnaireItemComponent questionnaireItem : questionnaireItems) {
      boolean hasAnswer = answers.containsKey(questionnaireItem.getLinkId());
      boolean hasChildren = questionnaireItem.hasItem();

      if (!hasAnswer && !hasChildren) {
        continue;
      }

      QuestionnaireResponse.QuestionnaireResponseItemComponent responseItem =
          new QuestionnaireResponse.QuestionnaireResponseItemComponent();

      responseItem.setLinkId(questionnaireItem.getLinkId());
      responseItem.setText(questionnaireItem.getText());

      if (hasAnswer) {
        responseItem.addAnswer()
            .setValue(toAnswerType(questionnaireItem, answers.get(questionnaireItem.getLinkId())));
      }

      if (hasChildren) {
        addResponseItems(questionnaireItem.getItem(), responseItem.getItem(), answers);
      }

      if (responseItem.hasAnswer() || responseItem.hasItem()) {
        responseItems.add(responseItem);
      }
    }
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
