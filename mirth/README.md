# Lokaler Mirth/NextGen-Connect-Test

Diese Integration ist absichtlich per Feature-Flag deaktiviert. Wenn sie aktiv ist, nimmt das Backend rohe HL7-v2-ADT-Nachrichten entgegen, mappt `PID` nach FHIR `Patient` und `PV1` nach FHIR `Encounter` und schreibt beides per Conditional Update in den HAPI-FHIR-Server.

## Start

```bash
cp .env.example .env
# in .env setzen:
# MIRTH_INTEGRATION_ENABLED=true
# MIRTH_INTEGRATION_SHARED_SECRET=dev-mirth-secret

docker compose --profile mirth up --build
```

URLs:

- Mirth/NextGen Connect Admin: `http://localhost:8083`
- MLLP-Port für einen Mirth-Channel: `localhost:2575`
- Backend-HL7-Endpoint für Mirth im Docker-Netz: `http://backend:8080/api/integration/hl7v2/adt`

## Backend ohne Mirth direkt testen

```bash
curl -X POST http://localhost:8080/api/integration/hl7v2/adt \
  -H 'Content-Type: text/plain' \
  -H 'X-Mirth-Secret: dev-mirth-secret' \
  --data-binary @mirth/samples/adt-a01.hl7
```

Danach prüfen:

```bash
curl 'http://localhost:8081/fhir/Patient?identifier=https://example.org/kis/patient-id|P123456'
curl 'http://localhost:8081/fhir/Encounter?identifier=https://example.org/kis/encounter-id|FALL123456'
```

## Empfohlener Mirth-Channel

Source:

- Connector Type: TCP Listener
- Transmission Mode: MLLP
- Port: `2575`
- Data Type: HL7 v2.x

Destination:

- Connector Type: HTTP Sender
- Method: POST
- URL: `http://backend:8080/api/integration/hl7v2/adt`
- Content-Type: `text/plain`
- Header: `X-Mirth-Secret: ${MIRTH_INTEGRATION_SHARED_SECRET}`
- Body: `${message.rawData}`

Wichtig: Das Mapping passiert im Backend, nicht in Mirth. Mirth ist hier nur der kliniknahe Transport-/Routing-Layer. Das ist robuster, weil die FHIR-Logik versioniert im Backend bleibt.

## Unterstützte ADT-Events im aktuellen Stand

- `ADT^A01`, `ADT^A04`, `ADT^A28`: Patient/Fall anlegen oder aktualisieren
- `ADT^A08`, `ADT^A31`: Patient/Fall aktualisieren
- `ADT^A03`: Encounter auf `finished` setzen

`ADT^A40` Patient Merge ist noch nicht produktiv implementiert. Den Fall solltest du vor einer echten KIS-Anbindung sauber mit dem jeweiligen KIS-Hersteller abstimmen.

## Autonomer lokaler Test ohne manuelle curl-Kommandos

Wenn du nur prüfen willst, ob die HL7-v2-ADT-Beispieldaten im Backend ankommen und in HAPI FHIR geschrieben werden, nutze zusätzlich das Profil `mirth-test`:

```bash
docker compose --profile mirth --profile mirth-test up --build
```

Das startet einen einmaligen Container `hl7-sample-loader`. Der wartet kurz auf das Backend und postet dann alle Dateien aus `mirth/samples/*.hl7` an:

```text
http://backend:8080/api/integration/hl7v2/adt
```

Voraussetzung bleibt:

```env
MIRTH_INTEGRATION_ENABLED=true
MIRTH_INTEGRATION_SHARED_SECRET=dev-mirth-secret
```

Danach prüfen:

```bash
curl 'http://localhost:8081/fhir/Patient?identifier=https://example.org/kis/patient-id|P123456'
curl 'http://localhost:8081/fhir/Encounter?identifier=https://example.org/kis/encounter-id|FALL123456'
```

Logs des Sample-Loaders:

```bash
docker compose logs hl7-sample-loader
```

## MLLP-Sample-Sender für einen vorhandenen Mirth-Channel

Wenn ein Mirth-Channel bereits auf Port `2575` deployed ist, kannst du die Samples automatisch per MLLP an Mirth schicken:

```bash
docker compose --profile mirth --profile mirth-mllp-test up --build
```

Das Profil `mirth-mllp-test` setzt voraus, dass Mirth schon einen Channel hat:

```text
TCP Listener, Port 2575, Transmission Mode MLLP
HTTP Sender -> http://backend:8080/api/integration/hl7v2/adt
Header X-Mirth-Secret: dev-mirth-secret
Body: rohe HL7-Nachricht
```

Wichtig: Das automatische Erzeugen/Deployen eines Mirth-Channels ist bewusst nicht blind verdrahtet, weil Mirth-Versionen und Admin-Credentials in echten Deployments stark variieren. Für den lokalen Smoke-Test ist `mirth-test` deshalb stabiler: Es testet dein Backend-Mapping und HAPI-Schreiben vollständig autonom. Für den Transporttest über MLLP nutzt du `mirth-mllp-test` nach dem Channel-Setup.
