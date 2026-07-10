# Produktmodule

Dieses Verzeichnis enthält die kundenfähig getrennten Backend-Module. Jedes Modul hat eine eigene README mit Zweck, Abhängigkeiten und Auslieferungsregel.

## Abhängigkeitsrichtung

```text
core
  ↑
fhir-r4-client
  ↑
screening-core
  ↑
questionnaire-core
  ↑
staff-workflow / patient-form-api
```

Optionale Module hängen nur an den benötigten Basismodulen:

```text
pdf-reporting              -> fhir-r4-client, screening-core
integration-isik-document  -> pdf-reporting
integration-epa            -> fhir-r4-client, screening-core
integration-hl7-adt        -> fhir-r4-client
integration-mirth-export    -> fhir-r4-client, screening-core
```