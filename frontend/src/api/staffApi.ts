import { api } from './client';
import { toLogicalId } from '../utils/fhirId';
import type { AppFeatureConfig, CreateEncounterRequest, CreateScreeningSessionRequest, CreateScreeningSessionResponse, Encounter, EpaWriteResponse, IsikDocumentPublishResponse, MirthExportResponse, Patient, PatientQuestionnaireStatus, Questionnaire, QuestionnaireResponse, ScreeningSession } from '../types/domain';


export async function getAppFeatureConfig(): Promise<AppFeatureConfig> {
  const res = await api.get('/staff/features');
  return res.data;
}

export async function searchPatients(query: string): Promise<Patient[]> {
  const res = await api.get('/staff/patients', { params: { query } });
  return res.data;
}

export async function getPatient(patientId: string): Promise<Patient> {
  const res = await api.get(`/staff/patients/${encodeURIComponent(toLogicalId(patientId))}`);
  return res.data;
}

export async function getEncounters(patientId: string): Promise<Encounter[]> {
  const res = await api.get(`/staff/patients/${encodeURIComponent(toLogicalId(patientId))}/encounters`);
  return res.data;
}

export async function createEncounter(patientId: string, payload: CreateEncounterRequest): Promise<Encounter> {
  const res = await api.post(`/staff/patients/${encodeURIComponent(toLogicalId(patientId))}/encounters`, payload);
  return res.data;
}

export async function getPatientQuestionnaireStatuses(patientId: string): Promise<PatientQuestionnaireStatus[]> {
  const res = await api.get(`/staff/patients/${encodeURIComponent(toLogicalId(patientId))}/questionnaire-statuses`);
  return res.data;
}

export async function getQuestionnaires(): Promise<Questionnaire[]> {
  const res = await api.get('/staff/questionnaires');
  return res.data;
}


export async function createScreeningSession(payload: CreateScreeningSessionRequest): Promise<CreateScreeningSessionResponse> {
  const res = await api.post('/staff/screening-sessions', payload);
  return res.data;
}

export async function getScreeningSession(id: string): Promise<ScreeningSession> {
  const res = await api.get(`/staff/screening-sessions/${encodeURIComponent(id)}`);
  return res.data;
}

export async function getScreeningResponse(id: string): Promise<QuestionnaireResponse> {
  const res = await api.get(`/staff/screening-sessions/${encodeURIComponent(id)}/response`);
  return res.data;
}

export async function writeScreeningResponseToEpa(id: string): Promise<EpaWriteResponse> {
  const res = await api.post(`/staff/screening-sessions/${encodeURIComponent(id)}/write-to-epa`);
  return res.data;
}


export async function publishScreeningPdfToIsikDocumentExchange(id: string): Promise<IsikDocumentPublishResponse> {
  const res = await api.post(`/staff/screening-sessions/${encodeURIComponent(id)}/publish-isik-document`);
  return res.data;
}

export async function exportScreeningResponseToMirth(id: string): Promise<MirthExportResponse> {
  const res = await api.post(`/staff/screening-sessions/${encodeURIComponent(id)}/export-to-mirth`);
  return res.data;
}

export function getScreeningResponsePdfUrl(id: string): string {
  const baseUrl = api.defaults.baseURL ?? '/api';
  return `${baseUrl}/staff/screening-sessions/${encodeURIComponent(id)}/response.pdf`;
}

export async function seedDemoData(): Promise<string> {
  const res = await api.post('/dev/seed');
  return typeof res.data === 'string' ? res.data : 'Demo-Daten erzeugt';
}

export async function uploadQuestionnaire(questionnaire: Record<string, unknown>): Promise<Questionnaire> {
  const res = await api.post('/staff/questionnaires/upload', questionnaire, {
    headers: { 'Content-Type': 'application/json' }
  });
  return res.data;
}
