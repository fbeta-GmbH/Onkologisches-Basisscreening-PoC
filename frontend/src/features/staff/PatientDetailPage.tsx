import { type FormEvent, useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useQueryClient } from '@tanstack/react-query';
import { useCreateEncounter, useEncounters, usePatient, usePatientQuestionnaireStatuses } from '../../api/hooks';
import { Loading } from '../../components/Loading';
import { ErrorBox } from '../../components/ErrorBox';
import { toLogicalId } from '../../utils/fhirId';
import type { Encounter, PatientQuestionnaireStatus, ScreeningStatus } from '../../types/domain';
import { ScreeningResultActions } from './ScreeningResultActions';

const statusLabel: Record<ScreeningStatus, string> = {
  CREATED: 'Offen',
  OPENED: 'Geöffnet',
  COMPLETED: 'Abgeschlossen',
  EXPIRED: 'Abgelaufen',
  CANCELLED: 'Abgebrochen'
};

const encounterStatusLabels: Record<string, string> = {
  planned: 'Geplant',
  'in-progress': 'In Behandlung',
  finished: 'Abgeschlossen',
  cancelled: 'Abgebrochen'
};

function formatDate(value?: string) {
  if (!value) return '-';
  return new Intl.DateTimeFormat('de-DE', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value));
}

function formatEncounterStatus(status?: string) {
  if (!status) return 'Status unbekannt';
  return encounterStatusLabels[status] ?? status;
}

function sameFhirId(left?: string, right?: string) {
  if (!left || !right) return false;
  return toLogicalId(left) === toLogicalId(right);
}

function newestFirst(left: PatientQuestionnaireStatus, right: PatientQuestionnaireStatus) {
  return new Date(right.createdAt).getTime() - new Date(left.createdAt).getTime();
}

function findStatusForEncounter(encounter: Encounter, items: PatientQuestionnaireStatus[]) {
  return items
    .filter(item => sameFhirId(item.encounterId, encounter.id))
    .sort(newestFirst)[0];
}

function QuestionnaireAction({ item }: { item: PatientQuestionnaireStatus }) {
  const isCompleted = item.status === 'COMPLETED';

  return (
    <div className={`status-actions${isCompleted ? ' status-actions-completed' : ''}`}>
      <span className={`badge badge-${item.status.toLowerCase()}`}>{statusLabel[item.status] ?? item.status}</span>
      {isCompleted && (
        <ScreeningResultActions
          screeningSessionId={item.screeningSessionId}
          className="patient-result-actions"
        />
      )}
    </div>
  );
}

export function PatientDetailPage() {
  const patientId = toLogicalId(useParams().patientId);
  const queryClient = useQueryClient();
  const patient = usePatient(patientId);
  const statuses = usePatientQuestionnaireStatuses(patientId);
  const encounters = useEncounters(patientId);
  const createEncounter = useCreateEncounter(patientId);
  const [reason, setReason] = useState('Onkologisches Basisscreening - Erstvorstellung');
  const [type, setType] = useState('Onkologischer Kontakt');
  const [status, setStatus] = useState('planned');
  const [startedAt, setStartedAt] = useState('');

  const questionnaireStatuses = useMemo(() => statuses.data ?? [], [statuses.data]);
  const orphanStatuses = useMemo(() => {
    const existingEncounters = encounters.data ?? [];
    return questionnaireStatuses.filter(item => !existingEncounters.some(encounter => sameFhirId(encounter.id, item.encounterId)));
  }, [encounters.data, questionnaireStatuses]);

  async function handleCreateEncounter(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!reason.trim()) return;

    await createEncounter.mutateAsync({
      reason: reason.trim(),
      type: type.trim() || undefined,
      status,
      startedAt: startedAt || undefined
    });

    setReason('Onkologisches Basisscreening - Erstvorstellung');
    setType('Onkologischer Kontakt');
    setStatus('planned');
    setStartedAt('');
    await queryClient.invalidateQueries({ queryKey: ['encounters', patientId] });
  }

  if (patient.isLoading || statuses.isLoading || encounters.isLoading) return <Loading />;
  if (patient.error) return <ErrorBox message="Patient konnte nicht geladen werden." />;

  return (
    <section className="card patient-detail">
      <Link className="back-link" to="/staff">← Zur Patientenliste</Link>
      <div className="page-header">
        <div>
          <span className="kicker">Patientendossier</span>
          <h1>{patient.data?.firstName} {patient.data?.lastName}</h1>
          <p className="muted">Screening-Status, Encounter und Folgeaktionen für den klinischen Ablauf.</p>
        </div>
      </div>

      <div className="patient-summary" aria-label="Patientenstammdaten">
        <div className="summary-item">
          <span className="summary-label">FHIR ID</span>
          <span className="summary-value">{patient.data?.id}</span>
        </div>
        <div className="summary-item">
          <span className="summary-label">Geburtsdatum</span>
          <span className="summary-value">{patient.data?.birthDate ?? 'unbekannt'}</span>
        </div>
        <div className="summary-item">
          <span className="summary-label">Aktive Encounter</span>
          <span className="summary-value">{encounters.data?.length ?? 0}</span>
        </div>
      </div>

      <div className="section-header">
        <div>
          <h2>Encounter</h2>
          <p className="muted">Behandlungskontakte für diesen Patienten verwalten und daraus Questionnaires starten.</p>
        </div>
      </div>

      <form className="encounter-form" onSubmit={handleCreateEncounter}>
        <div>
          <label htmlFor="encounter-reason">Anlass</label>
          <input
            id="encounter-reason"
            value={reason}
            onChange={event => setReason(event.target.value)}
            placeholder="z. B. Onkologisches Basisscreening - Verlaufskontrolle"
            required
          />
        </div>
        <div>
          <label htmlFor="encounter-type">Typ</label>
          <input
            id="encounter-type"
            value={type}
            onChange={event => setType(event.target.value)}
            placeholder="z. B. Onkologischer Kontakt"
          />
        </div>
        <div>
          <label htmlFor="encounter-status">Status</label>
          <select id="encounter-status" value={status} onChange={event => setStatus(event.target.value)}>
            <option value="planned">Geplant</option>
            <option value="in-progress">In Behandlung</option>
            <option value="finished">Abgeschlossen</option>
            <option value="cancelled">Abgebrochen</option>
          </select>
        </div>
        <div>
          <label htmlFor="encounter-started-at">Start</label>
          <input
            id="encounter-started-at"
            type="datetime-local"
            value={startedAt}
            onChange={event => setStartedAt(event.target.value)}
          />
        </div>
        <div className="form-actions">
          <button type="submit" disabled={createEncounter.isPending || !reason.trim()}>
            {createEncounter.isPending ? 'Wird angelegt…' : 'Encounter hinzufügen'}
          </button>
        </div>
        {createEncounter.error && <ErrorBox message="Encounter konnte nicht angelegt werden." />}
        {createEncounter.isSuccess && <div className="success">Encounter wurde angelegt. Die Validierung dauert ein paar Minuten.</div>}
      </form>

      {statuses.error && <ErrorBox message="Questionnaire-Status konnte nicht geladen werden." />}
      {encounters.error && <ErrorBox message="Encounter konnten nicht geladen werden." />}

      <ul className="list compact-list encounter-list">
        {(encounters.data ?? []).map(encounter => {
          const item = findStatusForEncounter(encounter, questionnaireStatuses);
          const itemClassName = [
            'encounter-list-item',
            item?.status === 'COMPLETED' ? 'encounter-list-item-completed' : ''
          ].filter(Boolean).join(' ');

          return (
            <li key={encounter.id} className={itemClassName}>
              <div className="encounter-list-content">
                <div><strong>{item?.questionnaireTitle ?? encounter.reason ?? encounter.type ?? 'Encounter'}</strong></div>
                <div className="meta">
                  {formatEncounterStatus(encounter.status)} · {encounter.type ?? 'Typ unbekannt'} · {encounter.id}
                  {encounter.startedAt ? ` · Start: ${formatDate(encounter.startedAt)}` : ''}
                </div>
                {item && (
                  <div className="meta">
                    {item.encounterReason ?? encounter.reason ?? 'Encounter'} · Session/{item.screeningSessionId} · Erstellt: {formatDate(item.createdAt)} · Abgeschlossen: {formatDate(item.completedAt)}
                  </div>
                )}
              </div>
              {item ? (
                <QuestionnaireAction item={item} />
              ) : (
                <Link className="button secondary" to={`/staff/create-screening/${toLogicalId(patientId)}/${toLogicalId(encounter.id)}`}>Questionnaire starten</Link>
              )}
            </li>
          );
        })}

        {orphanStatuses.map(item => (
          <li
            key={item.screeningSessionId}
            className={`encounter-list-item${item.status === 'COMPLETED' ? ' encounter-list-item-completed' : ''}`}
          >
            <div className="encounter-list-content">
              <div><strong>{item.questionnaireTitle} {item.questionnaireVersion ?? ''}</strong></div>
              <div className="meta">{item.encounterReason ?? 'Encounter'} · {item.encounterId}</div>
              <div className="meta">Session/{item.screeningSessionId} · Erstellt: {formatDate(item.createdAt)} · Abgeschlossen: {formatDate(item.completedAt)}</div>
            </div>
            <QuestionnaireAction item={item} />
          </li>
        ))}
      </ul>

      {!encounters.isLoading && (encounters.data ?? []).length === 0 && orphanStatuses.length === 0 && (
        <div className="empty-state">
          <strong>Noch keine Encounter vorhanden.</strong>
          <p className="muted">Lege oben einen Behandlungskontakt an, bevor du ein Questionnaire startest.</p>
        </div>
      )}
    </section>
  );
}
