import { NavLink, Outlet, useLocation } from 'react-router-dom';

const PATIENT_STATUS_PATHS = new Set(['/token-expired', '/already-submitted', '/not-found']);

function isPatientRoute(pathname: string) {
  return pathname.startsWith('/fill/') || PATIENT_STATUS_PATHS.has(pathname);
}

export function Layout() {
  const location = useLocation();
  const patientMode = isPatientRoute(location.pathname);

  return (
    <div className={patientMode ? 'app-shell patient-shell' : 'app-shell staff-shell'}>
      <header className={patientMode ? 'topbar patient-topbar' : 'topbar'}>
        {patientMode ? (
          <div className="brand patient-brand" aria-label="Patientenbereich">
            <span className="brand-mark patient-brand-mark">P</span>
            <span className="brand-text">
              <span className="brand-title">Patientenbereich</span>
              <span className="brand-subtitle">Onkologisches Basisscreening · Geschützte Eingabe</span>
            </span>
          </div>
        ) : (
          <NavLink className="brand" to="/staff/patients" aria-label="Zur Patientenübersicht">
            <span className="brand-mark">OS</span>
            <span className="brand-text">
              <span className="brand-title">Onkologisches Basisscreening</span>
              <span className="brand-subtitle">FHIR Demo · Klinikworkflow</span>
            </span>
          </NavLink>
        )}
        {patientMode ? (
          <div className="patient-mode-badge" aria-label="Aktueller Bereich">
            Externer Formularbereich
          </div>
        ) : (
          <nav aria-label="Hauptnavigation">
            <NavLink className="nav-link" to="/staff/patients">
              Patientensuche
            </NavLink>
          </nav>
        )}
      </header>
      <main className={patientMode ? 'container patient-container' : 'container'}>
        <Outlet />
      </main>
    </div>
  );
}
