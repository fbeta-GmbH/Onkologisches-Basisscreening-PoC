package de.fbeta.oncology.fhir;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.parser.DataFormatException;
import ca.uhn.fhir.rest.api.MethodOutcome;
import ca.uhn.fhir.rest.client.api.IGenericClient;
import de.fbeta.oncology.dto.CreateEncounterRequest;
import de.fbeta.oncology.dto.EncounterDto;
import de.fbeta.oncology.dto.PatientSummaryDto;
import de.fbeta.oncology.dto.QuestionnaireSummaryDto;
import de.fbeta.oncology.exception.ApiException;
import org.hl7.fhir.r4.model.*;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class FhirService {
  private final IGenericClient client;
  private final FhirContext fhirContext;
  private final ObjectMapper objectMapper;

  public FhirService(IGenericClient client, FhirContext fhirContext, ObjectMapper objectMapper) {
    this.client = client;
    this.fhirContext = fhirContext;
    this.objectMapper = objectMapper;
  }

  public List<PatientSummaryDto> searchPatients(String query) {
    Bundle bundle;
    if (query == null || query.isBlank()) {
      bundle = client.search()
          .forResource(Patient.class)
          .returnBundle(Bundle.class)
          .execute();
    } else {
      bundle = client.search()
          .forResource(Patient.class)
          .where(Patient.NAME.matches().value(query.trim()))
          .returnBundle(Bundle.class)
          .execute();
    }
    List<PatientSummaryDto> result = new ArrayList<>();
    for (Bundle.BundleEntryComponent entry : bundle.getEntry()) {
      if (entry.getResource() instanceof Patient p) result.add(toPatientSummary(p));
    }
    return result;
  }

  public Patient getPatient(String id) {
    try {
      return client.read().resource(Patient.class).withId(normalizeIdPart(id)).execute();
    } catch (Exception e) {
      throw ApiException.notFound("Patient not found: " + id);
    }
  }

  public Encounter getEncounter(String id) {
    try {
      return client.read().resource(Encounter.class).withId(normalizeIdPart(id)).execute();
    } catch (Exception e) {
      throw ApiException.notFound("Encounter not found: " + id);
    }
  }

  public Questionnaire getQuestionnaire(String id) {
    try {
      return client.read().resource(Questionnaire.class).withId(normalizeIdPart(id)).execute();
    } catch (Exception e) {
      throw ApiException.notFound("Questionnaire not found: " + id);
    }
  }

  public QuestionnaireResponse getQuestionnaireResponse(String id) {
    try {
      return client.read().resource(QuestionnaireResponse.class).withId(normalizeIdPart(id)).execute();
    } catch (Exception e) {
      throw ApiException.notFound("QuestionnaireResponse not found: " + id);
    }
  }

  public List<EncounterDto> getEncountersForPatient(String patientId) {
    Bundle bundle = client.search().forResource(Encounter.class)
        .where(Encounter.SUBJECT.hasId(normalizeIdPart(patientId)))
        .returnBundle(Bundle.class).execute();
    List<EncounterDto> result = new ArrayList<>();
    for (Bundle.BundleEntryComponent entry : bundle.getEntry()) {
      if (entry.getResource() instanceof Encounter e) {
        result.add(toEncounterDto(e));
      }
    }
    return result;
  }

  public EncounterDto createEncounterForPatient(String patientId, CreateEncounterRequest request) {
    Patient patient = getPatient(patientId);

    Encounter encounter = new Encounter();
    encounter.setStatus(parseEncounterStatus(request.status()));
    encounter.setSubject(new Reference(toReference(patient)));
    encounter.setClass_(new Coding("http://terminology.hl7.org/CodeSystem/v3-ActCode", "AMB", "ambulatory"));
    encounter.addType(new CodeableConcept().setText(blankToDefault(request.type(), "Onkologischer Kontakt")));
    encounter.addReasonCode(new CodeableConcept().setText(request.reason().trim()));

    Date start = parseStart(request.startedAt());
    if (start != null) {
      encounter.setPeriod(new Period().setStart(start));
    }

    String createdReference = createEncounter(encounter);
    return toEncounterDto(getEncounter(createdReference));
  }

  public EncounterDto toEncounterDto(Encounter encounter) {
    String reason = encounter.hasReasonCode() && encounter.getReasonCodeFirstRep().hasText()
        ? encounter.getReasonCodeFirstRep().getText()
        : null;
    String type = encounter.hasType() && encounter.getTypeFirstRep().hasText()
        ? encounter.getTypeFirstRep().getText()
        : null;
    String startedAt = encounter.hasPeriod() && encounter.getPeriod().hasStart()
        ? encounter.getPeriod().getStartElement().asStringValue()
        : null;
    String subject = encounter.hasSubject() ? encounter.getSubject().getReference() : null;
    return new EncounterDto(
        toReference(encounter),
        encounter.getStatus() == null ? null : encounter.getStatus().toCode(),
        subject,
        type,
        reason,
        startedAt
    );
  }

  public List<QuestionnaireSummaryDto> getActiveQuestionnaires() {
    Bundle bundle = client.search().forResource(Questionnaire.class)
        .where(Questionnaire.STATUS.exactly().code(Enumerations.PublicationStatus.ACTIVE.toCode()))
        .returnBundle(Bundle.class).execute();
    List<QuestionnaireSummaryDto> result = new ArrayList<>();
    for (Bundle.BundleEntryComponent entry : bundle.getEntry()) {
      if (entry.getResource() instanceof Questionnaire q) {
        result.add(toQuestionnaireSummary(q));
      }
    }
    return result;
  }

  public QuestionnaireSummaryDto uploadQuestionnaireJson(String questionnaireJson) {
    Questionnaire questionnaire = parseQuestionnaire(questionnaireJson);
    validateUploadQuestionnaire(questionnaire);

    // For MVP uploads the FHIR server should assign the persistent id.
    // Canonical url/version stay untouched; resource id from the JSON is ignored.
    questionnaire.setId((String) null);
    if (!questionnaire.hasStatus()) {
      questionnaire.setStatus(Enumerations.PublicationStatus.ACTIVE);
    }

    String reference = createQuestionnaire(questionnaire);
    Questionnaire saved = getQuestionnaire(reference);
    return toQuestionnaireSummary(saved);
  }

  public Map<String, Object> toJsonMap(Resource resource) {
    try {
      String json = fhirContext.newJsonParser().encodeResourceToString(resource);
      return objectMapper.readValue(json, new TypeReference<>() {});
    } catch (Exception e) {
      throw ApiException.validation("Could not serialize FHIR resource");
    }
  }

  public String createQuestionnaireResponse(QuestionnaireResponse qr) {
    MethodOutcome outcome = client.create().resource(qr).execute();
    return "QuestionnaireResponse/" + outcome.getId().getIdPart();
  }

  public String createPatient(Patient patient) {
    MethodOutcome outcome = client.create().resource(patient).execute();
    return "Patient/" + outcome.getId().getIdPart();
  }

  public String createEncounter(Encounter encounter) {
    MethodOutcome outcome = client.create().resource(encounter).execute();
    return "Encounter/" + outcome.getId().getIdPart();
  }
  public MethodOutcome upsertPatientByIdentifier(Patient patient, String system, String value) {
    if (system == null || system.isBlank() || value == null || value.isBlank()) {
      throw ApiException.validation("Patient identifier system and value are required");
    }
    patient.setId((String) null);
    return client.update()
        .resource(patient)
        .conditional()
        .where(Patient.IDENTIFIER.exactly().systemAndIdentifier(system, value))
        .execute();
  }

  public MethodOutcome upsertEncounterByIdentifier(Encounter encounter, String system, String value) {
    if (system == null || system.isBlank() || value == null || value.isBlank()) {
      throw ApiException.validation("Encounter identifier system and value are required");
    }
    encounter.setId((String) null);
    return client.update()
        .resource(encounter)
        .conditional()
        .where(Encounter.IDENTIFIER.exactly().systemAndIdentifier(system, value))
        .execute();
  }

  public String findPatientReferenceByIdentifier(String system, String value) {
    Bundle bundle = client.search()
        .forResource(Patient.class)
        .where(Patient.IDENTIFIER.exactly().systemAndIdentifier(system, value))
        .count(1)
        .returnBundle(Bundle.class)
        .execute();
    for (Bundle.BundleEntryComponent entry : bundle.getEntry()) {
      if (entry.getResource() instanceof Patient patient) {
        return toReference(patient);
      }
    }
    throw ApiException.notFound("Patient not found for identifier: " + system + "|" + value);
  }

  public String findEncounterReferenceByIdentifier(String system, String value) {
    Bundle bundle = client.search()
        .forResource(Encounter.class)
        .where(Encounter.IDENTIFIER.exactly().systemAndIdentifier(system, value))
        .count(1)
        .returnBundle(Bundle.class)
        .execute();
    for (Bundle.BundleEntryComponent entry : bundle.getEntry()) {
      if (entry.getResource() instanceof Encounter encounter) {
        return toReference(encounter);
      }
    }
    throw ApiException.notFound("Encounter not found for identifier: " + system + "|" + value);
  }


  public String createQuestionnaire(Questionnaire questionnaire) {
    MethodOutcome outcome = client.create().resource(questionnaire).execute();
    return "Questionnaire/" + outcome.getId().getIdPart();
  }

  public static String toReference(Resource resource) {
    return resource.fhirType() + "/" + resource.getIdElement().getIdPart();
  }

  public static String normalizeIdPart(String id) {
    if (id == null || id.isBlank()) throw ApiException.validation("FHIR id is required");
    int slash = id.indexOf('/');
    return slash >= 0 ? id.substring(slash + 1) : id;
  }

  public static String normalizeReference(String id) {
    if (id == null || id.isBlank()) throw ApiException.validation("FHIR reference is required");
    return id.contains("/") ? id : "Patient/" + id;
  }

  private Questionnaire parseQuestionnaire(String questionnaireJson) {
    if (questionnaireJson == null || questionnaireJson.isBlank()) {
      throw ApiException.validation("Questionnaire JSON must not be empty");
    }
    try {
      Resource resource = (Resource) fhirContext.newJsonParser().parseResource(questionnaireJson);
      if (!(resource instanceof Questionnaire questionnaire)) {
        throw ApiException.validation("Uploaded resource must be a FHIR R4 Questionnaire");
      }
      return questionnaire;
    } catch (DataFormatException | ClassCastException e) {
      throw ApiException.validation("Invalid FHIR Questionnaire JSON");
    }
  }

  private void validateUploadQuestionnaire(Questionnaire questionnaire) {
    if (!questionnaire.hasTitle()) {
      throw ApiException.validation("Questionnaire.title is required");
    }
    if (questionnaire.hasStatus() && questionnaire.getStatus() != Enumerations.PublicationStatus.ACTIVE) {
      throw ApiException.validation("Only active Questionnaires can be uploaded for the MVP");
    }
    if (!questionnaire.hasItem()) {
      throw ApiException.validation("Questionnaire.item must contain at least one item");
    }
    for (Questionnaire.QuestionnaireItemComponent item : questionnaire.getItem()) {
      validateQuestionnaireItem(item);
    }
  }

  private void validateQuestionnaireItem(Questionnaire.QuestionnaireItemComponent item) {
    if (!item.hasLinkId()) {
      throw ApiException.validation("Every Questionnaire.item needs a linkId");
    }
    if (!item.hasType()) {
      throw ApiException.validation("Questionnaire.item " + item.getLinkId() + " needs a type");
    }
    for (Questionnaire.QuestionnaireItemComponent child : item.getItem()) {
      validateQuestionnaireItem(child);
    }
  }

  private Encounter.EncounterStatus parseEncounterStatus(String status) {
    if (status == null || status.isBlank()) return Encounter.EncounterStatus.PLANNED;
    try {
      return Encounter.EncounterStatus.fromCode(status.trim());
    } catch (Exception e) {
      throw ApiException.validation("Unsupported Encounter status: " + status);
    }
  }

  private Date parseStart(String startedAt) {
    if (startedAt == null || startedAt.isBlank()) return null;
    String value = startedAt.trim();
    try {
      return Date.from(OffsetDateTime.parse(value).toInstant());
    } catch (Exception ignored) {
      // datetime-local from the browser has no timezone. Treat it as local server time.
    }
    try {
      return Date.from(LocalDateTime.parse(value).atZone(ZoneId.systemDefault()).toInstant());
    } catch (Exception ignored) {
    }
    try {
      return Date.from(LocalDate.parse(value).atStartOfDay(ZoneId.systemDefault()).toInstant());
    } catch (Exception e) {
      throw ApiException.validation("startedAt must be ISO date/time, for example 2026-05-20T10:30");
    }
  }

  private String blankToDefault(String value, String fallback) {
    return value == null || value.isBlank() ? fallback : value.trim();
  }

  public QuestionnaireSummaryDto toQuestionnaireSummary(Questionnaire q) {
    return new QuestionnaireSummaryDto(toReference(q), q.getTitle(), q.getVersion(), q.getUrl());
  }

  public PatientSummaryDto toPatientSummary(Patient p) {
    HumanName name = p.hasName() ? p.getNameFirstRep() : new HumanName();
    return new PatientSummaryDto(
        toReference(p),
        name.hasGiven() ? name.getGivenAsSingleString() : null,
        name.hasFamily() ? name.getFamily() : null,
        p.hasBirthDateElement() ? p.getBirthDateElement().asStringValue() : null
    );
  }
}
