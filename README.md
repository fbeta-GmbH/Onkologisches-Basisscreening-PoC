# Onkologisches Basisscreening MVP

**Open-Source-MVP für digitales onkologisches Basisscreening auf Basis von FHIR R4.**

Dieses Projekt zeigt einen modularen Screening-Workflow für onkologische Anwendungsfälle. Enthalten sind eine Staff-Weboberfläche, ein Patientenformular, ein Spring-Boot-Backend, ein lokaler HAPI-FHIR-Server sowie optionale Integrationspfade für HL7 v2 ADT, Mirth/NextGen Connect, ISiK-orientierten Dokumentenaustausch, PDF-Berichte und experimentelle ePA-Übergabe.

Das Projekt ist bewusst modular aufgebaut. Die Basisanwendung kann allein gestartet werden. Optionale Integrationen werden nur aktiviert, wenn sie wirklich benötigt werden.

---

## 1. Was macht dieses Projekt?

Die Anwendung unterstützt folgenden Grundablauf:

```text
1. Mitarbeitende wählen oder importieren einen Patienten.
2. Mitarbeitende wählen einen FHIR Questionnaire aus.
3. Das Backend erstellt eine ScreeningSession und einen Patiententoken.
4. Der Patient öffnet den Formularlink und beantwortet den Fragebogen.
5. Das Backend speichert das Ergebnis als FHIR QuestionnaireResponse.
6. Optionale Module können daraus ein PDF erzeugen, eine DocumentReference veröffentlichen, HL7-ADT-Daten importieren, die FHIR-Antwort an Mirth senden oder Daten an einen ePA-Wrapper übergeben.
```

Der **FHIR Server ist die medizinische Datenbasis** dieses MVPs. Das Backend verwendet für medizinische Ressourcen keine eigene relationale Datenbank.

Aktuelles MVP-Speichermodell:

```text
FHIR-Ressourcen:
  gespeichert im HAPI FHIR Server

ScreeningSession und Token-Zuordnungen:
  gespeichert im Arbeitsspeicher

Frontend-Zustand:
  nicht vertrauenswürdig für medizinische Referenzen
```

Das Projekt eignet sich damit für lokale Demos, Entwicklung, Architekturvalidierung und Integrationsexperimente. Für produktiven Betrieb fehlen noch persistente Session-Speicherung, Authentifizierung, Autorisierung und Deployment-Härtung.

---

## 2. Hauptfunktionen

### Basisanwendung

- Staff-Oberfläche für Patienten- und Screening-Workflows
- Patientenformular
- FHIR R4 `Patient`, `Encounter`, `Questionnaire` und `QuestionnaireResponse`
- Tokenbasierter Zugriff auf Patientenformulare
- Serverseitige Zuordnung von Patient, Encounter, Questionnaire und ScreeningSession
- Lokales Docker-Compose-Setup mit HAPI FHIR

### Optionale Module

- PDF-Berichtserzeugung
- HL7-v2-ADT-Import
- Mirth-/NextGen-Connect-Testwerkzeuge
- Ausgehender FHIR-QuestionnaireResponse-Export an Mirth
- ISiK-orientierter FHIR-`DocumentReference`-Austausch
- Experimentelle ePA-Übergabe
- Demo-/Seed-Endpunkt
- Lokale Integrationsprofile für Docker Compose

---

## 3. Modulübersicht

Das Repository ist als modulare Anwendung aufgebaut. Die Module sollen optionale Integrationen sauber vom Kernworkflow trennen.

| Modul                       |         Typ | Zweck                                                             |
|-----------------------------|------------:|-------------------------------------------------------------------|
| `core`                      |    🟢 Basis | Gemeinsame Exceptions, Konfiguration und technische Infrastruktur |
| `fhir-r4-client`            |    🟢 Basis | Zugriffsschicht für FHIR R4                                       |
| `screening-core`            |    🟢 Basis | ScreeningSession, Token und Statuslogik                           |
| `questionnaire-core`        |    🟢 Basis | Verarbeitung von Questionnaire und QuestionnaireResponse          |
| `staff-workflow`            |    🟢 Basis | Staff-seitiger Backend-Workflow                                   |
| `patient-form-api`          |    🟢 Basis | Öffentliche API für das Patientenformular                         |
| `pdf-reporting`             | 🧩 Optional | PDF-Erzeugung für abgeschlossene Antworten                        |
| `integration-hl7-adt`       | 🧩 Optional | HL7-v2-ADT-Import nach FHIR Patient/Encounter                     |
| `integration-mirth-export`  | 🧩 Optional | FHIR-QuestionnaireResponse per HTTP an Mirth senden               |
| `integration-isik-document` | 🧩 Optional | Versand erzeugter PDFs als FHIR DocumentReference                 |
| `integration-epa`           | 🧩 Optional | Übergabe von QuestionnaireResponse-Daten an den ePA-HTTP-Wrapper  |
| `demo-data`                 |     🧪 Demo | Lokale Demo- und Seed-Endpunkte                                   |

---

## 4. Repository-Struktur

```text
/backend
  /app                                  Spring-Boot-Startmodul
  /modules/core                         gemeinsame technische Basis
  /modules/fhir-r4-client               FHIR-R4-Zugriffsschicht
  /modules/screening-core               ScreeningSession- und Tokenlogik
  /modules/questionnaire-core           Questionnaire-Mapping und Validierung
  /modules/staff-workflow               Staff-seitige Backend-API
  /modules/patient-form-api             öffentliche Patientenformular-API
  /modules/pdf-reporting                optionales PDF-Berichtsmodul
  /modules/integration-hl7-adt          optionaler HL7-v2-ADT-Import
  /modules/integration-mirth-export     optionaler ausgehender Mirth-FHIR-Export
  /modules/integration-isik-document    optionaler Dokumentenaustausch
  /modules/integration-epa              optionales ePA-Übergabemodul
  /modules/demo-data                    Demo-/Seed-Endpunkte

/frontend                               React, TypeScript, Vite
/mirth                                  HL7-/Mirth-Testdateien und Hilfsskripte
/epa3-service                           optionaler ePA-HTTP-Wrapper
/docker-compose.yml                     lokale Entwicklungsumgebung
/.env.example                           Beispielkonfiguration
```

Jedes Backend-Modul enthält eine eigene README:

```text
backend/modules/<modul>/README.md
```

---

## 5. Architektur

```text
Browser
  ├─ Staff-Frontend
  └─ Patientenformular-Frontend
        │
        ▼
Spring-Boot-Backend
  ├─ Basismodule für Screening
  ├─ optionale Integrationsmodule
  ├─ in-memory ScreeningSessionStore
  ├─ in-memory TokenStore
  └─ HAPI FHIR Client
        │
        ▼
HAPI FHIR Server
  ├─ Patient
  ├─ Encounter
  ├─ Questionnaire
  └─ QuestionnaireResponse
```

Optionale Integrationspfade:

```text
HL7-/Mirth-Pfad:
KIS oder HL7-Beispieldatei
  → HL7 v2 ADT
  → Backend-Integrationsendpunkt
  → FHIR Patient / Encounter

Mirth-FHIR-Export:
QuestionnaireResponse
  → Backend-Exportendpunkt
  → Mirth HTTP Listener
  → Mirth Message Browser / spätere Destination

Dokumentenaustausch-Pfad:
QuestionnaireResponse
  → PDF-Bericht
  → FHIR DocumentReference
  → externer oder lokaler FHIR-Dokumentenserver

ePA-Experiment:
QuestionnaireResponse
  → FHIR XML
  → lokaler ePA-HTTP-Wrapper
  → externer ePA-Client / Konnektor-Umgebung
```

---

## 6. Schnellstart mit Docker Compose

### Voraussetzungen

- Docker
- Docker Compose

Basis-Stack starten:

```bash
cp .env.example .env
docker compose up --build
```

Standarddienste:

| Dienst           | URL                        |
|------------------|----------------------------|
| Frontend         | http://localhost:5173      |
| Backend          | http://localhost:8080      |
| Backend API      | http://localhost:8080/api  |
| HAPI FHIR Server | http://localhost:8081/fhir |

Innerhalb des Docker-Netzwerks erreicht das Backend den HAPI-FHIR-Server über:

```text
http://hapi-fhir-server:8080/fhir
```

Vom Host-System aus wird diese URL verwendet:

```text
http://localhost:8081/fhir
```

---

## 7. Erste lokale Demo

Basis-Stack starten:

```bash
docker compose up --build
```

Demo-Daten erzeugen:

```bash
curl -X POST http://localhost:8080/api/dev/seed
```

Beispielantwort:

```json
{
  "patientId": "Patient/123",
  "encounterId": "Encounter/456",
  "questionnaireId": "Questionnaire/789"
}
```

Staff-Oberfläche öffnen:

```text
http://localhost:5173/staff
```

Empfohlener Demo-Ablauf:

```text
1. Staff-Bereich öffnen.
2. Angelegten Demo-Patienten auswählen.
3. Encounter/Fall auswählen oder anlegen.
4. Questionnaire auswählen.
5. ScreeningSession erstellen.
6. Patientenformular-Link öffnen.
7. Fragebogen als Patient ausfüllen und absenden.
8. Zur Staff-Ansicht zurückkehren und die Antwort prüfen.
9. Optional PDF, ISiK-orientierten Dokumentenaustausch, HL7-Import oder ePA-Übergabe testen.
```

---

## Mirth-FHIR-Export lokal testen

In `.env` aktivieren:

```env
MIRTH_EXPORT_ENABLED=true
MIRTH_EXPORT_URL=http://mirth-connect:8090/fhir/questionnaire-response
```

Stack inklusive Mirth und automatisch importiertem HTTP-Receiver starten:

```bash
docker compose --profile mirth up --build
```

Nach Abschluss eines Screenings erscheint in der Staff-Oberfläche die Aktion **„FHIR an Mirth senden“**. Der Channel **„FHIR QuestionnaireResponse Receiver“** nimmt die Ressource auf Port `8090` entgegen und behält den Nachrichteninhalt im Mirth Message Browser.

Mirth Administrator:

```text
https://localhost:8443
```

FHIR-Listener vom Host aus:

```text
http://localhost:8090/fhir/questionnaire-response
```


## 8. Docker-Compose-Profile

Der Basisbefehl startet nur den Kern der Entwicklungsumgebung:

```bash
docker compose up --build
```

Optionale Funktionen liegen hinter Compose-Profilen.

| Ziel                                       | Befehl                                                                |
|--------------------------------------------|-----------------------------------------------------------------------|
| Basisanwendung                             | `docker compose up --build`                                           |
| Basis + ISiK-orientierter Dokumentenserver | `docker compose --profile isik up --build`                            |
| Basis + Mirth/NextGen Connect              | `docker compose --profile mirth up --build`                           |
| HL7 direkt per Python ins Backend          | `docker compose --profile mirth-test up --build`                      |
| HL7 über Mirth/MLLP inklusive Auto-Channel | `docker compose --profile mirth-mllp-test up --build`                 |
| ePA-Wrapper                                | `docker compose --profile epa up --build`                             |
| Alles auf einmal                           | `docker compose --profile "*" up --build`                             |

Für normale Entwicklung nicht alle Profile starten, sondern zuerst nur:

```bash
docker compose up --build
```

`docker compose --profile "*" up --build` startet auch optionale Dienste und Testsendecontainer. Das ist für vollständige Integrationstests nützlich, aber für normale Entwicklung unnötig laut und fehleranfälliger.

---

## 9. Basisworkflow testen

### 9.1 Laufende Dienste prüfen

```bash
docker compose ps
```

Erwartete Kerndienste:

```text
frontend
backend
hapi-fhir-server
```

### 9.2 Demo-Daten erzeugen

```bash
curl -X POST http://localhost:8080/api/dev/seed
```

### 9.3 FHIR-Ressourcen prüfen

```bash
curl http://localhost:8081/fhir/Patient
curl http://localhost:8081/fhir/Questionnaire
curl http://localhost:8081/fhir/QuestionnaireResponse
```

### 9.4 UI öffnen

```text
http://localhost:5173/staff
```

---

## 10. FHIR Questionnaire hochladen

```bash
curl -X POST http://localhost:8080/api/staff/questionnaires/upload \
  -H 'Content-Type: application/json' \
  -d '{
    "resourceType": "Questionnaire",
    "title": "Onkologisches Basisscreening",
    "status": "active",
    "item": [
      {
        "linkId": "pain-level",
        "text": "Schmerzlevel 0-10",
        "type": "integer",
        "required": true
      }
    ]
  }'
```

Questionnaires auflisten:

```bash
curl http://localhost:8080/api/staff/questionnaires
```

Das Backend erwartet eine FHIR-R4-`Questionnaire`-JSON-Ressource mit:

```text
resourceType = Questionnaire
status = active
title
item[]
item.linkId
item.type
```

---

## 11. Patientenformular-Flow

Die öffentliche Patienten-API nutzt einen Token.

```http
GET  /api/public/forms/{token}
POST /api/public/forms/{token}/submit
```

Der Browser darf keine vertrauenswürdigen medizinischen IDs mitsenden, zum Beispiel:

```text
patientId
encounterId
questionnaireId
screeningSessionId
```

Diese Werte werden serverseitig aus der `ScreeningSession` geladen.

Das Frontend sendet nur die fachlichen Antworten. Das Backend erzeugt daraus die finale FHIR `QuestionnaireResponse` mit serverkontrollierten Referenzen:

```text
QuestionnaireResponse.subject
QuestionnaireResponse.encounter
QuestionnaireResponse.questionnaire
QuestionnaireResponse.identifier
QuestionnaireResponse.authored
```

---

## 12. PDF-Berichte

Voraussetzungen:

```text
- ScreeningSession ist abgeschlossen
- QuestionnaireResponse wurde gespeichert
- Modul pdf-reporting ist im Build enthalten
```

PDF herunterladen:

```bash
curl -o response.pdf \
  http://localhost:8080/api/staff/screening-sessions/{screeningSessionId}/response.pdf
```

Das Frontend zeigt die PDF-Aktion nur an, wenn das Backend diese Funktion als verfügbar meldet.

---

## 13. ISiK-orientierter Dokumentenaustausch

Dieses Modul erzeugt aus einer abgeschlossenen `QuestionnaireResponse` ein PDF, verpackt es in eine FHIR-R4-`DocumentReference` und sendet diese an einen konfigurierten FHIR-Dokumentenserver.

Start mit lokalem Dokumentenserver:

```bash
ISIK_DOCUMENT_EXCHANGE_ENABLED=true \
docker compose --profile isik up --build
```

Lokaler Dokumentenserver:

```text
http://localhost:8082/fhir
```

Dokument veröffentlichen:

```bash
curl -X POST \
  http://localhost:8080/api/staff/screening-sessions/{screeningSessionId}/publish-isik-document
```

Gespeicherte `DocumentReference` prüfen:

```bash
curl http://localhost:8082/fhir/DocumentReference
```

Umgebungsvariablen:

```env
ISIK_DOCUMENT_EXCHANGE_ENABLED=true
ISIK_DOCUMENT_SERVER_BASE_URL=http://isik-document-server:8080/fhir
ISIK_DOCUMENT_TITLE_PREFIX=Onkologisches Basisscreening
```

---

## 14. HL7-v2-ADT-Import

Das HL7-Modul importiert ADT-Nachrichten und mappt ausgewählte `PID`- und `PV1`-Felder auf FHIR `Patient` und `Encounter`.

Die Integration ist standardmäßig deaktiviert. Für lokale HL7-Tests in `.env` setzen:

```env
MIRTH_INTEGRATION_ENABLED=true
MIRTH_INTEGRATION_SHARED_SECRET=dev-mirth-secret
MIRTH_MLLP_PORT=2575
```

Gemappte Felder:

```text
PID-3   → Patient.identifier
PID-5   → Patient.name
PID-7   → Patient.birthDate
PID-8   → Patient.gender
PID-11  → Patient.address
PID-13  → Patient.telecom
PV1-19  → Encounter.identifier
PV1-2   → Encounter.class
PV1-3   → Encounter.location
PV1-44  → Encounter.period.start
PV1-45  → Encounter.period.end
```

---

## 15. Zwei HL7-Testmodi

### 15.1 Modus A: Direkt per Python ins Backend

Dieser Modus überspringt Mirth komplett. Er testet nur:

```text
HL7-Beispieldatei -> Python HTTP Sender -> Backend -> HAPI FHIR
```

Start:

```bash
docker compose --profile mirth-test up --build
```

Der Container `hl7-sample-loader` sendet automatisch alle Dateien aus:

```text
mirth/samples/*.hl7
```

an:

```text
http://backend:8080/api/integration/hl7v2/adt
```

Logs:

```bash
docker compose logs --no-color --timestamps hl7-sample-loader backend
```

Dieser Modus ist der erste Smoke-Test. Wenn er fehlschlägt, ist das Problem nicht Mirth, sondern Backend-Konfiguration, Secret, Feature-Flag oder FHIR-Server.

### 15.2 Modus B: Über Mirth/MLLP

Dieser Modus testet zusätzlich den MLLP-Transport über Mirth/NextGen Connect:

```text
HL7-Beispieldatei -> Python MLLP Sender -> Mirth TCP Listener -> Mirth HTTP Sender -> Backend -> HAPI FHIR
```

Start:

```bash
docker compose --profile mirth-mllp-test up --build
```

Dabei passiert automatisch:

```text
1. mirth-connect startet
2. mirth-channel-init wartet auf die Mirth REST API
3. mirth-channel-init rendert den Channel aus mirth/channel-template/hl7-mllp-to-backend.xml.template
4. mirth-channel-init importiert oder aktualisiert den Channel
5. mirth-channel-init deployed den Channel
6. hl7-mllp-sample-sender sendet die Samples per MLLP an Port 2575
```

Du musst den Channel also nicht mehr manuell in der Web UI anlegen.

Mirth-URLs:

```text
http://localhost:8083
https://localhost:8443
```

MLLP-Port:

```text
localhost:2575
```

Prüfen, ob Mirth wirklich auf MLLP lauscht:

```bash
docker exec -it mirth-connect sh -lc 'netstat -tlnp 2>/dev/null | grep 2575 || ss -tlnp 2>/dev/null | grep 2575 || echo "Port 2575 not listening"'
```

### 15.3 FHIR-Ergebnis prüfen

Nach beiden Modi:

```bash
curl 'http://localhost:8081/fhir/Patient?identifier=https://example.org/kis/patient-id|P123456'
curl 'http://localhost:8081/fhir/Encounter?identifier=https://example.org/kis/encounter-id|FALL123456'
```

### 15.4 Einzelne HL7-Datei per curl testen

```bash
curl -X POST http://localhost:8080/api/integration/hl7v2/adt   -H 'Content-Type: text/plain'   -H 'X-Mirth-Secret: dev-mirth-secret'   --data-binary @mirth/samples/adt-a01.hl7
```

---

## 16. Mirth / NextGen Connect

Der lokale Mirth-Channel ist versioniert und wird im MLLP-Testprofil automatisch importiert/deployed.

Wichtige Dateien:

```text
mirth/init-mirth.sh
mirth/channel-template/hl7-mllp-to-backend.xml.template
mirth/channels/hl7-mllp-to-backend.xml
mirth/send-hl7-http.py
mirth/send-hl7-mllp.py
mirth/samples/*.hl7
```

Der Channel macht absichtlich kein medizinisches Mapping. Mirth ist hier nur Transport- und Routing-Layer:

```text
Source:
  TCP Listener auf 0.0.0.0:${MIRTH_MLLP_PORT:-2575}
  Transmission Mode: MLLP
  Data Type: HL7 v2.x
  ACK: Auto-generate

Destination:
  HTTP Sender
  POST http://backend:8080/api/integration/hl7v2/adt
  Header X-Mirth-Secret: ${MIRTH_INTEGRATION_SHARED_SECRET:-dev-mirth-secret}
  Body: ${message.rawData}
```

Für echte KIS-Integrationen müssen mindestens diese Punkte abgestimmt werden:

```text
- Nachrichtentypen
- Patienten-Identifier
- Fall-Identifier
- Assigning Authority
- Zeichensatz
- ACK-Verhalten
- Retry-Verhalten
- Merge-Events wie ADT^A40
```

Mehr Details stehen in `mirth/README.md`.

---

## 17. Experimentelle ePA-Übergabe

Das ePA-Modul ist optional und standardmäßig deaktiviert.

Basisanwendung ohne ePA starten:

```bash
docker compose up --build
```

Start mit ePA-Wrapper:

```bash
EPA_ENABLED=true \
EPA_SERVICE_BASE_URL=http://epa3-service:8095 \
docker compose --profile epa up --build
```

Der Wrapper erwartet ePA-/Konnektor-Konfiguration und Zertifikate.

Benötigte Dateien für echte Tests:

```text
epa3-service/data/*.p12
```

Wichtige Variablen:

```env
EPA_ENABLED=true
```
Zusätzlich muss epa3-service konfiguriert werden, siehe:
```
epa3-service/config/.env.examle
```
Für mehr Information bitte das OpenSource-Projekt anschauen:
https://github.com/fbeta-GmbH/ePA3-Service-OpenSource

Ohne Zugriff auf eine gültige Konnektor-/ePA-Testumgebung sind ePA-Aufrufe erwartbar nicht erfolgreich. Das bedeutet nicht, dass die Basisanwendung defekt ist.

---

## 18. Feature-Discovery-Endpunkt

Das Frontend fragt beim Backend ab, welche optionalen Funktionen verfügbar sind.

```http
GET /api/staff/features
```

Beispiel:

```json
{
  "pdfReportingEnabled": true,
  "isikDocumentExchangeEnabled": false,
  "epaExportEnabled": false,
  "mirthIntegrationEnabled": false
}
```

Dadurch erscheinen optionale UI-Aktionen nur, wenn das jeweilige Modul eingebunden und zur Laufzeit konfiguriert ist.

---

## 19. API-Übersicht

### Staff API

```http
GET  /api/staff/features
GET  /api/staff/patients?query=Max
GET  /api/staff/patients/{patientId}
GET  /api/staff/patients/{patientId}/encounters
POST /api/staff/patients/{patientId}/encounters
GET  /api/staff/patients/{patientId}/questionnaire-statuses
GET  /api/staff/questionnaires
POST /api/staff/questionnaires/upload
POST /api/staff/screening-sessions
GET  /api/staff/screening-sessions/{id}
GET  /api/staff/screening-sessions/{id}/response
GET  /api/staff/screening-sessions/{id}/response.pdf
POST /api/staff/screening-sessions/{id}/publish-isik-document
POST /api/staff/screening-sessions/{id}/write-to-epa
POST /api/dev/seed
```

### Öffentliche Patienten-API

```http
GET  /api/public/forms/{token}
POST /api/public/forms/{token}/submit
```

### Integrations-API

```http
POST /api/integration/hl7v2/adt
```

---

## 20. Backend lokal ohne Docker starten

Nur HAPI FHIR mit Docker Compose starten:

```bash
docker compose up hapi-fhir-server
```

Backend starten:

```bash
cd backend
./gradlew :app:bootRun
```

Tests ausführen:

```bash
cd backend
./gradlew test
```

---

## 21. Frontend lokal ohne Docker starten

```bash
cd frontend
cp .env.example .env
npm install
npm run dev
```

Frontend-URL:

```text
http://localhost:5173
```

Tests ausführen:

```bash
cd frontend
npm test
```

---

## 22. Docker-Logs für Debugging sammeln

Wenn lokal etwas nicht funktioniert, Logs so sammeln:

```bash
rm -rf docker-debug docker-debug.zip
mkdir -p docker-debug

docker compose --profile "*" config > docker-debug/01-compose-config.yml 2>&1
docker compose --profile "*" ps > docker-debug/02-ps.txt 2>&1
docker compose --profile "*" ps -a > docker-debug/03-ps-a.txt 2>&1
docker compose --profile "*" logs --no-color --timestamps > docker-debug/04-compose-all.log 2>&1

for service in \
  backend \
  frontend \
  hapi-fhir-server \
  isik-document-server \
  mirth-connect \
  hl7-sample-loader \
  hl7-mllp-sample-sender \
  epa3-service
do
  docker compose --profile "*" logs --no-color --timestamps "$service" > "docker-debug/log-$service.log" 2>&1 || true
done

docker ps -a > docker-debug/05-docker-ps-a.txt 2>&1
docker images > docker-debug/06-docker-images.txt 2>&1
docker volume ls > docker-debug/07-docker-volumes.txt 2>&1
docker network ls > docker-debug/08-docker-networks.txt 2>&1

zip -r docker-debug.zip docker-debug
```

---

## 23. Häufige lokale Probleme

### Backend wartet auf FHIR Server

Das Backend wartet auf:

```text
${FHIR_SERVER_BASE_URL}/metadata
```

Wenn HAPI FHIR langsam startet, kann die Wartezeit erhöht werden:

```env
FHIR_WAIT_TIMEOUT_SECONDS=180
FHIR_WAIT_INTERVAL_SECONDS=3
```

### Alle Profile zu starten ist laut

Dieser Befehl startet optionale Dienste und Testsendecontainer:

```bash
docker compose --profile "*" up --build
```

Nur verwenden, wenn wirklich alles getestet werden soll.

### MLLP-Beispielsendecontainer schlägt mit `Connection refused` fehl

Mirth läuft, aber es lauscht kein deployed TCP-Listener-Channel auf Port `2575`.

### ePA-Aufrufe schlagen lokal fehl

Häufige Ursachen:

```text
- kein Zugriff auf eine Konnektor-Umgebung
- kein Zugriff auf eine ePA-Testumgebung
- fehlende Zertifikate
- fehlende Mandant-/Client-/Arbeitsplatz-Konfiguration
- fehlende EPA_INSURANT_ID
```

Für normale lokale Demos ePA deaktiviert lassen.

---

## 24. Aktuelle MVP-Grenzen

```text
- ScreeningSession und Token werden im Arbeitsspeicher gespeichert.
- Es gibt noch keine Authentifizierung und kein Rollenmodell.
- Es gibt noch keine produktive Persistenz für Sessions.
- Mirth-Channel-Deployment ist noch nicht automatisiert.
- Die ePA-Integration ist ein experimenteller Wrapper-Pfad.
- Medizinische Profilvalidierung muss je Zielumgebung ggf. erweitert werden.
- Das lokale Docker-Setup ist für Entwicklung und Demo gedacht.
```

---

## 25. Lizenz

Projektlizenz hier ergänzen, zum Beispiel:

```text
MIT
Apache-2.0
EUPL-1.2
```

---

## 26. Mitwirken

Beiträge sollten die modulare Struktur erhalten.

Grundregeln:

```text
- Optionale Integrationen nicht in die Basismodule ziehen.
- Staff-Workflow nicht direkt von ePA-, Mirth- oder ISiK-Modulen abhängig machen.
- FHIR-Zugriff in fhir-r4-client halten.
- Demo- und Testlogik in demo-data oder lokalem Tooling halten.
- Keine Secrets, Zertifikate, .env-Dateien, Build-Ausgaben oder node_modules committen.
```

Vor einem Pull Request:

```bash
cd backend
./gradlew test

cd ../frontend
npm test
```

---

## 27. Kurzfassung

```text
Dies ist ein modulares Open-Source-MVP für FHIR-basiertes onkologisches Screening.
Der Basis-Stack läuft lokal mit Docker Compose.
Optionale Integrationen sind über Module und Compose-Profile getrennt.
Zuerst die Basis starten, danach HL7/Mirth, ISiK, PDF oder ePA gezielt aktivieren.
```


### Mirth Keystore Hinweis

Für lokale Tests keine `MIRTH_KEYSTORE_STOREPASS`, `MIRTH_KEYSTORE_KEYPASS`, `KEYSTORE_STOREPASS` oder `KEYSTORE_KEYPASS` Werte setzen. Ein bestehendes `mirth-appdata` Volume enthält einen Keystore, der mit genau den damals aktiven Passwörtern geöffnet werden muss. Wenn diese Werte später geändert werden, startet die Mirth Web/API-Schicht nicht mehr.

Bei `Keystore was tampered with, or password was incorrect`:

```bash
docker compose down -v
docker compose --profile mirth-mllp-test up --build
```


### Mirth Init hängt bei `Mirth API not ready yet`

Der Init nutzt die Mirth REST API. Standardmäßig wird zuerst HTTPS auf `8443` getestet, danach HTTP auf `8080`. Falls vorher Keystore-Variablen geändert wurden, muss das lokale Mirth-Volume einmal gelöscht werden:

```bash
docker compose down -v
docker compose --profile mirth-mllp-test up --build
```

Danach bei Bedarf prüfen:

```bash
docker compose logs --no-color --timestamps mirth-connect mirth-channel-init
```

### Docker Desktop / WSL Bind-Mount-Hinweis

Die Mirth-Hilfscontainer mounten bewusst den kompletten `./mirth` Ordner statt einzelner Dateien. Das vermeidet Docker-Desktop/WSL-Fehler wie:

```text
error mounting ... to rootfs at "/work/send-hl7-mllp.py": no such file or directory
```

Wenn so ein Fehler nach einem Update noch auftaucht, alte Container entfernen:

```bash
docker compose down --remove-orphans
docker container rm -f mirth-channel-init hl7-mllp-sample-sender hl7-sample-loader 2>/dev/null || true
```
