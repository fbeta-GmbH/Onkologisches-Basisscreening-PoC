# integration-mirth-export

Optionaler ausgehender Integrationspfad für abgeschlossene Screenings.

Das Modul lädt die zu einer `ScreeningSession` gehörende FHIR-R4-`QuestionnaireResponse`, serialisiert sie als `application/fhir+json` und sendet sie per HTTP POST an einen konfigurierten Mirth-/NextGen-Connect-HTTP-Listener.

Konfiguration:

```env
MIRTH_EXPORT_ENABLED=true
MIRTH_EXPORT_URL=http://mirth-connect:8090/fhir/questionnaire-response
MIRTH_EXPORT_CONNECT_TIMEOUT_SECONDS=5
MIRTH_EXPORT_READ_TIMEOUT_SECONDS=15
```

Staff-Endpunkt:

```text
POST /api/staff/screening-sessions/{id}/export-to-mirth
```
