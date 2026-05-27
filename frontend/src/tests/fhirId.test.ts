import { describe, expect, it } from 'vitest';
import { toEncounterReference, toLogicalId, toPatientReference } from '../utils/fhirId';

describe('fhirId utilities', () => {
  it('extracts logical ids from references and encoded route params', () => {
    expect(toLogicalId('Patient/1000')).toBe('1000');
    expect(toLogicalId('Patient%2F1000')).toBe('1000');
    expect(toLogicalId('1000')).toBe('1000');
  });

  it('builds stable FHIR references for backend requests', () => {
    expect(toPatientReference('1000')).toBe('Patient/1000');
    expect(toPatientReference('Patient/1000')).toBe('Patient/1000');
    expect(toEncounterReference('2000')).toBe('Encounter/2000');
  });
});
