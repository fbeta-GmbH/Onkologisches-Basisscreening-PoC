# Frontend: Onkologisches Basisscreening MVP

React/Vite-Frontend für den Staff- und Patient-Bereich des digitalen onkologischen Basisscreenings.

## Setup

```bash
cd frontend
cp .env.example .env
npm install
```

## Start

```bash
npm run dev
```

Die App läuft lokal unter:

- Frontend: `http://localhost:5173`
- Backend API: `http://localhost:8080/api`
- FHIR Server: `http://localhost:8081/fhir`

## Environment Variables

```env
VITE_API_BASE_URL=http://localhost:8080/api
VITE_FHIR_BASE_URL=http://localhost:8081/fhir
```

Der Patient-Flow nutzt jetzt LHC-Forms direkt im React-Frontend. Ein separater ISiK-PoC-Dev-Server auf Port 5174 ist nicht mehr nötig.


## 🟢 Frontend-Feature-Module

Das Frontend bleibt ein Vite-Projekt, ist fachlich aber in Feature-Module geschnitten. Die Backend-Kundentrennung entscheidet, welche API-Funktionen tatsächlich verfügbar sind.

| Feature-Verzeichnis | Typ | Zweck |
|---|---:|---|
| `src/features/home` | 🟢 Pflicht | Einstieg und Navigation |
| `src/features/staff` | 🟢 Pflicht | Staff-Workflow für Patient, Encounter, Questionnaire und ScreeningSession |
| `src/features/patient` | 🟢 Pflicht | öffentlicher Patientenformular-Flow |
| `src/features/isik-form` | 🧩 Optional | LHC-/ISiK-Formularrenderer im Patientenflow |

Optionale Buttons wie ePA oder ISiK-Dokumentenaustausch hängen zusätzlich von `/api/staff/features` und vom eingebundenen Backend-Modul ab.

## Routen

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

## Demo-Flow

1. Backend und FHIR Server starten.
2. Im Staff-Bereich `Demo-Daten erzeugen` klicken. Optional kann unter `/staff/questionnaires/upload` ein eigenes FHIR-R4-Questionnaire-JSON hochgeladen werden.
3. Unter `/staff/patients` nach `Max` suchen.
4. Patient öffnen.
5. Encounter auswählen und ScreeningSession erstellen.
6. Fill-Link oder QR-Code öffnen.
7. Formular ausfüllen und final absenden.
8. Nach erfolgreichem Submit erscheint die Erfolgsseite.
9. Im Staff-Bereich die ScreeningSession und QuestionnaireResponse prüfen.

## Eigene Questionnaires hochladen

Unter `/staff/questionnaires/upload` kann medizinisches Personal eine FHIR-R4-`Questionnaire`-JSON-Datei hochladen oder JSON direkt einfügen. Das Backend speichert die Ressource im FHIR Server. Danach erscheint sie in der Questionnaire-Auswahl beim Erstellen einer ScreeningSession.

MVP-Regeln:

- `resourceType` muss `Questionnaire` sein.
- `title` ist Pflicht.
- `status` muss `active` sein oder fehlen; fehlender Status wird serverseitig auf `active` gesetzt.
- Mindestens ein `item` ist erforderlich.
- Jedes Item braucht `linkId` und `type`.
- Es gibt keinen grafischen Questionnaire-Builder.

## Formularrenderer mit LHC-Forms

Der Patient-Flow verwendet jetzt LHC-Forms direkt im React-Frontend. Es gibt kein iframe und keine zweite Submit-Brücke mehr.

Ablauf:

1. `/api/public/forms/{token}` lädt den serverseitigen Formular-Kontext.
2. Das Backend liefert zusätzlich die vollständige FHIR `Questionnaire` als `questionnaireResource`.
3. `LFormsRenderer` rendert diese FHIR Questionnaire mit LHC-Forms.
4. Beim Submit erzeugt LHC-Forms eine FHIR `QuestionnaireResponse`.
5. Das Frontend entfernt serverkontrollierte Felder wie `subject`, `encounter`, `questionnaire` und `identifier`.
6. Das Backend extrahiert die Antworten, validiert gegen die serverseitig geladene Questionnaire und erzeugt die finale FHIR `QuestionnaireResponse`.

Der Patient-Submit enthält weiterhin keine frei gesetzten Top-Level-Werte für:

- `patientId`
- `encounterId`
- `questionnaireId`
- `screeningSessionId`

LHC-Forms wird über das Paket `lforms-loader` geladen. Der Loader lädt die LHC-Forms Web-Komponente und FHIR-R4-Unterstützung in die Seite.

## Tests ausführen

```bash
npm test
```

## Bekannte MVP-Einschränkungen

- Kein Login, keine Authentifizierung, keine Rollen/Rechte.
- Kein komplexes Designsystem.
- LHC-Forms wird clientseitig geladen. Dafür braucht der Browser Zugriff auf die LHC-Forms-Assets, die `lforms-loader` nachlädt.
- Das Backend bleibt die vertrauenswürdige Instanz für Patient, Encounter und Questionnaire.
- Das Backend erzeugt die finale FHIR `QuestionnaireResponse` serverseitig.
- Medizinische IDs werden im Patient-Submit nicht frei übertragen.
