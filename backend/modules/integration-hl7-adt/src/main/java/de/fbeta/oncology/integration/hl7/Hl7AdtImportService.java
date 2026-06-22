package de.fbeta.oncology.integration.hl7;

import ca.uhn.fhir.rest.api.MethodOutcome;
import ca.uhn.hl7v2.DefaultHapiContext;
import ca.uhn.hl7v2.HL7Exception;
import ca.uhn.hl7v2.model.Message;
import ca.uhn.hl7v2.parser.Parser;
import ca.uhn.hl7v2.util.Terser;
import de.fbeta.oncology.config.AppProperties;
import de.fbeta.oncology.dto.Hl7AdtImportResponse;
import de.fbeta.oncology.exception.ApiException;
import de.fbeta.oncology.fhir.FhirService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.hl7.fhir.r4.model.Address;
import org.hl7.fhir.r4.model.CodeableConcept;
import org.hl7.fhir.r4.model.Coding;
import org.hl7.fhir.r4.model.ContactPoint;
import org.hl7.fhir.r4.model.DateType;
import org.hl7.fhir.r4.model.Encounter;
import org.hl7.fhir.r4.model.HumanName;
import org.hl7.fhir.r4.model.Identifier;
import org.hl7.fhir.r4.model.Patient;
import org.hl7.fhir.r4.model.Period;
import org.hl7.fhir.r4.model.Reference;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.Locale;

@Service
public class Hl7AdtImportService {
  private static final Logger log = LoggerFactory.getLogger(Hl7AdtImportService.class);
  private final Parser parser;
  private final FhirService fhirService;
  private final AppProperties properties;

  public Hl7AdtImportService(FhirService fhirService, AppProperties properties) {
    this.fhirService = fhirService;
    this.properties = properties;
    this.parser = new DefaultHapiContext().getPipeParser();
  }

  public Hl7AdtImportResponse importAdt(String rawMessage) {
    log.info("Importing HL7 ADT message size={} chars", rawMessage == null ? 0 : rawMessage.length());
    if (rawMessage == null || rawMessage.isBlank()) {
      throw ApiException.validation("HL7 v2 message body must not be empty");
    }

    Message message;
    Terser terser;
    try {
      message = parser.parse(normalizeHl7(rawMessage));
      terser = new Terser(message);
    } catch (HL7Exception e) {
      log.info("Failed to parse HL7 v2 message: {}", e.getMessage());
      log.debug("HL7 parse error", e);
      throw ApiException.validation("Invalid HL7 v2 message: " + e.getMessage());
    }

    String messageType = required(terser, "MSH-9-1", "MSH-9-1");
    String triggerEvent = required(terser, "MSH-9-2", "MSH-9-2");
    log.debug("Parsed HL7 messageType={} triggerEvent={} messageControlId={}", messageType, triggerEvent, optional(terser, "MSH-10"));
    if (!"ADT".equalsIgnoreCase(messageType)) {
      throw ApiException.validation("Only HL7 v2 ADT messages are supported");
    }

    String patientId = firstNonBlank(terser, "PID-3-1", "PID-2-1");
    if (patientId == null || patientId.isBlank()) {
      throw ApiException.validation("PID-3 patient identifier is required");
    }

    String patientIdentifierSystem = patientIdentifierSystem(terser);
    log.debug("HL7 ADT patient identifier system={} valuePresent={}", patientIdentifierSystem, patientId != null && !patientId.isBlank());
    Patient patient = mapPatient(terser, patientIdentifierSystem, patientId);
    MethodOutcome patientOutcome = fhirService.upsertPatientByIdentifier(patient, patientIdentifierSystem, patientId);
    String patientReference = referenceFromOutcome(patientOutcome, "Patient", patientIdentifierSystem, patientId);

    String encounterId = firstNonBlank(terser, "PV1-19-1", "PV1-50-1", "PV1-3-1");
    String encounterReference = null;
    Boolean encounterCreated = null;
    String encounterIdentifierSystem = props().getEncounterIdentifierSystem();
    if (encounterId != null && !encounterId.isBlank()) {
      log.debug("HL7 ADT contains encounter identifier system={} valuePresent=true", encounterIdentifierSystem);
      Encounter encounter = mapEncounter(terser, triggerEvent, encounterIdentifierSystem, encounterId, patientReference);
      MethodOutcome encounterOutcome = fhirService.upsertEncounterByIdentifier(encounter, encounterIdentifierSystem, encounterId);
      encounterReference = referenceFromOutcome(encounterOutcome, "Encounter", encounterIdentifierSystem, encounterId);
      encounterCreated = Boolean.valueOf(Boolean.TRUE.equals(encounterOutcome.getCreated()));
    }

    log.info("Imported HL7 ADT event=ADT^{} patientReference={} encounterReference={}", triggerEvent, patientReference, encounterReference);
    return new Hl7AdtImportResponse(
        "ADT^" + triggerEvent,
        optional(terser, "MSH-10"),
        patientId,
        patientReference,
        encounterId,
        encounterReference,
        Boolean.TRUE.equals(patientOutcome.getCreated()),
        encounterCreated
    );
  }

  private Patient mapPatient(Terser terser, String identifierSystem, String patientId) {
    Patient patient = new Patient();
    patient.addIdentifier(new Identifier().setSystem(identifierSystem).setValue(patientId));

    HumanName name = new HumanName();
    String family = optional(terser, "PID-5-1");
    String given = optional(terser, "PID-5-2");
    if (family != null) name.setFamily(family);
    if (given != null) name.addGiven(given);
    if (name.hasFamily() || name.hasGiven()) patient.addName(name);

    String birthDate = optional(terser, "PID-7");
    if (birthDate != null && birthDate.length() >= 8) {
      patient.setBirthDateElement(new DateType(formatHl7Date(birthDate.substring(0, 8))));
    }

    String gender = optional(terser, "PID-8");
    if (gender != null) {
      patient.setGender(switch (gender.toUpperCase(Locale.ROOT)) {
        case "M" -> org.hl7.fhir.r4.model.Enumerations.AdministrativeGender.MALE;
        case "F" -> org.hl7.fhir.r4.model.Enumerations.AdministrativeGender.FEMALE;
        case "O" -> org.hl7.fhir.r4.model.Enumerations.AdministrativeGender.OTHER;
        default -> org.hl7.fhir.r4.model.Enumerations.AdministrativeGender.UNKNOWN;
      });
    }

    Address address = new Address();
    String street = optional(terser, "PID-11-1");
    String city = optional(terser, "PID-11-3");
    String postal = optional(terser, "PID-11-5");
    String country = optional(terser, "PID-11-6");
    if (street != null) address.addLine(street);
    if (city != null) address.setCity(city);
    if (postal != null) address.setPostalCode(postal);
    if (country != null) address.setCountry(country);
    if (!address.isEmpty()) patient.addAddress(address);

    String phone = optional(terser, "PID-13-1");
    if (phone != null) patient.addTelecom(new ContactPoint().setSystem(ContactPoint.ContactPointSystem.PHONE).setValue(phone));

    return patient;
  }

  private Encounter mapEncounter(Terser terser, String triggerEvent, String identifierSystem, String encounterId, String patientReference) {
    Encounter encounter = new Encounter();
    encounter.addIdentifier(new Identifier().setSystem(identifierSystem).setValue(encounterId));
    encounter.setSubject(new Reference(patientReference));
    encounter.setStatus(encounterStatus(triggerEvent));
    encounter.setClass_(encounterClass(optional(terser, "PV1-2")));

    String location = firstNonBlank(terser, "PV1-3-1", "PV1-3-2", "PV1-3-3");
    if (location != null) {
      encounter.addLocation().setLocation(new Reference().setDisplay(location));
    }

    String admitDate = optional(terser, "PV1-44");
    String dischargeDate = optional(terser, "PV1-45");
    Period period = new Period();
    Date start = parseHl7Timestamp(admitDate);
    Date end = parseHl7Timestamp(dischargeDate);
    if (start != null) period.setStart(start);
    if (end != null) period.setEnd(end);
    if (!period.isEmpty()) encounter.setPeriod(period);

    String visitReason = optional(terser, "PV2-3-1");
    if (visitReason != null) {
      encounter.addReasonCode(new CodeableConcept().setText(visitReason));
    }

    return encounter;
  }

  private Encounter.EncounterStatus encounterStatus(String triggerEvent) {
    return switch (triggerEvent.toUpperCase(Locale.ROOT)) {
      case "A03" -> Encounter.EncounterStatus.FINISHED;
      case "A11", "A13", "A21", "A38" -> Encounter.EncounterStatus.CANCELLED;
      default -> Encounter.EncounterStatus.INPROGRESS;
    };
  }

  private Coding encounterClass(String patientClass) {
    String code = patientClass == null ? "AMB" : patientClass.toUpperCase(Locale.ROOT);
    return switch (code) {
      case "I" -> new Coding("http://terminology.hl7.org/CodeSystem/v3-ActCode", "IMP", "inpatient encounter");
      case "E" -> new Coding("http://terminology.hl7.org/CodeSystem/v3-ActCode", "EMER", "emergency");
      case "O" -> new Coding("http://terminology.hl7.org/CodeSystem/v3-ActCode", "AMB", "ambulatory");
      default -> new Coding("http://terminology.hl7.org/CodeSystem/v3-ActCode", "AMB", "ambulatory");
    };
  }

  private String patientIdentifierSystem(Terser terser) {
    String assigningAuthority = optional(terser, "PID-3-4-1");
    if (assigningAuthority == null || assigningAuthority.isBlank()) {
      assigningAuthority = props().getDefaultAssigningAuthority();
    }
    String configured = props().getPatientIdentifierSystem();
    if (configured == null || configured.isBlank()) {
      return "urn:id:" + assigningAuthority;
    }
    return configured;
  }

  private String referenceFromOutcome(MethodOutcome outcome, String resourceType, String system, String value) {
    if (outcome.getId() != null && outcome.getId().hasIdPart()) {
      return resourceType + "/" + outcome.getId().getIdPart();
    }
    if ("Patient".equals(resourceType)) return fhirService.findPatientReferenceByIdentifier(system, value);
    return fhirService.findEncounterReferenceByIdentifier(system, value);
  }

  private AppProperties.MirthIntegration props() {
    return properties.getMirthIntegration();
  }

  private String normalizeHl7(String rawMessage) {
    return rawMessage.trim().replace("\r\n", "\r").replace('\n', '\r');
  }

  private String required(Terser terser, String path, String label) {
    String value = optional(terser, path);
    if (value == null || value.isBlank()) throw ApiException.validation(label + " is required");
    return value;
  }

  private String firstNonBlank(Terser terser, String... paths) {
    for (String path : paths) {
      String value = optional(terser, path);
      if (value != null && !value.isBlank()) return value;
    }
    return null;
  }

  private String optional(Terser terser, String path) {
    try {
      String value = terser.get(path);
      return value == null || value.isBlank() ? null : value.trim();
    } catch (Exception e) {
      return null;
    }
  }

  private String formatHl7Date(String value) {
    return value.substring(0, 4) + "-" + value.substring(4, 6) + "-" + value.substring(6, 8);
  }

  private Date parseHl7Timestamp(String value) {
    if (value == null || value.isBlank()) return null;
    try {
      if (value.length() >= 14) {
        LocalDateTime dt = LocalDateTime.parse(value.substring(0, 14), DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        return Date.from(dt.atZone(ZoneId.systemDefault()).toInstant());
      }
      if (value.length() >= 8) {
        LocalDate date = LocalDate.parse(value.substring(0, 8), DateTimeFormatter.ofPattern("yyyyMMdd"));
        return Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant());
      }
    } catch (Exception ignored) {
    }
    return null;
  }
}
