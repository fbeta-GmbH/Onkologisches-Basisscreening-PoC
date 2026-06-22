import { useParams } from 'react-router-dom';
import { useScreeningResponse } from '../../api/hooks';
import { Loading } from '../../components/Loading';
import { ErrorBox } from '../../components/ErrorBox';

export function QuestionnaireResponsePage() {
  const id = useParams().screeningSessionId ?? '';
  const response = useScreeningResponse(id);
  if (response.isLoading) return <Loading />;
  if (response.error || !response.data) return <ErrorBox message="QuestionnaireResponse konnte nicht geladen werden." />;

  const data = response.data;

  return (
    <section className="card">
      <div className="page-header">
        <div>
          <span className="kicker">FHIR Export</span>
          <h1>QuestionnaireResponse</h1>
          <p className="muted">Fertige Antwort aus dem FHIR Server als Rohdatenansicht.</p>
        </div>
      </div>

      <dl className="details">
        <dt>subject.reference</dt><dd>{data.subject?.reference ?? '-'}</dd>
        <dt>encounter.reference</dt><dd>{data.encounter?.reference ?? '-'}</dd>
        <dt>questionnaire</dt><dd>{data.questionnaire ?? '-'}</dd>
        <dt>authored</dt><dd>{data.authored ?? '-'}</dd>
      </dl>
      <h2>Rohdaten</h2>
      <pre>{JSON.stringify(data, null, 2)}</pre>
    </section>
  );
}
