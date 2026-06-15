import { useParams } from 'react-router-dom';
import { useAppFeatureConfig, useScreeningResponse, useWriteScreeningResponseToEpa } from '../../api/hooks';
import { Loading } from '../../components/Loading';
import { ErrorBox } from '../../components/ErrorBox';
import { apiMessage } from '../../api/client';

export function QuestionnaireResponsePage() {
  const id = useParams().screeningSessionId ?? '';
  const response = useScreeningResponse(id);
  const features = useAppFeatureConfig();
  const writeToEpa = useWriteScreeningResponseToEpa(id);

  if (response.isLoading) return <Loading />;
  if (response.error || !response.data) return <ErrorBox message="QuestionnaireResponse konnte nicht geladen werden." />;

  const data = response.data;
  const epaExportEnabled = features.data?.epaExportEnabled === true;
  return (
    <section className="card">
      <div className="page-header">
        <div>
          <span className="kicker">FHIR Export</span>
          <h1>QuestionnaireResponse</h1>
          <p className="muted">Fertige Antwort aus dem FHIR Server. Von hier aus kann der erzeugte PDF-Bericht an den ePA-Service übergeben werden.</p>
        </div>
        {epaExportEnabled && (
          <button type="button" onClick={() => writeToEpa.mutate()} disabled={writeToEpa.isPending}>
            {writeToEpa.isPending ? 'Schreibe PDF in ePA …' : 'PDF in ePA schreiben'}
          </button>
        )}
      </div>

      {!features.isLoading && !epaExportEnabled && (
        <p className="meta">ePA-Export ist in diesem Kundenpaket nicht aktiv.</p>
      )}

      {writeToEpa.isSuccess && writeToEpa.data && (
        <div className="success" role="status">
          {writeToEpa.data.message}<br />
          DocumentEntry: {writeToEpa.data.documentEntryUuid}
        </div>
      )}
      {writeToEpa.isError && <ErrorBox message={`ePA-Schreiben fehlgeschlagen: ${apiMessage(writeToEpa.error)}`} />}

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
