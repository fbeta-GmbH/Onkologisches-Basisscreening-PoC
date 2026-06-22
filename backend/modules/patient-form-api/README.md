# Pflichtmodul: `patient-form-api`

Stellt den öffentlichen Patientenformular-Flow bereit.

## Enthält

- Token öffnen
- FHIR Questionnaire an das Frontend liefern
- Antworten entgegennehmen
- Manipulierbare medizinische IDs im Patient-Submit verhindern

## Abhängigkeiten

`core`, `fhir-r4-client`, `screening-core`, `questionnaire-core`

## Betrieb

Wenn das Modul in `app/build.gradle` eingebunden ist, wird es automatisch durch Spring Component Scanning gefunden. Betriebsseitige Aktivierung erfolgt, falls vorhanden, zusätzlich über die jeweiligen `app.*` Properties in `app/src/main/resources/application.yml` beziehungsweise `.env`.
