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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
  private static final Logger log = LoggerFactory.getLogger(FhirService.class);
  private final IGenericClient client;
  private final FhirContext fhirContext;
  private final ObjectMapper objectMapper;

  public FhirService(IGenericClient client, FhirContext fhirContext, ObjectMapper objectMapper) {
    this.client = client;
    this.fhirContext = fhirContext;
    this.objectMapper = objectMapper;
  }

  public List<PatientSummaryDto> searchPatients(String query) {
    log.debug("Searching patients queryPresent={}", query != null && !query.isBlank());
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
    log.debug("Found {} patients", result.size());
    return result;
  }

  public Patient getPatient(String id) {
    String normalizedId = normalizeIdPart(id);
    log.debug("Reading FHIR Patient id={}", normalizedId);
    try {
      Patient resource = client.read().resource(Patient.class).withId(normalizedId).execute();
      log.debug("Read FHIR Patient reference={}", toReference(resource));
      return resource;
    } catch (Exception e) {
      log.info("FHIR Patient not found id={}", normalizedId);
      log.debug("FHIR Patient read failed", e);
      throw ApiException.notFound("Patient not found: " + id);
    }
  }

  public Encounter getEncounter(String id) {
    String normalizedId = normalizeIdPart(id);
    log.debug("Reading FHIR Encounter id={}", normalizedId);
    try {
      Encounter resource = client.read().resource(Encounter.class).withId(normalizedId).execute();
      log.debug("Read FHIR Encounter reference={}", toReference(resource));
      return resource;
    } catch (Exception e) {
      log.info("FHIR Encounter not found id={}", normalizedId);
      log.debug("FHIR Encounter read failed", e);
      throw ApiException.notFound("Encounter not found: " + id);
    }
  }

  public Questionnaire getQuestionnaire(String id) {
    String normalizedId = normalizeIdPart(id);
    log.debug("Reading FHIR Questionnaire id={}", normalizedId);
    try {
      Questionnaire resource = client.read().resource(Questionnaire.class).withId(normalizedId).execute();
      log.debug("Read FHIR Questionnaire reference={}", toReference(resource));
      return resource;
    } catch (Exception e) {
      log.info("FHIR Questionnaire not found id={}", normalizedId);
      log.debug("FHIR Questionnaire read failed", e);
      throw ApiException.notFound("Questionnaire not found: " + id);
    }
  }

  public QuestionnaireResponse getQuestionnaireResponse(String id) {
    String normalizedId = normalizeIdPart(id);
    log.debug("Reading FHIR QuestionnaireResponse id={}", normalizedId);
    try {
      QuestionnaireResponse resource = client.read().resource(QuestionnaireResponse.class).withId(normalizedId).execute();
      log.debug("Read FHIR QuestionnaireResponse reference={}", toReference(resource));
      return resource;
    } catch (Exception e) {
      log.info("FHIR QuestionnaireResponse not found id={}", normalizedId);
      log.debug("FHIR QuestionnaireResponse read failed", e);
      throw ApiException.notFound("QuestionnaireResponse not found: " + id);
    }
  }

  public List<EncounterDto> getEncountersForPatient(String patientId) {
    String normalizedPatientId = normalizeIdPart(patientId);
    log.debug("Searching encounters for patientId={}", normalizedPatientId);
    Bundle bundle = client.search().forResource(Encounter.class)
        .where(Encounter.SUBJECT.hasId(normalizedPatientId))
        .returnBundle(Bundle.class).execute();
    List<EncounterDto> result = new ArrayList<>();
    for (Bundle.BundleEntryComponent entry : bundle.getEntry()) {
      if (entry.getResource() instanceof Encounter e) {
        result.add(toEncounterDto(e));
      }
    }
    log.debug("Found {} encounters for patientId={}", result.size(), normalizedPatientId);
    return result;
  }

  public EncounterDto createEncounterForPatient(String patientId, CreateEncounterRequest request) {
    log.info("Creating encounter for patientId={}", patientId);
    log.debug("Encounter request type={} status={} startedAtPresent={}", request.type(), request.status(), request.startedAt() != null && !request.startedAt().isBlank());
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
    log.info("Created encounter reference={} for patientId={}", createdReference, patientId);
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
    log.debug("Searching active questionnaires");
    Bundle bundle = client.search().forResource(Questionnaire.class)
        .where(Questionnaire.STATUS.exactly().code(Enumerations.PublicationStatus.ACTIVE.toCode()))
        .returnBundle(Bundle.class).execute();
    List<QuestionnaireSummaryDto> result = new ArrayList<>();
    for (Bundle.BundleEntryComponent entry : bundle.getEntry()) {
      if (entry.getResource() instanceof Questionnaire q) {
        result.add(toQuestionnaireSummary(q));
      }
    }
    log.debug("Found {} active questionnaires", result.size());
    return result;
  }

  public QuestionnaireSummaryDto uploadQuestionnaireJson(String questionnaireJson) {
    log.info("Uploading Questionnaire JSON payload");
    log.debug("Questionnaire JSON size={} chars", questionnaireJson == null ? 0 : questionnaireJson.length());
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
    log.info("Uploaded questionnaire reference={} title={}", reference, saved.getTitle());
    return toQuestionnaireSummary(saved);
  }

  public Map<String, Object> toJsonMap(Resource resource) {
    log.debug("Serializing FHIR resource type={} reference={}", resource.fhirType(), toReference(resource));
    try {
      String json = fhirContext.newJsonParser().encodeResourceToString(resource);
      return objectMapper.readValue(json, new TypeReference<>() {});
    } catch (Exception e) {
      throw ApiException.validation("Could not serialize FHIR resource");
    }
  }

  public String createQuestionnaireResponse(QuestionnaireResponse qr) {
    log.info("Creating FHIR QuestionnaireResponse subject={} encounter={}", qr.hasSubject() ? qr.getSubject().getReference() : null, qr.hasEncounter() ? qr.getEncounter().getReference() : null);
    MethodOutcome outcome = client.create().resource(qr).execute();
    String reference = "QuestionnaireResponse/" + outcome.getId().getIdPart();
    log.info("Created FHIR QuestionnaireResponse reference={}", reference);
    return reference;
  }

  public String createPatient(Patient patient) {
    log.debug("Creating FHIR Patient hasName={} hasBirthDate={}", patient.hasName(), patient.hasBirthDate());
    MethodOutcome outcome = client.create().resource(patient).execute();
    String reference = "Patient/" + outcome.getId().getIdPart();
    log.info("Created FHIR Patient reference={}", reference);
    return reference;
  }

  public String createEncounter(Encounter encounter) {
    log.debug("Creating FHIR Encounter subject={}", encounter.hasSubject() ? encounter.getSubject().getReference() : null);
    MethodOutcome outcome = client.create().resource(encounter).execute();
    String reference = "Encounter/" + outcome.getId().getIdPart();
    log.info("Created FHIR Encounter reference={}", reference);
    return reference;
  }
  public MethodOutcome upsertPatientByIdentifier(Patient patient, String system, String value) {
    log.info("Upserting FHIR Patient by identifier system={} valuePresent={}", system, value != null && !value.isBlank());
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
    log.info("Upserting FHIR Encounter by identifier system={} valuePresent={}", system, value != null && !value.isBlank());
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
    log.debug("Finding patient reference by identifier system={} valuePresent={}", system, value != null && !value.isBlank());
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
    log.debug("Finding encounter reference by identifier system={} valuePresent={}", system, value != null && !value.isBlank());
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
    log.info("Creating FHIR Questionnaire title={} url={}", questionnaire.getTitle(), questionnaire.getUrl());
    MethodOutcome outcome = client.create().resource(questionnaire).execute();
    String reference = "Questionnaire/" + outcome.getId().getIdPart();
    log.info("Created FHIR Questionnaire reference={}", reference);
    return reference;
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
      log.debug("Invalid FHIR Questionnaire JSON", e);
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
