import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { QuestionnaireResponsePage } from '../features/staff/QuestionnaireResponsePage';

vi.mock('../api/hooks', () => ({
  useAppFeatureConfig: () => ({ isLoading: false, data: { pdfReportingEnabled: true, isikDocumentExchangeEnabled: false, epaExportEnabled: true, mirthIntegrationEnabled: false } }),
  useWriteScreeningResponseToEpa: () => ({
    mutate: vi.fn(),
    isPending: false,
    isSuccess: false,
    isError: false
  }),
  useScreeningResponse: () => ({
    isLoading: false,
    data: {
      resourceType: 'QuestionnaireResponse',
      status: 'completed',
      subject: { reference: 'Patient/123' },
      encounter: { reference: 'Encounter/456' },
      questionnaire: 'http://example.org/q|1.0.0',
      authored: '2026-05-17T12:00:00Z',
      item: []
    }
  })
}));

describe('QuestionnaireResponsePage', () => {
  it('shows FHIR JSON and important references', () => {
    render(<MemoryRouter initialEntries={['/staff/screenings/session-1/response']}><Routes><Route path="/staff/screenings/:screeningSessionId/response" element={<QuestionnaireResponsePage />} /></Routes></MemoryRouter>);
    expect(screen.getByText('Patient/123')).toBeInTheDocument();
    expect(screen.getByText('Encounter/456')).toBeInTheDocument();
    expect(screen.getByText('http://example.org/q|1.0.0')).toBeInTheDocument();
    expect(screen.getAllByText(/QuestionnaireResponse/).length).toBeGreaterThan(0);
  });
});
