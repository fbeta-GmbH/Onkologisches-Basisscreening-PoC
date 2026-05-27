import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { CreateScreeningPage } from '../features/staff/CreateScreeningPage';

const mutate = vi.fn();

vi.mock('qrcode.react', () => ({ QRCodeSVG: ({ value }: { value: string }) => <svg data-testid="qr">{value}</svg> }));
vi.mock('../api/hooks', () => ({
  useQuestionnaires: () => ({ isLoading: false, data: [{ id: 'Questionnaire/789', title: 'Onkologisches Basisscreening', version: '1.0.0', items: [] }] }),
  useCreateScreening: () => ({
    isPending: false,
    mutate,
    data: { screeningSessionId: 'session-1', status: 'CREATED', fillUrl: 'http://localhost:5173/fill/token', tokenExpiresAt: '2026-05-17T12:00:00' }
  })
}));

describe('CreateScreeningPage', () => {
  it('staff can create a screening and sees link plus QR code', async () => {
    render(
      <MemoryRouter initialEntries={['/staff/create-screening/123/456']}>
        <Routes><Route path="/staff/create-screening/:patientId/:encounterId" element={<CreateScreeningPage />} /></Routes>
      </MemoryRouter>
    );
    fireEvent.click(screen.getByRole('button', { name: 'ScreeningSession erstellen' }));
    await waitFor(() => expect(mutate).toHaveBeenCalledWith({ patientId: 'Patient/123', encounterId: 'Encounter/456', questionnaireId: 'Questionnaire/789' }));
    expect(screen.getAllByText('http://localhost:5173/fill/token').length).toBeGreaterThan(0);
    expect(screen.getByTestId('qr')).toBeInTheDocument();
  });
});
