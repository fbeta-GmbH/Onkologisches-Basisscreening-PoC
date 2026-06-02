# Onkologisches Basisscreening MVP

Lauffähiges MVP für ein digitales onkologisches Basisscreening-System.

Der FHIR Server ist die medizinische Datenbank. Das Backend speichert im MVP keine eigene relationale Datenbank. `ScreeningSession` und Token-Zuordnungen liegen nur in-memory. Das Frontend spricht für die App-Logik ausschließlich mit dem Backend.

## Projektstruktur

```text
/backend              Spring Boot 3, Java 21, Gradle
/frontend             React, TypeScript, Vite
/docker-compose.yml   Lokale Umgebung
/.env.example         Beispiel-Konfiguration
```

## Architektur

```text
Staff Frontend / Patient Frontend
  -> Backend API http://localhost:8080/api
Backend Spring Boot
  -> in-memory ScreeningSessionStore
  -> in-memory TokenStore
  -> HAPI FHIR Client
HAPI FHIR Server
  -> Patient
  -> Encounter
  -> Questionnaire
  -> QuestionnaireResponse
```

Wichtige fachliche Regel: Das Patient-Frontend darf beim Submit niemals `patientId`, `encounterId`, `questionnaireId` oder `screeningSessionId` als frei manipulierbare Nutzdaten senden. Diese IDs werden ausschließlich serverseitig aus der `ScreeningSession` geladen.

## Start mit Docker Compose

```bash
cp .env.example .env
docker compose up --build
```

URLs:

- Frontend: `http://localhost:5173`
- Backend: `http://localhost:8080`
- Backend API: `http://localhost:8080/api`
- FHIR Server: `http://localhost:8081/fhir`

Im Docker-Netz spricht das Backend den FHIR Server über `http://hapi-fhir-server:8080/fhir` an. Lokal außerhalb von Docker ist die FHIR-URL `http://localhost:8081/fhir`.

## Backend lokal starten

Das Backend ist auf Gradle umgestellt.

```bash
cd backend
gradle bootRun
```

Tests:

```bash
cd backend
gradle test
```

## Frontend lokal starten

```bash
cd frontend
cp .env.example .env
npm install
npm run dev
```

Tests:

```bash
cd frontend
npm test
```

## Demo-Daten erzeugen

Per UI im Staff-Bereich oder per API:

```bash
curl -X POST http://localhost:8080/api/dev/seed
```

Response-Beispiel:

```json
{
  "patientId": "Patient/123",
  "encounterId": "Encounter/456",
  "questionnaireId": "Questionnaire/789"
}
```

## API-Übersicht

### Staff

```http
GET  /api/staff/patients?query=Max
GET  /api/staff/patients/{patientId}
GET  /api/staff/patients/{patientId}/encounters
GET  /api/staff/questionnaires
POST /api/staff/questionnaires/upload
POST /api/staff/screening-sessions
GET  /api/staff/screening-sessions/{id}
GET  /api/staff/screening-sessions/{id}/response
POST /api/dev/seed
```

Questionnaire hochladen:

```bash
curl -X POST http://localhost:8080/api/staff/questionnaires/upload \
  -H 'Content-Type: application/json' \
  -d '{
    "resourceType": "Questionnaire",
    "title": "Eigenes Basisscreening",
    "status": "active",
    "item": [
      { "linkId": "pain-level", "text": "Schmerzlevel 0-10", "type": "integer", "required": true }
    ]
  }'
```

Das Backend akzeptiert nur FHIR-R4-`Questionnaire`-JSON, prüft `resourceType`, `title`, `status=active` und vorhandene Items mit `linkId`/`type`. Die Ressource wird im FHIR Server gespeichert und erscheint danach unter `GET /api/staff/questionnaires`.

Session erstellen:

```bash
curl -X POST http://localhost:8080/api/staff/screening-sessions \
  -H 'Content-Type: application/json' \
  -d '{
    "patientId":"Patient/123",
    "encounterId":"Encounter/456",
    "questionnaireId":"Questionnaire/789"
  }'
```

### Patient/Public

```http
GET  /api/public/forms/{token}
POST /api/public/forms/{token}/submit
```

Submit mit einfacher Antwortstruktur bleibt möglich:

```bash
curl -X POST http://localhost:8080/api/public/forms/{token}/submit \
  -H 'Content-Type: application/json' \
  -d '{
    "answers": {
      "pain-level": 6,
      "fatigue-level": 4,
      "weight-loss": true,
      "appetite-loss": false,
      "notes": "Patient berichtet moderate Beschwerden.",
      "assessment-date": "2026-05-17"
    }
  }'
```

Der LHC-Forms-Patient-Flow sendet stattdessen eine `questionnaireResponse` mit `item`-Antworten. Das Backend setzt die finalen medizinischen Referenzen serverseitig.

## Frontend-Routen

Staff:

- `/staff`
- `/staff/patients`
- `/staff/patients/:patientId`
- `/staff/questionnaires/upload`
- `/staff/create-screening/:patientId/:encounterId`
- `/staff/screenings/:screeningSessionId`
- `/staff/screenings/:screeningSessionId/response`

Patient:

- `/fill/:token`
- `/fill/:token/success`
- `/token-expired`
- `/already-submitted`
- `/not-found`

## Formularrenderer mit LHC-Forms

Das Frontend verwendet jetzt LHC-Forms direkt im React-Patient-Flow. Der alte iframe-basierte ISiK-PoC-Embed und die separate MVP-Submit-Brücke wurden entfernt.

Ablauf:

1. `GET /api/public/forms/{token}` validiert den Token und lädt die serverseitige ScreeningSession.
2. Das Backend lädt die zugehörige FHIR `Questionnaire` aus dem FHIR Server und liefert sie als `questionnaireResource` an das Frontend.
3. Das Frontend rendert diese FHIR Questionnaire mit LHC-Forms.
4. LHC-Forms erzeugt beim Absenden eine FHIR `QuestionnaireResponse`.
5. Das Frontend entfernt serverkontrollierte Felder und sendet nur:

```json
{
  "questionnaireResponse": {
    "resourceType": "QuestionnaireResponse",
    "status": "completed",
    "item": []
  }
}
```

6. Das Backend extrahiert daraus die Antworten, validiert sie gegen die serverseitige Questionnaire und erzeugt die finale FHIR `QuestionnaireResponse` mit `subject`, `encounter`, `questionnaire`, `identifier` und `authored` serverseitig.

Patient, Encounter und Questionnaire werden weiterhin ausschließlich aus der serverseitigen ScreeningSession geladen.

## Fehlercodes

- `400 VALIDATION_ERROR`
- `404 NOT_FOUND`
- `409 ALREADY_SUBMITTED`
- `410 TOKEN_EXPIRED`

## ePA-Integration

Das MVP enthält einen optionalen ePA-Schreibpfad für abgeschlossene `QuestionnaireResponse`s. Die normale App startet standardmäßig ohne ePA-Client, ohne TI/Konnektor und ohne Zertifikate. Der Button im Frontend bleibt sichtbar; wenn ePA nicht konfiguriert ist, liefert das Backend beim Klick eine klare Fehlermeldung.

### Laufzeitkomponenten

```text
Frontend
  -> POST /api/staff/screening-sessions/{id}/write-to-epa
Backend
  -> lädt QuestionnaireResponse aus HAPI FHIR
  -> serialisiert sie als FHIR XML
  -> sendet XML + Metadaten an ePA HTTP Wrapper
EPA3 HTTP Wrapper
  -> schreibt XML-Datei nach /opt/epa3/app/data
  -> ruft fbeta-GmbH/ePA3-Service-OpenSource send_document_to_epa(...) auf
```

Der verwendete ePA-Client ist das öffentliche Repository `fbeta-GmbH/ePA3-Service-OpenSource`. Dessen README beschreibt den AuthZ-Workflow und das Schreiben eines Medizinischen Informationsobjekts in die ePA 3.x. Es erwartet unter anderem `cert.pem` und `key.pem` im `app/data`-Verzeichnis sowie ePA-/Konnektor-Konfiguration per Environment-Variablen.

### Docker Compose

Standardstart ohne ePA:

```bash
cp .env.example .env
docker compose up --build
```

Dabei werden nur Frontend, Backend und HAPI FHIR gestartet. `epa3-service` hängt an einem Compose-Profil und wird nicht gebaut oder gestartet.

Start mit ePA:

```bash
cp .env.example .env
# .env ausfüllen, besonders EPA_ENABLED, EPA_SERVICE_BASE_URL, EPA_INSURANT_ID,
# KONNEKTOR_URL, MANDANT_ID, CLIENT_SYSTEM_ID, WORKPLACE_ID usw.
# Zertifikate ablegen:
#   epa3-service/data/cert.pem
#   epa3-service/data/key.pem
docker compose --profile epa up --build
```

URLs bei aktivem ePA-Profil:

- ePA Wrapper lokal: `http://localhost:8095`
- Healthcheck: `http://localhost:8095/health`

### Wichtige Env-Variablen

Backend-Schalter:

```env
EPA_ENABLED=false
EPA_SERVICE_BASE_URL=
EPA_WRITE_DOCUMENT_PATH=/documents
EPA_INSURANT_ID=
EPA_DOCUMENT_TITLE_PREFIX=Onkologisches Basisscreening QuestionnaireResponse
```

`EPA_ENABLED=false`, eine leere `EPA_SERVICE_BASE_URL` oder eine leere `EPA_INSURANT_ID` bedeuten: ePA ist nicht konfiguriert. Die App startet trotzdem normal. Beim Klick auf **In ePA schreiben** antwortet das Backend dann mit `400 VALIDATION_ERROR` und dieser Meldung:

```text
ePA-Senden nicht möglich: Der ePA-Client ist nicht konfiguriert. Setze EPA_ENABLED=true, EPA_SERVICE_BASE_URL und EPA_INSURANT_ID.
```

Für echte ePA-Tests:

```env
EPA_ENABLED=true
EPA_SERVICE_BASE_URL=http://epa3-service:8095
EPA_INSURANT_ID=<KVNR oder passende Test-Insurant-ID>
```

Variablen für den ePA-Client:

```env
EPA_ENVIRONMENT=RT
DEFAULT_EPA_PROVIDER_ID=2
USER_AGENT=oncology-screening/0.1.0
KONNEKTOR_URL=https://konnektor.ru.tiaas.rise-ti.de
DIGA_NAME=Onkologisches Basisscreening
DIGA_MANUFACTURER=
SW_ADDITION_1=
SW_ADDITION_2=
SW_ADDITION_3=
AUTHOR=
MANDANT_ID=
CLIENT_SYSTEM_ID=
WORKPLACE_ID=
USER_ID=
LOG_LEVEL=INFO
RECORD_PROVIDER_1=IBM
RECORD_PROVIDER_2=Bitmarck Technik
```

### API

```http
POST /api/staff/screening-sessions/{id}/write-to-epa
```

Voraussetzungen:

- Die ScreeningSession ist `COMPLETED`.
- `questionnaireResponseFhirId` ist gesetzt.
- `EPA_ENABLED=true`.
- `EPA_SERVICE_BASE_URL` ist gesetzt, im Docker-Profil normalerweise `http://epa3-service:8095`.
- `EPA_INSURANT_ID` ist gesetzt.
- Der ePA-Service wurde mit `docker compose --profile epa up --build` gestartet und ist korrekt konfiguriert.

Beispiel:

```bash
curl -X POST http://localhost:8080/api/staff/screening-sessions/{id}/write-to-epa
```

Response-Beispiel:

```json
{
  "status": "SUCCESS",
  "message": "QuestionnaireResponse was handed over to the ePA service",
  "documentEntryUuid": "urn:uuid:...",
  "questionnaireResponseFhirId": "QuestionnaireResponse/123"
}
```

### Frontend

In der Staff-Ansicht der QuestionnaireResponse unter

```text
/staff/screenings/:screeningSessionId/response
```

gibt es jetzt den Button **In ePA schreiben**. Der Button ruft den Backend-Endpunkt auf und zeigt Erfolg oder Fehler direkt auf der Seite an.

### Einschränkung

Der Wrapper ist bewusst dünn gehalten. Er macht aus dem Python-Client einen HTTP-Service und übergibt Datei + Metadaten. Die fachliche XDS-/MIO-Konformität der übergebenen FHIR-XML-Datei muss bei Bedarf noch mit den konkreten Anforderungen des ePA-Zielsystems abgeglichen werden.

## ISiK-Dokumentenaustausch

Das Backend enthält einen optionalen, getrennten ISiK-Dokumentenaustausch-Pfad für abgeschlossene Screenings. Dabei wird aus der gespeicherten `QuestionnaireResponse` ein PDF erzeugt und als FHIR-R4-`DocumentReference` an einen konfigurierten Dokumentenserver gesendet. Der Pfad ist unabhängig von der ePA-Integration.

### Aktivierung

In `.env`:

```env
ISIK_DOCUMENT_EXCHANGE_ENABLED=true
ISIK_DOCUMENT_SERVER_BASE_URL=http://isik-document-server:8080/fhir
ISIK_DOCUMENT_TITLE_PREFIX=Onkologisches Basisscreening
```

Für den lokalen Dummy-Dokumentenserver:

```bash
docker compose --profile isik up --build
```

Der lokale Dummy läuft außerhalb von Docker unter:

```text
http://localhost:8082/fhir
```

### Ablauf

```text
Frontend
  -> POST /api/staff/screening-sessions/{id}/publish-isik-document
Backend
  -> prüft Feature-Flag und Session-Status
  -> lädt QuestionnaireResponse aus dem FHIR Server
  -> erzeugt PDF
  -> baut DocumentReference mit PDF-Attachment
  -> POST an ISiK-Dokumentenserver
```

Wenn `ISIK_DOCUMENT_EXCHANGE_ENABLED=false` ist, bleibt die Funktion im Frontend deaktiviert und das Backend lehnt direkte Aufrufe mit einer verständlichen Fehlermeldung ab.

### Prüfen auf dem lokalen Dummy-Server

Nach erfolgreichem Senden:

```bash
curl http://localhost:8082/fhir/DocumentReference
```

## Mirth / HL7-v2-ADT-Integration

Das Projekt enthält jetzt einen optionalen HL7-v2-ADT-Importpfad für produktionsnahe KIS-Anbindungen über Mirth/NextGen Connect. Der Pfad ist standardmäßig deaktiviert.

### Laufzeitkomponenten

```text
KIS
  -> HL7 v2 ADT über MLLP
  -> Mirth / NextGen Connect
  -> POST rohe HL7-Nachricht an Backend
  -> Backend mappt PID/PV1 nach FHIR Patient/Encounter
  -> HAPI FHIR Server
```

Das Mapping liegt bewusst im Backend. Mirth übernimmt in diesem Setup Transport, ACK/Routing und Klinik-Schnittstelle. Die fachliche FHIR-Logik bleibt damit im versionierten Anwendungscode.

### Feature-Flag

```env
MIRTH_INTEGRATION_ENABLED=false
MIRTH_INTEGRATION_SHARED_SECRET=dev-mirth-secret
MIRTH_PATIENT_IDENTIFIER_SYSTEM=https://example.org/kis/patient-id
MIRTH_ENCOUNTER_IDENTIFIER_SYSTEM=https://example.org/kis/encounter-id
MIRTH_DEFAULT_ASSIGNING_AUTHORITY=KIS
```

Wenn `MIRTH_INTEGRATION_ENABLED=false` ist, antwortet der Backend-Endpunkt mit `FEATURE_DISABLED`.
Wenn `MIRTH_INTEGRATION_SHARED_SECRET` gesetzt ist, muss Mirth den Header `X-Mirth-Secret` mitschicken.

### Docker Compose

Standardstart ohne Mirth:

```bash
docker compose up --build
```

Start mit Mirth:

```bash
docker compose --profile mirth up --build
```

Mirth/NextGen Connect läuft dann lokal unter `http://localhost:8083`. Der MLLP-Port `2575` ist für einen TCP-Listener-Channel freigegeben.

### Backend-Endpunkt für Mirth

```http
POST /api/integration/hl7v2/adt
Content-Type: text/plain
X-Mirth-Secret: <secret>

MSH|^~\&|KIS|KH|ONCOLOGY|LOCAL|20260601120000||ADT^A01|MSG00001|P|2.5
...
```

Lokaler Test ohne Mirth:

```bash
curl -X POST http://localhost:8080/api/integration/hl7v2/adt \
  -H 'Content-Type: text/plain' \
  -H 'X-Mirth-Secret: dev-mirth-secret' \
  --data-binary @mirth/samples/adt-a01.hl7
```

Aktuell werden `PID` und `PV1` gemappt:

```text
PID-3   -> Patient.identifier
PID-5   -> Patient.name
PID-7   -> Patient.birthDate
PID-8   -> Patient.gender
PID-11  -> Patient.address
PID-13  -> Patient.telecom
PV1-19  -> Encounter.identifier
PV1-2   -> Encounter.class
PV1-3   -> Encounter.location
PV1-44  -> Encounter.period.start
PV1-45  -> Encounter.period.end
```

Für den echten KIS-Betrieb brauchst du zusätzlich die konkrete HL7-Schnittstellenbeschreibung des Hauses. Besonders wichtig sind Patienten-Identifier, Fallnummern, Zeichensatz, ACK-Verhalten und Patient-Merge-Events wie `ADT^A40`.


## HL7-v2/Mirth lokaler Smoke-Test

Für einen autonomen Test der ADT-Sample-Daten:

```bash
# .env:
# MIRTH_INTEGRATION_ENABLED=true
# MIRTH_INTEGRATION_SHARED_SECRET=dev-mirth-secret

docker compose --profile mirth --profile mirth-test up --build
```

Der Container `hl7-sample-loader` postet dann automatisch alle Dateien aus `mirth/samples/*.hl7` an das Backend. Danach können Patient und Encounter im HAPI-FHIR-Server geprüft werden:

```bash
curl 'http://localhost:8081/fhir/Patient?identifier=https://example.org/kis/patient-id|P123456'
curl 'http://localhost:8081/fhir/Encounter?identifier=https://example.org/kis/encounter-id|FALL123456'
```

Details stehen in `mirth/README.md`.
