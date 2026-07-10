import { useMutation, useQuery } from '@tanstack/react-query';
import { createEncounter, createScreeningSession, exportScreeningResponseToMirth, getAppFeatureConfig, getEncounters, getPatient, getPatientQuestionnaireStatuses, getQuestionnaires, getScreeningResponse, getScreeningSession, publishScreeningPdfToIsikDocumentExchange, searchPatients, seedDemoData, uploadQuestionnaire, writeScreeningResponseToEpa } from './staffApi';
import { getPublicFormContext, submitAnswers, submitQuestionnaireResponse } from './publicApi';
import type { CreateEncounterRequest, QuestionnaireResponse } from '../types/domain';

export const useAppFeatureConfig = () => useQuery({ queryKey: ['app-feature-config'], queryFn: getAppFeatureConfig });
export const usePatientSearch = (query: string) => useQuery({ queryKey: ['patients', query], queryFn: () => searchPatients(query) });
export const usePatient = (patientId: string) => useQuery({ queryKey: ['patient', patientId], queryFn: () => getPatient(patientId) });
export const useEncounters = (patientId: string) => useQuery({ queryKey: ['encounters', patientId], queryFn: () => getEncounters(patientId) });
export const usePatientQuestionnaireStatuses = (patientId: string) => useQuery({ queryKey: ['patient-questionnaire-statuses', patientId], queryFn: () => getPatientQuestionnaireStatuses(patientId) });
export const useQuestionnaires = () => useQuery({ queryKey: ['questionnaires'], queryFn: getQuestionnaires });
export const useCreateScreening = () => useMutation({ mutationFn: createScreeningSession });
export const useCreateEncounter = (patientId: string) => useMutation({ mutationFn: (payload: CreateEncounterRequest) => createEncounter(patientId, payload) });
export const useScreeningSession = (id: string) => useQuery({ queryKey: ['screening', id], queryFn: () => getScreeningSession(id) });
export const useScreeningResponse = (id: string) => useQuery({ queryKey: ['screening-response', id], queryFn: () => getScreeningResponse(id) });
export const useWriteScreeningResponseToEpa = (id: string) => useMutation({ mutationFn: () => writeScreeningResponseToEpa(id) });
export const usePublishScreeningPdfToIsikDocumentExchange = (id: string) => useMutation({ mutationFn: () => publishScreeningPdfToIsikDocumentExchange(id) });
export const useExportScreeningResponseToMirth = (id: string) => useMutation({ mutationFn: () => exportScreeningResponseToMirth(id) });
export const usePublicForm = (token: string) => useQuery({ queryKey: ['public-form', token], queryFn: () => getPublicFormContext(token), retry: false });
export const useSubmitAnswers = (token: string) => useMutation({ mutationFn: (answers: Record<string, unknown>) => submitAnswers(token, answers) });
export const useSubmitQuestionnaireResponse = (token: string) => useMutation({ mutationFn: (questionnaireResponse: QuestionnaireResponse) => submitQuestionnaireResponse(token, questionnaireResponse) });
export const useSeedDemoData = () => useMutation({ mutationFn: seedDemoData });

export const useUploadQuestionnaire = () => useMutation({ mutationFn: uploadQuestionnaire });
