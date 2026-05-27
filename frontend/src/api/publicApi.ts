import { api } from './client';
import type { PublicFormContext, QuestionnaireResponse, SubmitFormResponse } from '../types/domain';

export async function getPublicFormContext(token: string): Promise<PublicFormContext> {
  const res = await api.get(`/public/forms/${encodeURIComponent(token)}`);
  return res.data;
}

function assertNoForbiddenTopLevelKeys(payload: Record<string, unknown>) {
  const forbidden = ['patientId', 'encounterId', 'questionnaireId', 'screeningSessionId'];
  for (const key of forbidden) {
    if (Object.prototype.hasOwnProperty.call(payload, key)) {
      throw new Error(`Forbidden submit key: ${key}`);
    }
  }
}

export async function submitAnswers(token: string, answers: Record<string, unknown>): Promise<SubmitFormResponse> {
  const payload = { answers };
  assertNoForbiddenTopLevelKeys(payload);
  const res = await api.post(`/public/forms/${encodeURIComponent(token)}/submit`, payload);
  return res.data;
}

export async function submitQuestionnaireResponse(token: string, questionnaireResponse: QuestionnaireResponse): Promise<SubmitFormResponse> {
  const payload = { questionnaireResponse };
  assertNoForbiddenTopLevelKeys(payload);
  const res = await api.post(`/public/forms/${encodeURIComponent(token)}/submit`, payload);
  return res.data;
}
