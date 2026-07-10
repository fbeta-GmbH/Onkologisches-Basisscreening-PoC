import { fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { ScreeningResultActions } from '../features/staff/ScreeningResultActions';

const exportToMirth = vi.fn();

vi.mock('../api/hooks', () => ({
  useAppFeatureConfig: () => ({
    isLoading: false,
    data: {
      pdfReportingEnabled: false,
      isikDocumentExchangeEnabled: false,
      epaExportEnabled: false,
      mirthIntegrationEnabled: false,
      mirthExportEnabled: true
    }
  }),
  useWriteScreeningResponseToEpa: () => ({
    mutate: vi.fn(),
    isPending: false,
    isError: false,
    data: undefined
  }),
  usePublishScreeningPdfToIsikDocumentExchange: () => ({
    mutate: vi.fn(),
    isPending: false,
    isError: false,
    data: undefined
  }),
  useExportScreeningResponseToMirth: () => ({
    mutate: exportToMirth,
    isPending: false,
    isError: false,
    data: undefined
  })
}));

describe('ScreeningResultActions', () => {
  it('shows the configured Mirth export action and triggers it', () => {
    render(
      <MemoryRouter>
        <ScreeningResultActions screeningSessionId="session-1" />
      </MemoryRouter>
    );

    fireEvent.click(screen.getByRole('button', { name: 'FHIR an Mirth senden' }));

    expect(exportToMirth).toHaveBeenCalledTimes(1);
    expect(screen.getByRole('link', { name: 'FHIR anschauen' })).toHaveAttribute(
      'href',
      '/staff/screenings/session-1/response'
    );
  });
});
