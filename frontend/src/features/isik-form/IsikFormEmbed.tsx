import { buildIsikFormUrl } from './isikFormUrlBuilder';

interface Props {
  fhirBaseUrl: string;
  questionnaireId: string;
  patientId: string;
  encounterId: string;
}

export function IsikFormEmbed({ fhirBaseUrl, questionnaireId, patientId, encounterId }: Props) {
  const src = buildIsikFormUrl({ fhirBaseUrl, questionnaireId, patientId, encounterId, minimal: 'withButtons' });
  return (
    <section className="card">
      <h2>FHIR Formular</h2>
      <p className="muted">
        Eingebettet über gematik ISiK Formular PoC. Die finale MVP-Übergabe erfolgt unten über die einfache Antwort-Brücke,
        weil ein iframe nicht zuverlässig eine QuestionnaireResponse an das Parent-Frontend zurückgeben kann.
      </p>
      <iframe title="ISiK Formular PoC" src={src} className="isik-frame" data-testid="isik-frame" />
    </section>
  );
}
