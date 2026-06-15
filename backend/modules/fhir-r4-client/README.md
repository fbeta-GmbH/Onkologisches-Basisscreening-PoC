# Pflichtmodul: `fhir-r4-client`

Kapselt den Zugriff auf den HAPI-FHIR-R4-Server.

## Enthält

- FhirClientConfig
- FhirService als zentrale FHIR-Fassade
- Patient-, Encounter-, Questionnaire- und QuestionnaireResponse-Zugriffe
- Identifier-Suche und Conditional Upsert für Integrationen

## Abhängigkeiten

`core`

## Betrieb

Wenn das Modul in `app/build.gradle` eingebunden ist, wird es automatisch durch Spring Component Scanning gefunden. Betriebsseitige Aktivierung erfolgt, falls vorhanden, zusätzlich über die jeweiligen `app.*` Properties in `app/src/main/resources/application.yml` beziehungsweise `.env`.
