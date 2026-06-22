# 🟢 Backend-Module

Das Backend ist als Gradle-Multi-Module-Projekt aufgebaut. Der vollständige Dev-Build liegt im Modul `app`; die eigentlichen Produktfähigkeiten liegen unter `modules/*`.

## Start

```bash
cd backend
./gradlew bootRun
```

Alternativ direkt:

```bash
./gradlew :app:bootRun
```

Tests:

```bash
./gradlew test
```

## Modularten

| Farbe  | Bedeutung                         |
|--------|-----------------------------------|
| 🟢     | Pflichtmodul für das Basisprodukt |
| 🧩     | Optionales Kundenmodul            |
| 🧪     | Demo-/Entwicklungsmodul           |

## Modulübersicht

| Modul                       | Typ  | Zweck                                                        |
|-----------------------------|-----:|--------------------------------------------------------------|
| `core`                      |   🟢 | gemeinsame Konfiguration, DTOs, Fehlerbehandlung             |
| `fhir-r4-client`            |   🟢 | HAPI-FHIR-Client und zentrale FHIR-Zugriffe                  |
| `screening-core`            |   🟢 | ScreeningSession, Token, In-Memory-Stores                    |
| `questionnaire-core`        |   🟢 | Questionnaire- und QuestionnaireResponse-Mapping             |
| `staff-workflow`            |   🟢 | Staff-API für Patienten, Encounters, Fragebögen und Sessions |
| `patient-form-api`          |   🟢 | öffentlicher Patientenformular-Flow                          |
| `pdf-reporting`             |   🧩 | PDF-Erzeugung und PDF-Download                               |
| `integration-hl7-adt`       |   🧩 | HL7-v2-ADT-Import für KIS/Mirth                              |
| `integration-isik-document` |   🧩 | ISiK-Dokumentenaustausch per FHIR DocumentReference          |
| `integration-epa`           |   🧩 | ePA-Exportpfad über HTTP Wrapper                             |
| `demo-data`                 |   🧪 | lokale Demo-Daten und Seed-Endpunkt                          |

## Kundenbuilds

Die App bindet im Dev-Build alle Module ein. Für Kundenpakete werden nur die gekauften optionalen Module in `app/build.gradle` eingebunden.

Beispiel Basiskunde:

```gradle
dependencies {
    implementation project(':modules:core')
    implementation project(':modules:fhir-r4-client')
    implementation project(':modules:screening-core')
    implementation project(':modules:questionnaire-core')
    implementation project(':modules:staff-workflow')
    implementation project(':modules:patient-form-api')
}
```

Beispiel Kunde mit ISiK-Dokumentenaustausch:

```gradle
dependencies {
    implementation project(':modules:core')
    implementation project(':modules:fhir-r4-client')
    implementation project(':modules:screening-core')
    implementation project(':modules:questionnaire-core')
    implementation project(':modules:staff-workflow')
    implementation project(':modules:patient-form-api')
    implementation project(':modules:pdf-reporting')
    implementation project(':modules:integration-isik-document')
}
```

## Feature Flags

Feature Flags bleiben zusätzlich erhalten. Sie ersetzen aber nicht die Kundentrennung.

```text
Nicht gekauft = Modul nicht einbinden
Gekauft, aber betrieblich deaktiviert = Modul einbinden, Feature Flag false
```

Die Laufzeitkonfiguration liegt in `app/src/main/resources/application.yml`.
