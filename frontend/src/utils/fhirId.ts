export function toLogicalId(idOrReference: string | undefined | null): string {
  if (!idOrReference) return '';
  const decoded = decodeURIComponent(idOrReference);
  return decoded.includes('/') ? decoded.split('/').filter(Boolean).pop() ?? '' : decoded;
}

export function toReference(resourceType: string, idOrReference: string | undefined | null): string {
  const decoded = decodeURIComponent(idOrReference ?? '');
  if (decoded.startsWith(`${resourceType}/`)) return decoded;
  return `${resourceType}/${toLogicalId(decoded)}`;
}

export function toPatientReference(idOrReference: string | undefined | null): string {
  return toReference('Patient', idOrReference);
}

export function toEncounterReference(idOrReference: string | undefined | null): string {
  return toReference('Encounter', idOrReference);
}

export function toQuestionnaireReference(idOrReference: string | undefined | null): string {
  return toReference('Questionnaire', idOrReference);
}
