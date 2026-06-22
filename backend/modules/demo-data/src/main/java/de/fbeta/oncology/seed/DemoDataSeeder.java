package de.fbeta.oncology.seed;

import de.fbeta.oncology.fhir.FhirService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.hl7.fhir.r4.model.*;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@RestController
@RequestMapping("/api/dev")
public class DemoDataSeeder {
  private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
  private static final String[] GIVEN_NAMES = {"Max", "Anna", "Mia", "Noah", "Lea", "Ben", "Emilia", "Paul", "Sofia", "Leon", "Lina", "Finn", "Marie", "Elias", "Clara", "Jonas", "Nina", "Tim", "Laura", "Felix"};
  private static final String[] FAMILY_NAMES = {"Muster", "Schneider", "Fischer", "Weber", "Meyer", "Wagner", "Becker", "Hoffmann", "Schulz", "Koch", "Richter", "Bauer", "Klein", "Wolf", "Neumann", "Schwarz", "Zimmermann", "Braun", "Krüger", "Hartmann"};
  private static final String[] ENCOUNTER_REASONS = {
      "Onkologisches Basisscreening - Erstvorstellung",
      "Onkologisches Basisscreening - Chemotherapieplanung",
      "Onkologisches Basisscreening - Verlaufskontrolle",
      "Onkologisches Basisscreening - Tumorboard-Nachbesprechung",
      "Onkologisches Basisscreening - Strahlentherapieplanung",
      "Onkologisches Basisscreening - Nachsorge"
  };

  private final FhirService fhirService;

  public DemoDataSeeder(FhirService fhirService) {
    this.fhirService = fhirService;
  }

  @PostMapping("/seed")
  public Map<String, Object> seed() {
    log.info("Starting demo data seeding");
    try {
      Random random = new Random();
      String questionnaireId = createBaselineQuestionnaire();
      List<String> patientIds = new ArrayList<>();
      List<String> encounterIds = new ArrayList<>();

      for (int i = 0; i < 20; i++) {
        Patient patient = new Patient();
        patient.addName().setFamily(FAMILY_NAMES[i % FAMILY_NAMES.length]).addGiven(GIVEN_NAMES[i % GIVEN_NAMES.length]);
        patient.setBirthDate(date(LocalDate.now().minusYears(35 + random.nextInt(45)).minusDays(random.nextInt(365))));
        patient.setGender(i % 2 == 0 ? Enumerations.AdministrativeGender.FEMALE : Enumerations.AdministrativeGender.MALE);
        String patientId = fhirService.createPatient(patient);
        patientIds.add(patientId);

        int encountersForPatient = 2 + random.nextInt(3);
        for (int j = 0; j < encountersForPatient; j++) {
          Encounter encounter = new Encounter();
          encounter.setStatus(j == 0 ? Encounter.EncounterStatus.INPROGRESS : Encounter.EncounterStatus.FINISHED);
          encounter.setSubject(new Reference(patientId));
          encounter.setClass_(new Coding("http://terminology.hl7.org/CodeSystem/v3-ActCode", "AMB", "ambulatory"));
          encounter.addType(new CodeableConcept().setText("Onkologischer Kontakt"));
          encounter.addReasonCode(new CodeableConcept().setText(ENCOUNTER_REASONS[(i + j) % ENCOUNTER_REASONS.length]));
          encounter.setPeriod(new Period().setStart(date(LocalDate.now().minusDays(3L * (i + j + 1)))));
          encounterIds.add(fhirService.createEncounter(encounter));
        }
      }

      log.info("Demo data seeding completed patientsCreated={} encountersCreated={} questionnaireId={}", patientIds.size(), encounterIds.size(), questionnaireId);
      return Map.of(
          "message", "Demo-Daten wurden erzeugt. Trigger nur per REST: POST /api/dev/seed",
          "patientsCreated", patientIds.size(),
          "encountersCreated", encounterIds.size(),
          "questionnaireId", questionnaireId,
          "firstPatientId", patientIds.isEmpty() ? null : patientIds.getFirst()
      );
    } catch (Exception e) {
      log.info("Demo data seeding failed: {}", e.getMessage());
      log.debug("Demo data seeding error", e);
      throw new IllegalStateException("Could not seed demo data", e);
    }
  }

  private String createBaselineQuestionnaire() {
    log.debug("Creating baseline questionnaire for demo data");
    Questionnaire questionnaire = new Questionnaire();
    questionnaire.setStatus(Enumerations.PublicationStatus.ACTIVE);
    questionnaire.setTitle("Onkologisches Basisscreening");
    questionnaire.setVersion("1.0.0");
    questionnaire.setUrl("http://localhost:8080/fhir/Questionnaire/onkologisches-basisscreening-v1");
    addItem(questionnaire, "pain-level", "Schmerzlevel 0-10", Questionnaire.QuestionnaireItemType.INTEGER, true);
    addItem(questionnaire, "fatigue-level", "Fatigue-Level 0-10", Questionnaire.QuestionnaireItemType.INTEGER, true);
    addItem(questionnaire, "weight-loss", "Ungewollter Gewichtsverlust", Questionnaire.QuestionnaireItemType.BOOLEAN, true);
    addItem(questionnaire, "appetite-loss", "Appetitverlust", Questionnaire.QuestionnaireItemType.BOOLEAN, true);
    addItem(questionnaire, "psychological-distress", "Psychische Belastung 0-10", Questionnaire.QuestionnaireItemType.INTEGER, true);
    addItem(questionnaire, "mobility-limited", "Eingeschränkte Mobilität", Questionnaire.QuestionnaireItemType.BOOLEAN, false);
    addItem(questionnaire, "assessment-date", "Datum der Einschätzung", Questionnaire.QuestionnaireItemType.DATE, true);
    addItem(questionnaire, "notes", "Freitext/Anmerkungen", Questionnaire.QuestionnaireItemType.TEXT, false);
    return fhirService.createQuestionnaire(questionnaire);
  }

  private Date date(LocalDate localDate) {
    return Date.from(localDate.atStartOfDay(ZoneId.systemDefault()).toInstant());
  }

  private void addItem(Questionnaire questionnaire, String linkId, String text, Questionnaire.QuestionnaireItemType type, boolean required) {
    questionnaire.addItem().setLinkId(linkId).setText(text).setType(type).setRequired(required);
  }
}
