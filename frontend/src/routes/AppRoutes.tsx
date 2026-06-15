import { Navigate, createBrowserRouter } from 'react-router-dom';
import { Layout } from '../components/Layout';
import { PatientSearchPage } from '../features/staff/PatientSearchPage';
import { PatientDetailPage } from '../features/staff/PatientDetailPage';
import { CreateScreeningPage } from '../features/staff/CreateScreeningPage';
import { ScreeningDetailPage } from '../features/staff/ScreeningDetailPage';
import { QuestionnaireResponsePage } from '../features/staff/QuestionnaireResponsePage';
import { HomePage } from '../features/home/HomePage';
import { PatientFillFormPage } from '../features/patient/PatientFillFormPage';
import { AlreadySubmittedPage, NotFoundPage, SuccessPage, TokenExpiredPage } from '../features/patient/StatusPages';

export const router = createBrowserRouter([
  {
    element: <Layout />,
    children: [
      { path: '/', element: <HomePage /> },
      { path: '/staff', element: <Navigate to="/staff/patients" replace /> },
      { path: '/staff/patients', element: <PatientSearchPage /> },
      { path: '/staff/patients/:patientId', element: <PatientDetailPage /> },
      { path: '/staff/create-screening/:patientId/:encounterId', element: <CreateScreeningPage /> },
      { path: '/staff/screenings/:screeningSessionId', element: <ScreeningDetailPage /> },
      { path: '/staff/screenings/:screeningSessionId/response', element: <QuestionnaireResponsePage /> },
      { path: '/fill/:token', element: <PatientFillFormPage /> },
      { path: '/fill/:token/success', element: <SuccessPage /> },
      { path: '/token-expired', element: <TokenExpiredPage /> },
      { path: '/already-submitted', element: <AlreadySubmittedPage /> },
      { path: '/not-found', element: <NotFoundPage /> },
      { path: '*', element: <NotFoundPage /> }
    ]
  }
]);
