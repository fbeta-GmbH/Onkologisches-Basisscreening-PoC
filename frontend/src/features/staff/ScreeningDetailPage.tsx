import { useParams } from 'react-router-dom';
import { useScreeningSession } from '../../api/hooks';
import { Loading } from '../../components/Loading';
import { ErrorBox } from '../../components/ErrorBox';
import { ScreeningResultActions } from './ScreeningResultActions';

export function ScreeningDetailPage() {
  const id = useParams().screeningSessionId ?? '';
  const screening = useScreeningSession(id);
  if (screening.isLoading) return <Loading />;
  if (screening.error || !screening.data) return <ErrorBox message="ScreeningSession nicht gefunden." />;

  const s = screening.data;
  return (
    <section className="card">
      <span className="kicker">Session Detail</span>
      <h1>ScreeningSession</h1>
      <p className="muted">Technische Übersicht der ScreeningSession und ihrer FHIR-Referenzen.</p>
      <dl className="details">
        <dt>ID</dt><dd>{s.id}</dd>
        <dt>Status</dt><dd>{s.status}</dd>
        <dt>Patient</dt><dd>{s.patientFhirId}</dd>
        <dt>Encounter</dt><dd>{s.encounterFhirId}</dd>
        <dt>Questionnaire</dt><dd>{s.questionnaireFhirId}</dd>
        <dt>Token gültig bis</dt><dd>{s.tokenExpiresAt}</dd>
        <dt>QuestionnaireResponse</dt><dd>{s.questionnaireResponseFhirId ?? '-'}</dd>
      </dl>

      {s.status === 'COMPLETED' && (
        <ScreeningResultActions screeningSessionId={s.id} showUnavailableMessages />
      )}
    </section>
  );
}
