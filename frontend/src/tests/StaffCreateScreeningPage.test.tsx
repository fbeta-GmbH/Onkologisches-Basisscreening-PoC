import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { describe, expect, it, vi } from 'vitest';
import { CreateScreeningPage } from '../features/staff/CreateScreeningPage';

const mutate = vi.fn();

vi.mock('qrcode.react', async () => {
  const React = await import('react');

  return {
    QRCodeCanvas: React.forwardRef<HTMLCanvasElement, { value: string }>(({ value }, ref) => (
      <canvas ref={ref} data-testid="qr">{value}</canvas>
    ))
  };
});
vi.mock('../api/hooks', () => ({
  useQuestionnaires: () => ({ isLoading: false, data: [{ id: 'Questionnaire/789', title: 'Onkologisches Basisscreening', version: '1.0.0', items: [] }] }),
  useCreateScreening: () => ({
    isPending: false,
    mutate,
    data: { screeningSessionId: 'session-1', status: 'CREATED', fillUrl: 'http://localhost:5173/fill/token', tokenExpiresAt: '2026-05-17T12:00:00' }
  }),
  useUploadQuestionnaire: () => ({
    isPending: false,
    mutateAsync: vi.fn(),
    data: undefined,
    error: undefined
  })
}));

describe('CreateScreeningPage', () => {
  it('staff can create a screening and sees link plus QR code', async () => {
    const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
    vi.spyOn(HTMLCanvasElement.prototype, 'toDataURL').mockReturnValue('data:image/png;base64,qr');

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={['/staff/create-screening/123/456']}>
          <Routes><Route path="/staff/create-screening/:patientId/:encounterId" element={<CreateScreeningPage />} /></Routes>
        </MemoryRouter>
      </QueryClientProvider>
    );
    fireEvent.click(screen.getByRole('button', { name: 'ScreeningSession erstellen' }));
    await waitFor(() => expect(mutate).toHaveBeenCalledWith(
      { patientId: 'Patient/123', encounterId: 'Encounter/456', questionnaireId: 'Questionnaire/789' },
      expect.objectContaining({ onSuccess: expect.any(Function) })
    ));
    expect(screen.getAllByText('http://localhost:5173/fill/token').length).toBeGreaterThan(0);
    expect(screen.getByTestId('qr')).toBeInTheDocument();
  });
});
