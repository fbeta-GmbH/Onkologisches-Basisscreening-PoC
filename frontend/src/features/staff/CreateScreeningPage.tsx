import { QRCodeCanvas } from 'qrcode.react';
import { ChangeEvent, useEffect, useMemo, useRef, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useQueryClient } from '@tanstack/react-query';
import { useCreateScreening, useQuestionnaires, useUploadQuestionnaire } from '../../api/hooks';
import { CopyButton } from '../../components/CopyButton';
import { ErrorBox } from '../../components/ErrorBox';
import { Loading } from '../../components/Loading';
import { toEncounterReference, toLogicalId, toPatientReference } from '../../utils/fhirId';
import type { Questionnaire } from '../../types/domain';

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

function questionnaireLabel(questionnaire: Questionnaire) {
  return `${questionnaire.title}${questionnaire.version ? ` ${questionnaire.version}` : ''}`;
}

function validateQuestionnaire(payload: Record<string, unknown> | null): string | null {
  if (!payload) return 'Das JSON ist nicht gültig.';
  if (payload.resourceType !== 'Questionnaire') return 'Die Datei muss resourceType "Questionnaire" enthalten.';
  if (typeof payload.title !== 'string' || payload.title.trim().length === 0) return 'Questionnaire.title ist erforderlich.';
  if (!Array.isArray(payload.item) || payload.item.length === 0) return 'Questionnaire.item muss mindestens ein Item enthalten.';
  return null;
}

export function CreateScreeningPage() {
  const params = useParams();
  const queryClient = useQueryClient();

  const patientId = toLogicalId(params.patientId);
  const encounterId = toLogicalId(params.encounterId);

  const questionnaires = useQuestionnaires();
  const create = useCreateScreening();
  const upload = useUploadQuestionnaire();

  const [questionnaireId, setQuestionnaireId] = useState('');
  const [jsonText, setJsonText] = useState(exampleQuestionnaire);
  const [clientError, setClientError] = useState<string | null>(null);

  const qrCanvasRef = useRef<HTMLCanvasElement | null>(null);
  const [qrImageSrc, setQrImageSrc] = useState('');

  const parsed = useMemo(() => {
    try {
      return JSON.parse(jsonText) as Record<string, unknown>;
    } catch {
      return null;
    }
  }, [jsonText]);

  // Prefer the current bundled oBS questionnaire when an older demo questionnaire
  // is still present in the persistent FHIR server. Staff can select any other one.
  const currentObs = questionnaires.data?.find(q =>
    q.version === '0.3.0' &&
    q.url?.endsWith('/Questionnaire/qst-onko-basisscreening-tx-full-coded-lhc-preview')
  );
  const selected = questionnaireId || currentObs?.id || questionnaires.data?.[0]?.id || '';

  useEffect(() => {
    if (!create.data?.fillUrl) {
      setQrImageSrc('');
      return;
    }

    const frameId = requestAnimationFrame(() => {
      const canvas = qrCanvasRef.current;

      if (!canvas) {
        setQrImageSrc('');
        return;
      }

      try {
        setQrImageSrc(canvas.toDataURL('image/png'));
      } catch {
        setQrImageSrc('');
      }
    });

    return () => cancelAnimationFrame(frameId);
  }, [create.data?.fillUrl]);

  async function onFileChange(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    if (!file) return;

    setJsonText(await file.text());
    setClientError(null);
  }

  async function handleUploadQuestionnaire() {
    const error = validateQuestionnaire(parsed);

    if (error) {
      setClientError(error);
      return;
    }

    setClientError(null);

    const saved = await upload.mutateAsync(parsed!);

    queryClient.setQueryData<Questionnaire[]>(['questionnaires'], current => {
      const existing = current ?? [];
      const withoutDuplicate = existing.filter(q => q.id !== saved.id);
      return [saved, ...withoutDuplicate];
    });

    setQuestionnaireId(saved.id);
    await queryClient.invalidateQueries({ queryKey: ['questionnaires'] });
  }

  if (questionnaires.isLoading) return <Loading />;

  return (
    <div className="screening-create-page">
      <section className="card">
        <Link className="back-link" to={`/staff/patients/${patientId}`}>
          ← Zurück zum Patienten
        </Link>

        <span className="kicker">Screening Workflow</span>
        <h1>ScreeningSession erstellen</h1>
        <p className="muted">
          Wähle ein Questionnaire aus und generiere einen sicheren Fill-Link für den Patienten.
        </p>

        <div className="screening-meta">
          <span className="meta-pill">
            <strong>Patient</strong> {patientId}
          </span>
          <span className="meta-pill">
            <strong>Encounter</strong> {encounterId}
          </span>
        </div>

        {questionnaires.error && <ErrorBox message="Questionnaires konnten nicht geladen werden." />}

        <label>
          Questionnaire auswählen
          <select
            value={selected}
            onChange={e => setQuestionnaireId(e.target.value)}
            disabled={(questionnaires.data ?? []).length === 0}
          >
            {(questionnaires.data ?? []).map(q => (
              <option key={q.id} value={q.id}>
                {questionnaireLabel(q)}
              </option>
            ))}
          </select>
        </label>

        {(questionnaires.data ?? []).length === 0 && (
          <p className="muted">
            Noch kein aktives Questionnaire vorhanden. Lade unten ein Questionnaire hoch.
          </p>
        )}

        <div className="row">
          <button
            type="button"
            disabled={!selected || create.isPending}
            onClick={() =>
              create.mutate(
                {
                  patientId: toPatientReference(patientId),
                  encounterId: toEncounterReference(encounterId),
                  questionnaireId: selected,
                },
                {
                  onSuccess: () => {
                    void queryClient.invalidateQueries({ queryKey: ['patient-questionnaire-statuses', patientId] });
                    void queryClient.invalidateQueries({ queryKey: ['encounters', patientId] });
                  }
                }
              )
            }
          >
            ScreeningSession erstellen
          </button>
        </div>

        {create.error && <p className="error">ScreeningSession konnte nicht erstellt werden.</p>}

        {create.data && (
          <div className="result" data-testid="screening-result">
            <h2>Fill-Link</h2>

            <div className="fill-link-box">
              <div>
                <p className="muted">
                  Diesen Link oder QR-Code kann das Personal direkt an den Patienten weitergeben.
                </p>

                <p>
                  <a href={create.data.fillUrl}>{create.data.fillUrl}</a>
                </p>

                <div className="row">
                  <CopyButton value={create.data.fillUrl} />

                  <Link
                    className="button secondary"
                    to={`/staff/screenings/${create.data.screeningSessionId}`}
                  >
                    Session anzeigen
                  </Link>
                </div>

                <p className="meta">Gültig bis: {create.data.tokenExpiresAt}</p>
              </div>

              <div className="qr-panel" aria-label="QR-Code für Fill-Link">
                <QRCodeCanvas
                  ref={qrCanvasRef}
                  value={create.data.fillUrl}
                  size={280}
                  level="M"
                  includeMargin
                  bgColor="#ffffff"
                  fgColor="#000000"
                  className="qr-canvas-source"
                />

                {qrImageSrc && (
                  <img
                    src={qrImageSrc}
                    alt="QR-Code zum Öffnen des Screening-Fragebogens"
                    className="qr-image"
                    width={280}
                    height={280}
                    draggable={false}
                  />
                )}
              </div>
            </div>
          </div>
        )}
      </section>

      <section className="card questionnaire-upload-panel">
        <div className="section-header">
          <div>
            <span className="kicker">FHIR</span>
            <h2>Questionnaire hinzufügen</h2>
            <p className="muted">
              FHIR-R4-Questionnaire als JSON hochladen. Nach kurzer Zeit steht das Questionnaire für die Auswahl zur Verfügung.
            </p>
          </div>
        </div>

        <label>
          JSON-Datei auswählen
          <input type="file" accept="application/json,.json" onChange={onFileChange} />
        </label>

        <label>
          Questionnaire JSON
          <textarea
            value={jsonText}
            onChange={e => setJsonText(e.target.value)}
            rows={14}
            spellCheck={false}
            aria-label="Questionnaire JSON"
          />
        </label>

        <div className="row">
          <button type="button" onClick={handleUploadQuestionnaire} disabled={upload.isPending}>
            {upload.isPending ? 'Wird hochgeladen…' : 'Questionnaire hochladen'}
          </button>
        </div>

        {clientError && <p className="error">{clientError}</p>}

        {upload.error && (
          <p className="error">
            Upload fehlgeschlagen. Prüfe, ob es gültiges FHIR-R4-Questionnaire-JSON mit
            status=active ist.
          </p>
        )}

        {upload.data && (
          <div className="result" data-testid="questionnaire-upload-result">
            <h3>Questionnaire gespeichert</h3>

            <p>
              <strong>ID:</strong> {upload.data.id}
            </p>

            <p>
              <strong>Titel:</strong> {upload.data.title}
            </p>

            {upload.data.version && (
              <p>
                <strong>Version:</strong> {upload.data.version}
              </p>
            )}

            {upload.data.url && (
              <p>
                <strong>Canonical URL:</strong> {upload.data.url}
              </p>
            )}
          </div>
        )}
      </section>
    </div>
  );
}