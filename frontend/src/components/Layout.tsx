import { NavLink, Outlet } from 'react-router-dom';

export function Layout() {
  return (
    <div className="app-shell">
      <header className="topbar">
        <NavLink className="brand" to="/staff/patients" aria-label="Zur Patientenübersicht">
          <span className="brand-mark">OS</span>
          <span className="brand-text">
            <span className="brand-title">Onkologisches Basisscreening</span>
            <span className="brand-subtitle">FHIR Demo · Klinikworkflow</span>
          </span>
        </NavLink>
        <nav aria-label="Hauptnavigation">
          <NavLink className="nav-link" to="/staff/patients">
            Patientensuche
          </NavLink>
        </nav>
      </header>
      <main className="container">
        <Outlet />
      </main>
    </div>
  );
}
