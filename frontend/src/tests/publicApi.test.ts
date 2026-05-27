import { describe, expect, it, vi } from 'vitest';
import { submitAnswers, submitQuestionnaireResponse } from '../api/publicApi';
import { api } from '../api/client';

vi.mock('../api/client', () => ({
  api: { post: vi.fn() }
}));

describe('publicApi', () => {
  it('submits answers without patientId, encounterId, questionnaireId or screeningSessionId', async () => {
    vi.mocked(api.post).mockResolvedValue({ data: { screeningSessionId: 'session-1', status: 'COMPLETED', questionnaireResponseId: 'QuestionnaireResponse/1' } });
    await submitAnswers('token-1', { 'pain-level': 4, 'weight-loss': false });
    const payload = vi.mocked(api.post).mock.calls[0][1];
    expect(payload).toEqual({ answers: { 'pain-level': 4, 'weight-loss': false } });
    expect(payload).not.toHaveProperty('patientId');
    expect(payload).not.toHaveProperty('encounterId');
    expect(payload).not.toHaveProperty('questionnaireId');
    expect(payload).not.toHaveProperty('screeningSessionId');
  });

  it('submits QuestionnaireResponse without server-controlled top-level IDs', async () => {
    vi.mocked(api.post).mockResolvedValue({ data: { screeningSessionId: 'session-1', status: 'COMPLETED', questionnaireResponseId: 'QuestionnaireResponse/1' } });
    await submitQuestionnaireResponse('token-1', { resourceType: 'QuestionnaireResponse', status: 'completed', item: [] });
    const calls = vi.mocked(api.post).mock.calls;
    const payload = calls[calls.length - 1][1];
    expect(payload).toEqual({ questionnaireResponse: { resourceType: 'QuestionnaireResponse', status: 'completed', item: [] } });
    expect(payload).not.toHaveProperty('patientId');
    expect(payload).not.toHaveProperty('encounterId');
    expect(payload).not.toHaveProperty('questionnaireId');
    expect(payload).not.toHaveProperty('screeningSessionId');
  });
});
