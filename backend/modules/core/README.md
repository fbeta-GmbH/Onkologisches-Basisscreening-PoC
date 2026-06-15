# Pflichtmodul: `core`

Gemeinsame technische Basis für alle anderen Backend-Module.

## Enthält

- AppProperties und modulübergreifende Konfiguration
- DTOs für API-Verträge
- ApiException und GlobalExceptionHandler
- CORS-Grundkonfiguration

## Abhängigkeiten

keine internen Modulabhängigkeiten

## Betrieb

Wenn das Modul in `app/build.gradle` eingebunden ist, wird es automatisch durch Spring Component Scanning gefunden. Betriebsseitige Aktivierung erfolgt, falls vorhanden, zusätzlich über die jeweiligen `app.*` Properties in `app/src/main/resources/application.yml` beziehungsweise `.env`.
