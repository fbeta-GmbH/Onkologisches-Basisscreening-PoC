import { useState } from 'react';
import { Link } from 'react-router-dom';
import { usePatientSearch } from '../../api/hooks';
import { Loading } from '../../components/Loading';
import { toLogicalId } from '../../utils/fhirId';

export function StaffHomePage() {
  const [query, setQuery] = useState('');
  const patients = usePatientSearch(query);
  const patientCount = patients.data?.length ?? 0;

  return (
    <section className="card staff-page">
      <div className="page-header">
        <div>
          <span className="kicker">Klinikportal</span>
          <h1>Patientenübersicht</h1>
          <p className="muted">
            Wähle einen Patienten aus, um Encounter, Questionnaires und Screening-Status in einem klaren Workflow zu verwalten.
          </p>
        </div>
      </div>

      <div className="stats-grid" aria-label="Übersicht">
        <div className="stat-card">
          <span className="stat-value">{patientCount}</span>
          <span className="stat-label">geladene Patienten</span>
        </div>
        <div className="stat-card">
          <span className="stat-value">FHIR</span>
          <span className="stat-label">serverseitige Datenbasis</span>
        </div>
        <div className="stat-card">
          <span className="stat-value">Demo</span>
          <span className="stat-label">präsentationsbereiter Ablauf</span>
        </div>
      </div>

      <div className="panel search-panel">
        <label>
          Patient suchen
          <input value={query} onChange={e => setQuery(e.target.value)} placeholder="Name eingeben oder leer lassen" />
        </label>
      </div>

      {patients.isLoading && <Loading />}
      <ul className="patient-list" aria-label="Patientenliste">
        {(patients.data ?? []).map(patient => (
          <li key={patient.id}>
            <Link className="patient-card" to={`/staff/patients/${toLogicalId(patient.id)}`}>
              <span className="patient-name">{patient.lastName}, {patient.firstName}</span>
              <span className="meta">Geboren: {patient.birthDate ?? 'unbekannt'} · {patient.id}</span>
            </Link>
          </li>
        ))}
      </ul>

      {!patients.isLoading && (patients.data ?? []).length === 0 && (
        <div className="empty-state">
          <strong>Keine Patienten gefunden.</strong>
          <p className="muted">Passe die Suche an oder lade die Liste ohne Suchbegriff.</p>
        </div>
      )}
    </section>
  );
}
