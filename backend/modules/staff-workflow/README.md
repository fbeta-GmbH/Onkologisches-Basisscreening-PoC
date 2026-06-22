# Pflichtmodul: `staff-workflow`

Stellt die Basis-Staff-API bereit.

## Enthält

- Patientensuche
- Patientendetails
- Encounter lesen/anlegen
- Questionnaires listen/hochladen
- ScreeningSessions erstellen/lesen
- QuestionnaireResponse als FHIR JSON lesen
- Feature-Config für das Frontend

## Abhängigkeiten

`core`, `fhir-r4-client`, `screening-core`

## Betrieb

Wenn das Modul in `app/build.gradle` eingebunden ist, wird es automatisch durch Spring Component Scanning gefunden. Betriebsseitige Aktivierung erfolgt, falls vorhanden, zusätzlich über die jeweiligen `app.*` Properties in `app/src/main/resources/application.yml` beziehungsweise `.env`.
