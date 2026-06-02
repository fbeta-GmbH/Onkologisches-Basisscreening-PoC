import { ChangeEvent, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { useUploadQuestionnaire } from '../../api/hooks';

const exampleQuestionnaire = `{
  "resourceType": "Questionnaire",
  "url": "http://example.org/fhir/Questionnaire/custom-basisscreening",
  "version": "1.0.0",
  "title": "Eigenes Basisscreening",
  "status": "active",
  "item": [
    {
      "linkId": "pain-level",
      "text": "Schmerzlevel 0-10",
      "type": "integer",
      "required": true
    },
    {
      "linkId": "notes",
      "text": "Anmerkungen",
      "type": "text",
      "required": false
    }
  ]
}`;

export function QuestionnaireUploadPage() {
  const upload = useUploadQuestionnaire();
  const [jsonText, setJsonText] = useState(exampleQuestionnaire);
  const [clientError, setClientError] = useState<string | null>(null);

  const parsed = useMemo(() => {
    try {
      return JSON.parse(jsonText) as Record<string, unknown>;
    } catch {
      return null;
    }
  }, [jsonText]);

  async function onFileChange(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    if (!file) return;
    const text = await file.text();
    setJsonText(text);
    setClientError(null);
  }

  function validateClientSide(payload: Record<string, unknown> | null): string | null {
    if (!payload) return 'Das JSON ist nicht gültig.';
    if (payload.resourceType !== 'Questionnaire') return 'Die Datei muss resourceType "Questionnaire" enthalten.';
    if (typeof payload.title !== 'string' || payload.title.trim().length === 0) return 'Questionnaire.title ist erforderlich.';
    if (!Array.isArray(payload.item) || payload.item.length === 0) return 'Questionnaire.item muss mindestens ein Item enthalten.';
    return null;
  }

  function submit() {
    const error = validateClientSide(parsed);
    if (error) {
      setClientError(error);
      return;
    }
    setClientError(null);
    upload.mutate(parsed!);
  }

  return (
    <section className="card">
      <span className="kicker">FHIR Questionnaire</span>
      <h1>Questionnaire hochladen</h1>
      <p className="muted">
        Lade eine FHIR-R4-Questionnaire-JSON-Datei hoch. Das Backend validiert die Ressource grob und speichert sie im FHIR Server.
        Danach ist sie in der Questionnaire-Auswahl beim Erstellen einer ScreeningSession verfügbar.
      </p>

      <div className="panel">
        <label>
        JSON-Datei auswählen
        <input type="file" accept="application/json,.json" onChange={onFileChange} />
      </label>

      <label>
        Questionnaire JSON
        <textarea
          value={jsonText}
          onChange={e => setJsonText(e.target.value)}
          rows={18}
          spellCheck={false}
          aria-label="Questionnaire JSON"
        />
      </label>

        <div className="row">
          <button type="button" onClick={submit} disabled={upload.isPending}>Questionnaire hochladen</button>
          <Link className="button secondary" to="/staff">Zurück</Link>
        </div>
      </div>

      {clientError && <p className="error">{clientError}</p>}
      {upload.error && <p className="error">Upload fehlgeschlagen. Prüfe, ob es gültiges FHIR-R4-Questionnaire-JSON mit status=active ist.</p>}
      {upload.data && (
        <div className="result" data-testid="questionnaire-upload-result">
          <h2>Questionnaire gespeichert</h2>
          <p>Die Validierung dauert ein paar Minuten.</p>
          <p><strong>ID:</strong> {upload.data.id}</p>
          <p><strong>Titel:</strong> {upload.data.title}</p>
          {upload.data.version && <p><strong>Version:</strong> {upload.data.version}</p>}
          {upload.data.url && <p><strong>Canonical URL:</strong> {upload.data.url}</p>}
          <Link className="button" to="/staff/patients">Screening erstellen</Link>
        </div>
      )}
    </section>
  );
}
