import { Link, useParams } from 'react-router-dom';
import { getScreeningResponsePdfUrl } from '../../api/staffApi';
import { useScreeningSession } from '../../api/hooks';
import { Loading } from '../../components/Loading';
import { ErrorBox } from '../../components/ErrorBox';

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
        <div className="row">
          <a className="button" href={getScreeningResponsePdfUrl(s.id)}>PDF herunterladen</a>
          <Link className="button secondary" to={`/staff/screenings/${s.id}/response`}>FHIR ansehen</Link>
        </div>
      )}
    </section>
  );
}
