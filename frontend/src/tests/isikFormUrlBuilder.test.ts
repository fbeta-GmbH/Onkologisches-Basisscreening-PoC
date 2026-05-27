import { describe, expect, it } from 'vitest';
import { buildIsikFormUrl, relativeFhirId } from '../features/isik-form/isikFormUrlBuilder';

describe('IsikFormUrlBuilder', () => {
  it('extracts relative FHIR IDs', () => {
    expect(relativeFhirId('Questionnaire/789')).toBe('789');
    expect(relativeFhirId('Patient/123')).toBe('123');
    expect(relativeFhirId('Encounter/456')).toBe('456');
  });

  it('builds PoC URL with base, questionnaire, patient, encounter and minimal mode', () => {
    const url = buildIsikFormUrl({
      isikBaseUrl: 'http://localhost:5174',
      fhirBaseUrl: 'http://localhost:8081/fhir',
      questionnaireId: 'Questionnaire/789',
      patientId: 'Patient/123',
      encounterId: 'Encounter/456',
      minimal: 'withButtons'
    });
    const parsed = new URL(url);
    expect(parsed.searchParams.get('base')).toBe('http://localhost:8081/fhir');
    expect(parsed.searchParams.get('id')).toBe('789');
    expect(parsed.searchParams.get('patient')).toBe('123');
    expect(parsed.searchParams.get('encounter')).toBe('456');
    expect(parsed.searchParams.get('minimal')).toBe('withButtons');
  });
});
