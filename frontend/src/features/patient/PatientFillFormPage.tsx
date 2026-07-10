import { useEffect } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { apiStatus } from '../../api/client';
import { usePublicForm, useSubmitQuestionnaireResponse } from '../../api/hooks';
import { ErrorBox } from '../../components/ErrorBox';
import { Loading } from '../../components/Loading';
import { LFormsRenderer } from '../isik-form/LFormsRenderer';
import type { QuestionnaireResponse } from '../../types/domain';

export function PatientFillFormPage() {
  const token = useParams().token ?? '';
  const navigate = useNavigate();
  const form = usePublicForm(token);
  const submit = useSubmitQuestionnaireResponse(token);

  useEffect(() => {
    const status = apiStatus(form.error);
    if (status === 404) navigate('/not-found', { replace: true });
    if (status === 410) navigate('/token-expired', { replace: true });
    if (status === 409) navigate('/already-submitted', { replace: true });
  }, [form.error, navigate]);

  const context = form.data;

  if (form.isLoading) return <Loading />;
  if (!context) return <ErrorBox message="Formularkontext konnte nicht geladen werden." />;
  if (!context.questionnaireResource) return <ErrorBox message="FHIR Questionnaire konnte nicht geladen werden." />;

  async function submitQuestionnaireResponse(questionnaireResponse: QuestionnaireResponse) {
    await submit.mutateAsync(questionnaireResponse);
    navigate(`/fill/${encodeURIComponent(token)}/success`);
  }

  return (
    <div className="patient-form-page">
      <section className="card patient-form-intro">
        <span className="kicker">Patientenformular</span>
        <h1>{context.questionnaire?.title ?? 'Onkologisches Basisscreening'}</h1>
        <p className="muted">Bitte füllen Sie das Screening vollständig aus. Pflichtfelder werden im Formular markiert.</p>
        <div className="patient-notice">
          <strong>Sie befinden sich im Patientenbereich.</strong>
          Ihre Eingaben werden erst nach dem Absenden an die Klinik übermittelt.
        </div>
      </section>
      <LFormsRenderer
        questionnaire={context.questionnaireResource}
        onSubmit={submitQuestionnaireResponse}
        submitting={submit.isPending}
        onAlreadySubmitted={() => navigate('/already-submitted')}
        onTokenExpired={() => navigate('/token-expired')}
        onNotFound={() => navigate('/not-found')}
      />
    </div>
  );
}
