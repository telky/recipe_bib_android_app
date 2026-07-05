# Meine Rezeptbibliothek

Eine Android-App zur Verwaltung deiner persoenlichen Rezeptsammlung. Erstelle, organisiere, durchsuche und teile deine Lieblingsrezepte.

## Features

- Rezepte erstellen, bearbeiten, duplizieren und archivieren
- Kategorien und Tags zur Organisation
- Volltextsuche mit Filter- und Sortierfunktionen
- Portionsrechner mit automatischer Zutaten-Skalierung
- Einkaufsliste mit Bring!-Integration
- Import von Rezepten (URL, Text, Zwischenablage, JSON, PDF)
- Export als JSON, Markdown, Text und PDF
- Kochverlauf und Notizen pro Rezept
- Foto-Verwaltung fuer Rezeptbilder
- KI-Schnittstelle fuer zukuenftige Erweiterungen (OCR, Vorschlaege)

## Tech Stack

| Komponente | Technologie |
|---|---|
| Sprache | Kotlin 2.1 |
| UI | Jetpack Compose + Material 3 |
| Architektur | MVVM + Clean Architecture |
| DI | Hilt (Dagger) |
| Datenbank | Room mit FTS4-Volltextsuche |
| Navigation | Navigation Compose |
| Serialisierung | Kotlinx Serialization |
| Bilder | Coil |
| Testing | JUnit 5 + Kotest (Property-based) |

## Voraussetzungen

- Android Studio Hedgehog (2023.1.1) oder neuer
- JDK 17
- Android SDK 35 (compileSdk)
- Min SDK 26 (Android 8.0)

## Build

```bash
# Debug-Build
./gradlew assembleDebug

# Release-Build
./gradlew assembleRelease

# Unit Tests ausfuehren
./gradlew test

# Instrumentation Tests
./gradlew connectedAndroidTest
```

## Projektstruktur

```
app/src/main/java/com/rezeptbibliothek/app/
├── data/
│   ├── local/          # Room DB, DAOs, Entities, Converter
│   ├── mapper/         # Entity <-> Domain Mapper
│   └── repository/     # Repository-Implementierungen
├── di/                 # Hilt Dependency Injection Module
├── domain/
│   ├── model/          # Domain Models
│   ├── usecase/        # Use Cases
│   └── ai/            # KI-Service Interfaces
├── export/             # Export-Engine (JSON, Markdown, Text, PDF)
├── import_engine/      # Import-Engine (URL, Text, PDF, JSON)
├── integration/        # Externe Integrationen (Bring!, Share)
├── recognition/        # Bild-/Texterkennung
├── ui/
│   ├── components/     # Wiederverwendbare UI-Komponenten
│   ├── home/           # Startseite
│   ├── recipe/         # Rezept-Detail und Bearbeitung
│   ├── search/         # Suche und Filter
│   ├── shopping/       # Einkaufsliste
│   ├── import_export/  # Import/Export Screens
│   ├── navigation/     # Navigation und Routing
│   └── theme/          # Material Theme, Farben, Typografie
└── viewmodel/          # ViewModels
```

## Lizenz

Privates Projekt.
