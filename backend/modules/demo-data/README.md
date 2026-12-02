# 🧪 Entwicklungsmodul: `demo-data`

Stellt lokale Demo-Daten für Entwicklung, Tests und Präsentationen bereit.

## Enthält

- POST /api/dev/seed
- Demo Patient
- Demo Encounter
- Aktuelles oBS FHIR-R4-Questionnaire (Version 0.3.0; Distress, PRO-CTCAE, Ernährung und PSKS26)

## Abhängigkeiten

`fhir-r4-client`

## Betrieb

Wenn das Modul in `app/build.gradle` eingebunden ist, wird es automatisch durch Spring Component Scanning gefunden. Betriebsseitige Aktivierung erfolgt, falls vorhanden, zusätzlich über die jeweiligen `app.*` Properties in `app/src/main/resources/application.yml` beziehungsweise `.env`.
