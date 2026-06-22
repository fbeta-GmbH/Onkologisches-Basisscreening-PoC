# Optionales Kundenmodul: `integration-hl7-adt`

Importiert HL7-v2-ADT-Nachrichten aus KIS/Mirth und schreibt Patient/Encounter nach FHIR.

## Enthält

- POST /api/integration/hl7v2/adt
- Secret-Prüfung für Mirth
- HL7 Parsing über HAPI HL7 v2
- PID -> Patient Mapping
- PV1 -> Encounter Mapping
- Conditional Upsert über FHIR Identifier

## Abhängigkeiten

`core`, `fhir-r4-client`

## Betrieb

Wenn das Modul in `app/build.gradle` eingebunden ist, wird es automatisch durch Spring Component Scanning gefunden. Betriebsseitige Aktivierung erfolgt, falls vorhanden, zusätzlich über die jeweiligen `app.*` Properties in `app/src/main/resources/application.yml` beziehungsweise `.env`.
