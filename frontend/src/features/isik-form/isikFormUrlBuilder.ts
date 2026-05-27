export interface IsikFormUrlOptions {
  isikBaseUrl?: string;
  fhirBaseUrl: string;
  questionnaireId: string;
  patientId: string;
  encounterId: string;
  minimal?: 'true' | 'withButtons';
}

export function relativeFhirId(value: string): string {
  const parts = value.split('/');
  return parts[parts.length - 1] ?? value;
}

export function buildIsikFormUrl(options: IsikFormUrlOptions): string {
  const baseUrl = options.isikBaseUrl ?? import.meta.env.VITE_ISIK_FORM_BASE_URL ?? 'http://localhost:5174';
  const url = new URL(baseUrl.endsWith('/') ? baseUrl : `${baseUrl}/`);
  url.searchParams.set('base', options.fhirBaseUrl);
  url.searchParams.set('id', relativeFhirId(options.questionnaireId));
  url.searchParams.set('patient', relativeFhirId(options.patientId));
  url.searchParams.set('encounter', relativeFhirId(options.encounterId));
  url.searchParams.set('minimal', options.minimal ?? 'withButtons');
  return url.toString();
}
