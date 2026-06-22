# Optionales Kundenmodul: `integration-isik-document`

Veröffentlicht einen PDF-Bericht als FHIR DocumentReference an einen ISiK-/FHIR-Dokumentenserver.

## Enthält

- POST /api/staff/screening-sessions/{id}/publish-isik-document
- DocumentReference Builder
- PDF Attachment
- separater FHIR Client für Dokumentenserver
- Fehlerbehandlung für Upstream-Server

## Abhängigkeiten

`core`, `fhir-r4-client`, `screening-core`, `pdf-reporting`

## Betrieb

Wenn das Modul in `app/build.gradle` eingebunden ist, wird es automatisch durch Spring Component Scanning gefunden. Betriebsseitige Aktivierung erfolgt, falls vorhanden, zusätzlich über die jeweiligen `app.*` Properties in `app/src/main/resources/application.yml` beziehungsweise `.env`.
