export function HomePage() {
  return (
    <section className="home-page">
      <div className="hero-card">
        <div className="hero-copy">
        </div>

        <div className="overview-card" aria-label="Architektur und Datenfluss des Onkologischen Basis-Screenings">
          <img
            className="overview-image"
            src="/basisscreening-overview.png"
            alt="Architektur und Datenfluss: Session, QR-Code, Formular, FHIR, PDF und ePA"
          />
        </div>
      </div>
    </section>
  );
}
