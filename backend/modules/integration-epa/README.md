# Optionales Kundenmodul: `integration-epa`

Übergibt abgeschlossene QuestionnaireResponses an den ePA HTTP Wrapper.

## Enthält

- POST /api/staff/screening-sessions/{id}/write-to-epa
- FHIR XML Serialisierung
- ePA-Metadaten
- HTTP Übergabe an ePA Wrapper

## Abhängigkeiten

`core`, `fhir-r4-client`, `screening-core`

## Betrieb

Wenn das Modul in `app/build.gradle` eingebunden ist, wird es automatisch durch Spring Component Scanning gefunden. Betriebsseitige Aktivierung erfolgt, falls vorhanden, zusätzlich über die jeweiligen `app.*` Properties in `app/src/main/resources/application.yml` beziehungsweise `.env`.
