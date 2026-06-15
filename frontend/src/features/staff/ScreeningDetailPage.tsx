import { Link, useParams } from 'react-router-dom';
import { getScreeningResponsePdfUrl } from '../../api/staffApi';
import { useAppFeatureConfig, usePublishScreeningPdfToIsikDocumentExchange, useScreeningSession } from '../../api/hooks';
import { apiMessage } from '../../api/client';
import { Loading } from '../../components/Loading';
import { ErrorBox } from '../../components/ErrorBox';

export function ScreeningDetailPage() {
  const id = useParams().screeningSessionId ?? '';
  const screening = useScreeningSession(id);
  const features = useAppFeatureConfig();
  const publishIsikDocument = usePublishScreeningPdfToIsikDocumentExchange(id);

  if (screening.isLoading) return <Loading />;
  if (screening.error || !screening.data) return <ErrorBox message="ScreeningSession nicht gefunden." />;

  const s = screening.data;
  const pdfReportingEnabled = features.data?.pdfReportingEnabled === true;
  const isikDocumentExchangeEnabled = features.data?.isikDocumentExchangeEnabled === true;
  const canPublishIsikDocument = s.status === 'COMPLETED' && isikDocumentExchangeEnabled;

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
        <div className="stack">
          <div className="row">
            {pdfReportingEnabled && <a className="button" href={getScreeningResponsePdfUrl(s.id)}>PDF herunterladen</a>}
            <Link className="button secondary" to={`/staff/screenings/${s.id}/response`}>FHIR ansehen</Link>
            {isikDocumentExchangeEnabled && (
              <button
                className="secondary"
                type="button"
                disabled={!canPublishIsikDocument || publishIsikDocument.isPending}
                onClick={() => publishIsikDocument.mutate()}
              >
                {publishIsikDocument.isPending ? 'Sende an ISiK ...' : 'PDF an ISiK senden'}
              </button>
            )}
          </div>

          {!features.isLoading && !pdfReportingEnabled && (
            <p className="meta">
              PDF-Reporting ist in diesem Kundenpaket nicht enthalten.
            </p>
          )}

          {!features.isLoading && !isikDocumentExchangeEnabled && (
            <p className="meta">
              ISiK-Dokumentenaustausch ist in diesem Kundenpaket nicht aktiv.
            </p>
          )}

          {publishIsikDocument.isError && (
            <div className="error">{apiMessage(publishIsikDocument.error)}</div>
          )}

          {publishIsikDocument.data && (
            <div className="success">
              {publishIsikDocument.data.message}<br />
              DocumentReference: <strong>{publishIsikDocument.data.documentReferenceId}</strong>
            </div>
          )}
        </div>
      )}
    </section>
  );
}
