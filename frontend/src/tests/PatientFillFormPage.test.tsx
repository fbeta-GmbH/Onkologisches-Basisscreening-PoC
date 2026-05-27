import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { PatientFillFormPage } from '../features/patient/PatientFillFormPage';
import { AlreadySubmittedPage, SuccessPage, TokenExpiredPage } from '../features/patient/StatusPages';

const mutateAsync = vi.fn();
let formError: unknown = null;

vi.mock('../features/isik-form/LFormsRenderer', () => ({
  LFormsRenderer: ({ onSubmit }: { onSubmit: (qr: unknown) => Promise<void> }) => (
    <form data-testid="lhc-form" onSubmit={(event) => { event.preventDefault(); void onSubmit({ resourceType: 'QuestionnaireResponse', status: 'completed', item: [] }); }}>
      <div data-testid="lforms-container">LHC-Forms Formular</div>
      <button type="submit">Final absenden</button>
    </form>
  )
}));

vi.mock('../api/hooks', () => ({
  usePublicForm: () => ({
    isLoading: false,
    error: formError,
    data: formError ? undefined : {
      screeningSessionId: 'session-1',
      status: 'CREATED',
      fhirBaseUrl: 'http://localhost:8081/fhir',
      patientId: 'Patient/123',
      encounterId: 'Encounter/456',
      questionnaireId: 'Questionnaire/789',
      questionnaire: {
        id: 'Questionnaire/789',
        title: 'Onkologisches Basisscreening',
        items: []
      },
      questionnaireResource: {
        resourceType: 'Questionnaire',
        id: '789',
        status: 'active',
        item: []
      }
    }
  }),
  useSubmitQuestionnaireResponse: () => ({ isPending: false, mutateAsync })
}));

vi.mock('../api/client', async () => {
  const actual = await vi.importActual<typeof import('../api/client')>('../api/client');
  return {
    ...actual,
    apiStatus: (error: any) => error?.status,
    apiMessage: () => 'Fehler'
  };
});

function renderPage(path = '/fill/token-1') {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/fill/:token" element={<PatientFillFormPage />} />
        <Route path="/fill/:token/success" element={<SuccessPage />} />
        <Route path="/token-expired" element={<TokenExpiredPage />} />
        <Route path="/already-submitted" element={<AlreadySubmittedPage />} />
      </Routes>
    </MemoryRouter>
  );
}

describe('PatientFillFormPage', () => {
  it('loads the form for a valid token', () => {
    formError = null;
    renderPage();
    expect(screen.getByText('Onkologisches Basisscreening')).toBeInTheDocument();
    expect(screen.getByTestId('lforms-container')).toBeInTheDocument();
  });

  it('navigates to success after submit', async () => {
    formError = null;
    mutateAsync.mockResolvedValue({ screeningSessionId: 'session-1', status: 'COMPLETED', questionnaireResponseId: 'QuestionnaireResponse/1' });
    renderPage();
    fireEvent.submit(screen.getByTestId('lhc-form'));
    await waitFor(() => expect(screen.getByText('Vielen Dank')).toBeInTheDocument());
  });

  it('navigates to token expired on 410', async () => {
    formError = { status: 410 };
    renderPage();
    await waitFor(() => expect(screen.getByText('Link abgelaufen')).toBeInTheDocument());
  });

  it('navigates to already submitted on 409', async () => {
    formError = { status: 409 };
    renderPage();
    await waitFor(() => expect(screen.getByText('Bereits abgesendet')).toBeInTheDocument());
  });
});
