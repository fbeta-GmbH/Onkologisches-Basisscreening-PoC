import { FormEvent, useEffect, useId, useRef, useState } from 'react';
import { loadLForms } from 'lforms-loader';
import { apiMessage, apiStatus } from '../../api/client';
import type { QuestionnaireResponse } from '../../types/domain';

interface LFormsRendererProps {
  questionnaire: Record<string, unknown>;
  onSubmit: (questionnaireResponse: QuestionnaireResponse) => Promise<void>;
  submitting?: boolean;
  onAlreadySubmitted?: () => void;
  onTokenExpired?: () => void;
  onNotFound?: () => void;
}

function stripServerControlledFields(qr: QuestionnaireResponse): QuestionnaireResponse {
  const sanitized: QuestionnaireResponse = {
    ...qr,
    resourceType: 'QuestionnaireResponse',
    status: 'completed'
  };
  delete sanitized.subject;
  delete sanitized.encounter;
  delete sanitized.questionnaire;
  delete sanitized.identifier;
  delete sanitized.author;
  delete sanitized.source;
  delete sanitized.basedOn;
  delete sanitized.partOf;
  return sanitized;
}

function formatValidityErrors(errors: unknown): string {
  if (!errors) return '';
  if (Array.isArray(errors)) {
    return errors.map(error => {
      if (typeof error === 'string') return error;
      if (error && typeof error === 'object') {
        const candidate = error as Record<string, unknown>;
        return String(candidate.message ?? candidate.msg ?? candidate.text ?? JSON.stringify(candidate));
      }
      return String(error);
    }).join('\n');
  }
  return String(errors);
}

export function LFormsRenderer({ questionnaire, onSubmit, submitting, onAlreadySubmitted, onTokenExpired, onNotFound }: LFormsRendererProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const containerId = useId().replace(/:/g, '-');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    async function render() {
      setLoading(true);
      setError(null);
      try {
        await loadLForms('42.2.2');

        if (cancelled || !containerRef.current) return;

        containerRef.current.innerHTML = '';

        const lforms = window.LForms as typeof window.LForms & {
          setLanguage?: (language: string) => void;
          i18n?: Record<string, Record<string, string>>;
          Util: typeof window.LForms.Util & {
            convertFHIRQuestionnaireToLForms?: (
              questionnaire: unknown,
              fhirVersion: string
            ) => unknown;
          };
        };

        if (lforms.setLanguage) {
          lforms.setLanguage('de');
        }

        if (lforms.i18n?.de) {
          Object.assign(lforms.i18n.de, {
            'must be a decimal number.': 'muss eine Dezimalzahl sein.',
          });
        }

        const lformsQuestionnaire = lforms.Util.convertFHIRQuestionnaireToLForms
          ? lforms.Util.convertFHIRQuestionnaireToLForms(questionnaire, 'R4')
          : questionnaire;

        await lforms.Util.addFormToPage(lformsQuestionnaire, containerRef.current, {
          hideTreeLine: true,
          hideIndentation: true,
          hideRepetitionNumber: true,
          showQuestionCode: false,
          viewMode: 'auto',
          prepopulate: true
        });
      } catch (err) {
        if (!cancelled) setError(err instanceof Error ? err.message : 'LHC-Forms konnte nicht geladen werden.');
      } finally {
        if (!cancelled) setLoading(false);
      }
    }
    render();
    return () => {
      cancelled = true;
      if (containerRef.current) containerRef.current.innerHTML = '';
    };
  }, [questionnaire]);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);
    const formElement = containerRef.current;
    if (!formElement) {
      setError('Formular ist noch nicht bereit.');
      return;
    }

    const validityErrors = window.LForms.Util.checkValidity(formElement);
    if (validityErrors) {
      setError(formatValidityErrors(validityErrors) || 'Bitte prüfen Sie die Pflichtfelder.');
      return;
    }

    try {
      const qr = window.LForms.Util.getFormFHIRData('QuestionnaireResponse', 'R4', formElement) as QuestionnaireResponse;
      await onSubmit(stripServerControlledFields(qr));
    } catch (err) {
      const status = apiStatus(err);
      if (status === 404) onNotFound?.();
      else if (status === 410) onTokenExpired?.();
      else if (status === 409) onAlreadySubmitted?.();
      else setError(apiMessage(err));
    }
  }

  return (
    <section className="card lforms-card">
      <h2>Formular ausfüllen</h2>
      <p className="muted">Das Formular wird mit LHC-Forms aus der serverseitig geladenen FHIR Questionnaire gerendert.</p>
      {loading && <p className="muted">Lade Formularrenderer...</p>}
      {error && <p className="error" role="alert">{error}</p>}
      <form onSubmit={handleSubmit} data-testid="lhc-form">
        <div id={containerId} ref={containerRef} className="lforms-container" data-testid="lforms-container" />
        <div className="actions">
          <button type="submit" disabled={loading || submitting}>Final absenden</button>
        </div>
      </form>
    </section>
  );
}
