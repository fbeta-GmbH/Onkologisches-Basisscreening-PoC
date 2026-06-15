# Pflichtmodul: `questionnaire-core`

Bündelt das Mapping zwischen FHIR Questionnaire, QuestionnaireResponse und internen DTOs.

## Enthält

- QuestionnaireDtoMapper
- QuestionnaireResponseMapper
- Validierung der eingehenden Antworten gegen die serverseitige Questionnaire

## Abhängigkeiten

`core`, `fhir-r4-client`, `screening-core`

## Betrieb

Wenn das Modul in `app/build.gradle` eingebunden ist, wird es automatisch durch Spring Component Scanning gefunden. Betriebsseitige Aktivierung erfolgt, falls vorhanden, zusätzlich über die jeweiligen `app.*` Properties in `app/src/main/resources/application.yml` beziehungsweise `.env`.
