import { Link } from 'react-router-dom';
import { apiMessage } from '../../api/client';
import { getScreeningResponsePdfUrl } from '../../api/staffApi';
import {
  useAppFeatureConfig,
  useExportScreeningResponseToMirth,
  usePublishScreeningPdfToIsikDocumentExchange,
  useWriteScreeningResponseToEpa
} from '../../api/hooks';

interface ScreeningResultActionsProps {
  screeningSessionId: string;
  showUnavailableMessages?: boolean;
  className?: string;
}

export function ScreeningResultActions({
                                         screeningSessionId,
                                         showUnavailableMessages = false,
                                         className
                                       }: ScreeningResultActionsProps) {
  const features = useAppFeatureConfig();
  const writeToEpa = useWriteScreeningResponseToEpa(screeningSessionId);
  const publishIsikDocument =
      usePublishScreeningPdfToIsikDocumentExchange(screeningSessionId);
  const exportToMirth =
      useExportScreeningResponseToMirth(screeningSessionId);

  const pdfReportingEnabled =
      features.data?.pdfReportingEnabled === true;

  const isikDocumentExchangeEnabled =
      features.data?.isikDocumentExchangeEnabled === true;

  const epaExportEnabled =
      features.data?.epaExportEnabled === true;

  const mirthExportEnabled =
      features.data?.mirthExportEnabled === true ||
      features.data?.mirthIntegrationEnabled === true;

  const wrapperClassName = ['result-action-group', className]
  .filter(Boolean)
  .join(' ');

  return (
      <div
          className={wrapperClassName}
          aria-label="Aktionen zur abgeschlossenen ScreeningSession"
      >
        <div className="result-action-row">
          {pdfReportingEnabled && (
              <a
                  className="button result-action"
                  href={getScreeningResponsePdfUrl(screeningSessionId)}
              >
                PDF herunterladen
              </a>
          )}

          {isikDocumentExchangeEnabled && (
              <button
                  className="button result-action"
                  type="button"
                  disabled={publishIsikDocument.isPending}
                  aria-busy={publishIsikDocument.isPending}
                  title={
                    publishIsikDocument.isPending
                        ? 'ISiK-Dokumentenaustausch läuft'
                        : undefined
                  }
                  onClick={() => publishIsikDocument.mutate()}
              >
                ISiK-Dokumentenaustausch
              </button>
          )}

          {epaExportEnabled && (
              <button
                  className="button result-action"
                  type="button"
                  disabled={writeToEpa.isPending}
                  aria-busy={writeToEpa.isPending}
                  title={
                    writeToEpa.isPending
                        ? 'ePA-Schreiben läuft'
                        : undefined
                  }
                  onClick={() => writeToEpa.mutate()}
              >
                PDF in ePA schreiben
              </button>
          )}

          {mirthExportEnabled && (
              <button
                  className="button result-action"
                  type="button"
                  disabled={exportToMirth.isPending}
                  aria-busy={exportToMirth.isPending}
                  title={
                    exportToMirth.isPending
                        ? 'FHIR-Export an Mirth läuft'
                        : 'QuestionnaireResponse als FHIR JSON an Mirth senden'
                  }
                  onClick={() => exportToMirth.mutate()}
              >
                FHIR an Mirth senden
              </button>
          )}

          <Link
              className="button result-action"
              to={`/staff/screenings/${screeningSessionId}/response`}
          >
            FHIR anschauen
          </Link>
        </div>

        {showUnavailableMessages && !features.isLoading && (
            <div className="result-action-meta">
              {!pdfReportingEnabled && (
                  <p className="meta">
                    PDF-Reporting ist in diesem Kundenpaket nicht enthalten.
                  </p>
              )}

              {!isikDocumentExchangeEnabled && (
                  <p className="meta">
                    ISiK-Dokumentenaustausch ist in diesem Kundenpaket nicht aktiv.
                  </p>
              )}

              {!epaExportEnabled && (
                  <p className="meta">
                    ePA-Export ist in diesem Kundenpaket nicht aktiv.
                  </p>
              )}

              {!mirthExportEnabled && (
                  <p className="meta">
                    Mirth-Export ist in diesem Kundenpaket nicht aktiv.
                  </p>
              )}
            </div>
        )}

        {publishIsikDocument.isPending && (
            <div className="meta" role="status">
              ISiK-Dokumentenaustausch läuft…
            </div>
        )}

        {writeToEpa.isPending && (
            <div className="meta" role="status">
              PDF wird in die ePA geschrieben…
            </div>
        )}

        {exportToMirth.isPending && (
            <div className="meta" role="status">
              FHIR QuestionnaireResponse wird an Mirth gesendet…
            </div>
        )}

        {publishIsikDocument.isError && (
            <div className="error">
              ISiK-Dokumentenaustausch fehlgeschlagen:{' '}
              {apiMessage(publishIsikDocument.error)}
            </div>
        )}

        {publishIsikDocument.data && (
            <div className="success" role="status">
              {publishIsikDocument.data.message}
              <br />
              DocumentReference:{' '}
              <strong>
                {publishIsikDocument.data.documentReferenceId}
              </strong>
            </div>
        )}

        {writeToEpa.isError && (
            <div className="error">
              ePA-Schreiben fehlgeschlagen:{' '}
              {apiMessage(writeToEpa.error)}
            </div>
        )}

        {writeToEpa.data && (
            <div className="success" role="status">
              {writeToEpa.data.message}
              <br />
              DocumentEntry:{' '}
              <strong>
                {writeToEpa.data.documentEntryUuid}
              </strong>
            </div>
        )}

        {exportToMirth.isError && (
            <div className="error">
              Mirth-Export fehlgeschlagen:{' '}
              {apiMessage(exportToMirth.error)}
            </div>
        )}

        {exportToMirth.data && (
            <div className="success" role="status">
              {exportToMirth.data.message}
              <br />
              QuestionnaireResponse:{' '}
              <strong>
                {exportToMirth.data.questionnaireResponseFhirId}
              </strong>
            </div>
        )}
      </div>
  );
}
