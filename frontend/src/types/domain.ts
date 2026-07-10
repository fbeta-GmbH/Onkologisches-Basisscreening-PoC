export type ScreeningStatus = 'CREATED' | 'OPENED' | 'COMPLETED' | 'EXPIRED' | 'CANCELLED';

export interface Patient {
  id: string;
  firstName: string;
  lastName: string;
  birthDate?: string;
}

export interface Encounter {
  id: string;
  patientId: string;
  status: string;
  type?: string;
  reason?: string;
  startedAt?: string;
}

export interface CreateEncounterRequest {
  reason: string;
  type?: string;
  status?: string;
  startedAt?: string;
}

export interface QuestionnaireItem {
  linkId: string;
  text: string;
  type: 'string' | 'text' | 'integer' | 'decimal' | 'boolean' | 'choice' | 'date' | string;
  required: boolean;
}

export interface Questionnaire {
  id: string;
  title: string;
  version?: string;
  url?: string;
  items?: QuestionnaireItem[];
}


export interface PatientQuestionnaireStatus {
  screeningSessionId: string;
  questionnaireId: string;
  questionnaireTitle: string;
  questionnaireVersion?: string;
  encounterId: string;
  encounterReason?: string;
  status: ScreeningStatus;
  createdAt: string;
  openedAt?: string;
  completedAt?: string;
  questionnaireResponseFhirId?: string;
}

export interface ScreeningSession {
  id: string;
  patientFhirId: string;
  encounterFhirId: string;
  questionnaireFhirId: string;
  status: ScreeningStatus;
  tokenExpiresAt: string;
  openedAt?: string;
  completedAt?: string;
  questionnaireResponseFhirId?: string;
  createdAt: string;
  updatedAt: string;
}

export interface CreateScreeningSessionRequest {
  patientId: string;
  encounterId: string;
  questionnaireId: string;
}

export interface CreateScreeningSessionResponse {
  screeningSessionId: string;
  status: ScreeningStatus;
  fillUrl: string;
  tokenExpiresAt: string;
}

export interface PublicFormContext {
  screeningSessionId: string;
  status: ScreeningStatus;
  fhirBaseUrl?: string;
  patientId: string;
  encounterId: string;
  questionnaireId: string;
  questionnaireCanonical?: string;
  questionnaire?: Questionnaire;
  questionnaireResource?: Record<string, unknown>;
}


export interface SubmitFormResponse {
  screeningSessionId: string;
  status: ScreeningStatus;
  questionnaireResponseId: string;
}

export interface QuestionnaireResponse {
  resourceType: 'QuestionnaireResponse';
  status: string;
  subject?: { reference?: string };
  encounter?: { reference?: string };
  questionnaire?: string;
  authored?: string;
  item?: unknown[];
  [key: string]: unknown;
}

export interface ApiErrorBody {
  code: string;
  message: string;
}

export interface EpaWriteResponse {
  status: string;
  message: string;
  documentEntryUuid: string;
  questionnaireResponseFhirId: string;
}

export interface IsikDocumentPublishResponse {
  status: string;
  message: string;
  documentReferenceId: string;
  questionnaireResponseFhirId: string;
  documentServerBaseUrl: string;
}

export interface MirthExportResponse {
  status: string;
  message: string;
  questionnaireResponseFhirId: string;
  mirthHttpStatus: number;
}

export interface AppFeatureConfig {
  pdfReportingEnabled: boolean;
  isikDocumentExchangeEnabled: boolean;
  epaExportEnabled: boolean;
  mirthIntegrationEnabled: boolean;
  mirthExportEnabled: boolean;
}
