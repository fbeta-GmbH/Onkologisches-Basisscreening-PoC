# Optionales Kundenmodul: `pdf-reporting`

Erzeugt PDF-Berichte aus abgeschlossenen QuestionnaireResponses.

## Enthält

- PdfReportService
- Download-Endpunkt /api/staff/screening-sessions/{id}/response.pdf
- PDF-Darstellung der Antworten und Metadaten

## Abhängigkeiten

`core`, `fhir-r4-client`, `screening-core`

## Betrieb

Wenn das Modul in `app/build.gradle` eingebunden ist, wird es automatisch durch Spring Component Scanning gefunden. Betriebsseitige Aktivierung erfolgt, falls vorhanden, zusätzlich über die jeweiligen `app.*` Properties in `app/src/main/resources/application.yml` beziehungsweise `.env`.
