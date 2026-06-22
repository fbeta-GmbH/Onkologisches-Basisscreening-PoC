# Pflichtmodul: `screening-core`

Enthält den fachlichen Kern der ScreeningSession.

## Enthält

- ScreeningSession und Statusmodell
- Token-Erzeugung und Token-Hashing
- In-Memory-Stores für MVP-Betrieb
- Erstellung, Auflösung und Abschluss von Sessions

## Abhängigkeiten

`core`, `fhir-r4-client`

## Betrieb

Wenn das Modul in `app/build.gradle` eingebunden ist, wird es automatisch durch Spring Component Scanning gefunden. Betriebsseitige Aktivierung erfolgt, falls vorhanden, zusätzlich über die jeweiligen `app.*` Properties in `app/src/main/resources/application.yml` beziehungsweise `.env`.
