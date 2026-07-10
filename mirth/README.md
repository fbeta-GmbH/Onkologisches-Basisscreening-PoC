# Lokaler HL7-/Mirth-Test

## FHIR QuestionnaireResponse aus dem Backend empfangen

Der ausgehende Screening-Export verwendet einen getrennten Mirth-Channel:

```text
Backend
  → HTTP POST application/fhir+json
  → http://mirth-connect:8090/fhir/questionnaire-response
  → Channel "FHIR QuestionnaireResponse Receiver"
  → JavaScript Writer ohne externes Ziel
```

Der JavaScript Writer bestätigt nur die Verarbeitung. Da der Channel `messageStorageMode=DEVELOPMENT` und `removeContentOnCompletion=false` verwendet, bleiben Raw- und transformierte Nachricht in der Mirth Administrator UI sichtbar.

Aktivieren:

```env
MIRTH_EXPORT_ENABLED=true
MIRTH_EXPORT_URL=http://mirth-connect:8090/fhir/questionnaire-response
```

Start:

```bash
docker compose --profile mirth up --build
```

Ports:

```text
Mirth Admin HTTPS: https://localhost:8443
FHIR HTTP Listener: http://localhost:8090/fhir/questionnaire-response
```

Der Channel wird aus folgenden Dateien importiert und deployed:

```text
mirth/channel-template/fhir-questionnaire-response-receiver.xml.template
mirth/channels/fhir-questionnaire-response-receiver.xml
```


Die HL7-v2-ADT-Integration ist im Backend per Feature-Flag deaktiviert. Wenn sie aktiv ist, nimmt das Backend rohe ADT-Nachrichten entgegen, mappt ausgewählte `PID`-/`PV1`-Felder auf FHIR `Patient` und `Encounter` und schreibt beides in den lokalen HAPI-FHIR-Server.

Es gibt zwei lokale Testmodi:

```text
Modus A: Python -> Backend
  überspringt Mirth komplett und testet nur Backend-Mapping + FHIR-Schreiben

Modus B: Python -> MLLP -> Mirth Channel -> Backend
  testet zusätzlich den kliniknahen MLLP-Transport über Mirth/NextGen Connect
```

## Vorbereitung

Einmalig `.env` aus dem Beispiel erzeugen und die HL7-Integration aktivieren:

```bash
cp .env.example .env
```

In `.env` setzen:

```env
MIRTH_INTEGRATION_ENABLED=true
MIRTH_INTEGRATION_SHARED_SECRET=dev-mirth-secret
MIRTH_MLLP_PORT=2575
```

## Modus A: Direkt per Python ins Backend

Dieser Modus startet keinen Mirth-Container. Der Container `hl7-sample-loader` postet alle Dateien aus `mirth/samples/*.hl7` direkt an:

```text
http://backend:8080/api/integration/hl7v2/adt
```

Start:

```bash
docker compose --profile mirth-test up --build
```

Logs:

```bash
docker compose logs --no-color --timestamps hl7-sample-loader backend
```

Dieser Modus ist der schnellste Smoke-Test. Wenn dieser fehlschlägt, liegt das Problem nicht an Mirth, sondern am Backend, am Feature-Flag, am Secret oder am FHIR-Server.

## Modus B: Über Mirth/MLLP

Dieser Modus startet Mirth, importiert/deployed automatisch einen Channel und sendet die Samples dann per MLLP an Mirth.

Start:

```bash
docker compose --profile mirth-mllp-test up --build
```

Ablauf:

```text
1. mirth-connect startet
2. mirth-channel-init wartet auf die Mirth REST API
3. mirth-channel-init rendert den Channel aus mirth/channel-template/hl7-mllp-to-backend.xml.template
4. mirth-channel-init importiert oder aktualisiert den Channel per REST API
5. mirth-channel-init deployed den Channel
6. mirth-channel-init wartet, bis Port 2575 erreichbar ist
7. hl7-mllp-sample-sender sendet mirth/samples/*.hl7 per MLLP
8. Mirth postet die rohe HL7-Nachricht an das Backend
```

Ports vom Host:

```text
Mirth Admin HTTP:  http://localhost:8083
Mirth Admin HTTPS: https://localhost:8443
MLLP:              localhost:2575
```

Der Channel ist versioniert unter:

```text
mirth/channel-template/hl7-mllp-to-backend.xml.template
mirth/channels/hl7-mllp-to-backend.xml
```

Die Template-Datei ist die Quelle für Docker-Startup. `mirth/channels/hl7-mllp-to-backend.xml` ist eine fertig gerenderte lokale Default-Version für Sichtprüfung und manuelle Importe.

## Prüfen, ob MLLP wirklich lauscht

```bash
docker exec -it mirth-connect sh -lc 'netstat -tlnp 2>/dev/null | grep 2575 || ss -tlnp 2>/dev/null | grep 2575 || echo "Port 2575 not listening"'
```

Wenn der Channel deployed ist, darf nicht mehr `Port 2575 not listening` kommen.

## FHIR-Ergebnis prüfen

Nach Modus A oder B:

```bash
curl 'http://localhost:8081/fhir/Patient?identifier=https://example.org/kis/patient-id|P123456'
curl 'http://localhost:8081/fhir/Encounter?identifier=https://example.org/kis/encounter-id|FALL123456'
```

## Backend direkt per curl testen

```bash
curl -X POST http://localhost:8080/api/integration/hl7v2/adt \
  -H 'Content-Type: text/plain' \
  -H 'X-Mirth-Secret: dev-mirth-secret' \
  --data-binary @mirth/samples/adt-a01.hl7
```

## Channel-Konfiguration

Der automatisch importierte Mirth-Channel macht absichtlich kein FHIR-Mapping. Mirth ist hier nur Transport-/Routing-Layer.

```text
Source:
  TCP Listener
  0.0.0.0:${MIRTH_MLLP_PORT:-2575}
  Transmission Mode: MLLP
  Data Type: HL7 v2.x
  ACK: Auto-generate

Destination:
  HTTP Sender
  POST http://backend:8080/api/integration/hl7v2/adt
  Header X-Mirth-Secret: ${MIRTH_INTEGRATION_SHARED_SECRET:-dev-mirth-secret}
  Body: ${message.rawData}
  Content-Type: text/plain; charset=utf-8
```

## Unterstützte ADT-Events im aktuellen Stand

- `ADT^A01`, `ADT^A04`, `ADT^A28`: Patient/Fall anlegen oder aktualisieren
- `ADT^A08`, `ADT^A31`: Patient/Fall aktualisieren
- `ADT^A03`: Encounter auf `finished` setzen

`ADT^A40` Patient Merge ist noch nicht produktiv implementiert. Den Fall vor einer echten KIS-Anbindung mit dem jeweiligen KIS-Hersteller abstimmen.

## Troubleshooting


### `Keystore was tampered with, or password was incorrect`

Das ist fast immer ein Mismatch zwischen bestehendem `mirth-appdata` Volume und geänderten Keystore-Passwörtern. Für lokale Tests keine `KEYSTORE_STOREPASS`/`KEYSTORE_KEYPASS` Werte setzen. Das Compose-Setup nutzt die Default-Initialisierung des offiziellen Images.

Schneller Fix bei lokalem Testzustand:

```bash
docker compose down
docker compose --profile mirth-mllp-test up --build
```

Wenn der Fehler bleibt, ist das Volume bereits mit einem inkonsistenten Keystore-Zustand belegt. Dann frisch starten:

```bash
docker compose down -v
docker compose --profile mirth-mllp-test up --build
```

Achtung: `down -v` löscht auch das `mirth-appdata` Volume. Für diesen MVP-Test ist das in der Regel okay.

### `Connection refused` auf `mirth-connect:2575`

Dann lauscht kein deployed Mirth-Channel auf Port 2575. Prüfen:

```bash
docker compose logs --no-color --timestamps mirth-connect mirth-channel-init
```

Typische Ursachen:

```text
- mirth-channel-init konnte sich nicht an der Mirth API anmelden
- Channel-Import ist fehlgeschlagen
- Channel-Deploy ist fehlgeschlagen
- Port in .env und Compose/Channel passt nicht zusammen
```

### Backend meldet `Mirth/HL7 v2 integration is disabled`

Dann ist das Feature-Flag nicht aktiv:

```env
MIRTH_INTEGRATION_ENABLED=true
```

Danach neu starten:

```bash
docker compose down
docker compose --profile mirth-test up --build
```

### Backend meldet `Invalid Mirth integration secret`

Dann passen Header/Secret nicht zusammen. Für lokale Tests überall denselben Wert verwenden:

```env
MIRTH_INTEGRATION_SHARED_SECRET=dev-mirth-secret
```

### Frischer Mirth-Test ohne alte Appdata

Wenn der Mirth-Container schon alte kaputte Channel-Konfiguration hat:

```bash
docker compose down -v
docker compose --profile mirth-mllp-test up --build
```

Achtung: `down -v` löscht auch das `mirth-appdata` Volume.


## Troubleshooting: `Mirth API not ready yet`

Der Init-Container wartet nicht auf `/api/server/version`, weil einige Mirth-Builds dort `404` liefern, obwohl Webserver und REST API schon laufen. Stattdessen probiert der Init den echten Login-Endpunkt `/api/users/_login` auf:

```text
https://mirth-connect:8443
http://mirth-connect:8080
```

Wenn der Init dauerhaft wartet, prüfe zuerst den Serverlog:

```bash
docker compose logs --no-color --timestamps mirth-connect
```

Wenn dort `Keystore was tampered with, or password was incorrect` steht, liegt noch ein altes `mirth-appdata` Volume mit falschem Keystore-Passwort vor. Für lokale Tests einmal zurücksetzen:

```bash
docker compose down -v
docker compose --profile mirth-mllp-test up --build
```

Wenn kein Keystore-Fehler sichtbar ist, prüfe den Login-Endpunkt direkt aus dem Docker-Netzwerk. Erst ausführen, nachdem im Mirth-Log `Web server running at ...` steht:

```bash
docker compose run --rm --no-deps --entrypoint sh mirth-channel-init -c 'apk add --no-cache curl && curl -k -i -H "X-Requested-With: OpenAPI" -H "Accept: */*" -X POST https://mirth-connect:8443/api/users/_login -d username=admin -d password=admin'
```

### `Channel update failed with HTTP 406`

Das ist Content-Negotiation auf der Mirth REST API. Der Init verwendet deshalb `Accept: */*`, versucht zuerst `POST /api/channels?override=true` und fällt danach auf `PUT /api/channels/{id}?override=true` zurück. Wenn bereits ein Channel existiert, aber Mirth den Update-Request ablehnt, wird der vorhandene Channel trotzdem deployed und der Fehler klar geloggt.

### Docker Desktop / WSL: single-file bind mount fails

Wenn Docker mit einer Meldung wie dieser abbricht:

```text
error mounting ... to rootfs at "/work/send-hl7-mllp.py": no such file or directory
```

liegt das nicht am Python-Script selbst. Docker Desktop/WSL kann in manchen Zuständen einzelne Datei-Mounts nicht sauber auflösen. Das Compose-Setup mountet deshalb den kompletten `./mirth` Ordner und startet die Scripts über:

```text
/mirth/send-hl7-http.py
/mirth/send-hl7-mllp.py
/mirth/init-mirth.sh
```

Falls alte Container mit den alten Single-File-Mounts existieren:

```bash
docker compose down --remove-orphans
docker container rm -f mirth-channel-init hl7-mllp-sample-sender hl7-sample-loader 2>/dev/null || true
docker compose --profile mirth-mllp-test up --build
```
