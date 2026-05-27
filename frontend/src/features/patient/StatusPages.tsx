import { Link } from 'react-router-dom';

export function SuccessPage() {
  return (
    <section className="card status-page">
      <div className="status-icon">✓</div>
      <h1>Vielen Dank</h1>
      <p className="muted">Das Screening wurde erfolgreich übermittelt.</p>
    </section>
  );
}

export function TokenExpiredPage() {
  return (
    <section className="card status-page">
      <div className="status-icon">!</div>
      <h1>Link abgelaufen</h1>
      <p className="muted">Der Formular-Link ist nicht mehr gültig.</p>
    </section>
  );
}

export function AlreadySubmittedPage() {
  return (
    <section className="card status-page">
      <div className="status-icon">✓</div>
      <h1>Bereits abgesendet</h1>
      <p className="muted">Dieses Screening wurde bereits abgeschlossen.</p>
    </section>
  );
}

export function NotFoundPage() {
  return (
    <section className="card status-page">
      <div className="status-icon">?</div>
      <h1>Nicht gefunden</h1>
      <p className="muted">Der angeforderte Link oder Datensatz wurde nicht gefunden.</p>
      <Link className="button secondary" to="/staff">Zur Startseite</Link>
    </section>
  );
}
