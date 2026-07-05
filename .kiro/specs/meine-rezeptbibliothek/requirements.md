# Requirements Document

## Introduction

"Meine Rezeptbibliothek" ist eine moderne Android-App zur persönlichen Rezeptverwaltung für Sport, Fitness, Gesundheit und Ernährung. Sie dient als zentrale, private Rezeptdatenbank, die vollständig offline funktioniert. Rezepte sollen einfach gespeichert, organisiert, durchsucht, gefiltert und beim Kochen genutzt werden können. Der Fokus liegt auf intuitiver Bedienung, schneller Suche und einfacher Erweiterbarkeit.

## Glossary

- **App**: Die Android-Anwendung "Meine Rezeptbibliothek"
- **Recipe_Manager**: Die Komponente, die das Erstellen, Bearbeiten, Löschen, Archivieren und Duplizieren von Rezepten verwaltet
- **Import_Engine**: Die Komponente, die Rezepte aus verschiedenen Quellen importiert und automatisch strukturiert
- **Recognition_Engine**: Die Komponente, die Rezeptbestandteile automatisch erkennt und strukturiert
- **Search_Engine**: Die Komponente, die Volltextsuche und Live-Ergebnisse bereitstellt
- **Filter_Engine**: Die Komponente, die kombinierbare Filter auf Rezepte anwendet
- **Shopping_List_Manager**: Die Komponente, die Einkaufslisten aus Rezepten erstellt und verwaltet
- **Bring_Integration**: Die Komponente, die Zutaten an die Bring!-App überträgt
- **Export_Engine**: Die Komponente, die Rezepte in verschiedene Formate exportiert
- **Data_Store**: Die lokale Datenspeicherung auf dem Gerät des Nutzers
- **UI**: Die Benutzeroberfläche der App
- **Recipe**: Ein strukturiertes Rezept mit Titel, Beschreibung, Zutaten, Zubereitungsschritten und Metadaten
- **Category**: Eine vordefinierte oder benutzerdefinierte Klassifizierung für Rezepte
- **Tag**: Ein frei definierbares Schlagwort zur Kennzeichnung von Rezepten
- **Ingredient**: Eine einzelne Zutat mit Name, Menge und Einheit
- **Nutrition_Values**: Nährwertangaben eines Rezepts (Kalorien, Protein, Fett, Kohlenhydrate)
- **Portion**: Die Anzahl der Portionen eines Rezepts

## Requirements

### Requirement 1: Rezeptverwaltung

**User Story:** Als Nutzer möchte ich Rezepte erstellen, bearbeiten, löschen, archivieren und duplizieren, damit ich meine Rezeptsammlung flexibel verwalten kann.

#### Acceptance Criteria

1. WHEN the user submits a new recipe with at least a title (maximum 100 characters) and one ingredient, THE Recipe_Manager SHALL store the recipe in the Data_Store and display it in the recipe list
2. WHEN the user edits an existing recipe and submits valid changes, THE Recipe_Manager SHALL update the stored recipe data and reflect changes in all views within 1 second
3. WHEN the user deletes a recipe and confirms the deletion, THE Recipe_Manager SHALL remove the recipe from the Data_Store and from all views
4. WHEN the user archives a recipe, THE Recipe_Manager SHALL mark the recipe as archived, exclude it from default views, and make it accessible through a dedicated archived recipes view from which it can be restored to active status
5. WHEN the user duplicates a recipe, THE Recipe_Manager SHALL create an independent copy with all data fields preserved and a modified title indicating it is a copy, such that subsequent edits to the copy do not affect the original
6. WHEN the user marks a recipe as favorite, THE Recipe_Manager SHALL persist the favorite status and display the recipe in the favorites section
7. IF the user submits a recipe without a title or without at least one ingredient, THEN THE Recipe_Manager SHALL reject the submission, display an error message indicating the missing required fields, and retain the user's entered data in the form
8. IF the user cancels the deletion confirmation, THEN THE Recipe_Manager SHALL preserve the recipe unchanged in the Data_Store

### Requirement 2: Rezeptimport

**User Story:** Als Nutzer möchte ich Rezepte aus verschiedenen Quellen importieren, damit ich vorhandene Rezepte schnell in meine Bibliothek übernehmen kann.

#### Acceptance Criteria

1. WHEN the user imports text content, THE Import_Engine SHALL parse the text and create a structured recipe containing at minimum a title and either ingredients or instructions
2. WHEN the user imports a URL from a recipe website, THE Import_Engine SHALL extract recipe data from the webpage within 30 seconds and create a structured recipe containing at minimum a title and either ingredients or instructions
3. WHEN the user imports a PDF file of up to 20 MB, THE Import_Engine SHALL extract text content from the PDF and create a structured recipe containing at minimum a title and either ingredients or instructions
4. WHEN the user pastes content from the clipboard, THE Import_Engine SHALL parse the clipboard content and create a structured recipe containing at minimum a title and either ingredients or instructions
5. WHEN the user shares content to the App via Android share function, THE Import_Engine SHALL receive the shared content and create a structured recipe containing at minimum a title and either ingredients or instructions
6. WHEN the user imports AI-generated content, THE Import_Engine SHALL parse the content and create a structured recipe containing at minimum a title and either ingredients or instructions
7. WHEN a recipe is imported from any source, THE Import_Engine SHALL invoke the Recognition_Engine to automatically identify and populate the following fields where available: title, ingredients, instructions, servings, and preparation time
8. IF the Import_Engine cannot extract a title and at least one of ingredients or instructions from the imported content, THEN THE Import_Engine SHALL display an error indication to the user and not create a recipe entry
9. IF the URL is unreachable or the request times out after 30 seconds, THEN THE Import_Engine SHALL inform the user that the import failed due to a connection issue and not create a recipe entry
10. WHEN a recipe is successfully imported, THE Import_Engine SHALL present the structured recipe to the user for review before saving it to the library

### Requirement 3: Automatische Erkennung

**User Story:** Als Nutzer möchte ich, dass importierte Rezepte automatisch strukturiert werden, damit ich keine manuelle Formatierung vornehmen muss.

#### Acceptance Criteria

1. WHEN unstructured recipe content is provided, THE Recognition_Engine SHALL identify and extract the recipe title as a single text value of at most 200 characters
2. WHEN unstructured recipe content is provided, THE Recognition_Engine SHALL identify and extract the recipe description as a text value of at most 2000 characters
3. WHEN unstructured recipe content is provided, THE Recognition_Engine SHALL identify and extract ingredients, each with name (required), amount (optional), and unit (optional), up to a maximum of 100 ingredients
4. WHEN unstructured recipe content is provided, THE Recognition_Engine SHALL identify and extract the number of portions as a numeric value between 1 and 999
5. WHEN unstructured recipe content is provided, THE Recognition_Engine SHALL identify and extract preparation steps in sequential order, each as a separate text entry, up to a maximum of 100 steps
6. WHEN unstructured recipe content is provided, THE Recognition_Engine SHALL identify and extract preparation time and cooking time as numeric values in minutes (range 0 to 6000)
7. WHEN unstructured recipe content is provided, THE Recognition_Engine SHALL identify and extract difficulty level as one of the predefined values: easy, medium, or hard
8. WHEN unstructured recipe content is provided, THE Recognition_Engine SHALL identify and extract nutrition values where available, including at minimum calories, protein, carbohydrates, and fat per portion
9. WHEN unstructured recipe content is provided, THE Recognition_Engine SHALL suggest up to 10 matching categories and tags based on identified ingredients and preparation methods
10. IF the Recognition_Engine cannot identify a required field (title, ingredients, or preparation steps), THEN THE Recognition_Engine SHALL leave the field empty, indicate to the user which required fields could not be identified, and allow the user to fill them manually
11. IF the Recognition_Engine encounters content in German recipe format with locale-specific units or fraction notation, THEN THE Recognition_Engine SHALL parse and normalize these values into the standard structured format
12. IF the provided content contains fewer than 3 recognizable words, THEN THE Recognition_Engine SHALL reject the input and indicate to the user that the content is insufficient for recognition

### Requirement 4: Kategorien

**User Story:** Als Nutzer möchte ich Rezepte in Kategorien einordnen, damit ich meine Sammlung thematisch organisieren kann.

#### Acceptance Criteria

1. THE App SHALL provide predefined categories including Frühstück, Mittagessen, Abendessen, Snack, Dessert, Meal Prep, High Protein, Low Carb, Muskelaufbau, Abnehmen, Vegetarisch, Vegan, Glutenfrei, and Laktosefrei
2. WHEN the user assigns categories to a recipe, THE Recipe_Manager SHALL allow assignment of between 1 and all available categories (predefined and custom) to a single recipe
3. WHEN the user creates a custom category, THE App SHALL accept a category name of 1 to 30 characters, store the category, and make it available for all recipes, up to a maximum of 50 custom categories
4. IF the user attempts to create a custom category with a name that already exists (case-insensitive match), THEN THE App SHALL reject the creation and display an error message indicating the category name is already in use
5. WHEN the user removes a category from a recipe, THE Recipe_Manager SHALL update the recipe without affecting other recipes in that category
6. WHEN the user deletes a custom category, THE App SHALL remove the category from all recipes that reference it, remove it from the available categories list, and not affect any predefined categories
7. IF the user attempts to delete a predefined category, THEN THE App SHALL prevent the deletion and indicate that predefined categories cannot be removed

### Requirement 5: Tags

**User Story:** Als Nutzer möchte ich Rezepte mit frei definierbaren Tags versehen, damit ich sie nach meinen eigenen Kriterien wiederfinden kann.

#### Acceptance Criteria

1. WHEN the user adds a tag to a recipe, THE App SHALL associate the tag with the recipe and persist the association across sessions, where the tag name is between 1 and 50 characters in length
2. WHEN the user creates a new tag, THE App SHALL store the tag in the global tag list and offer it as a suggestion when tagging any recipe in the future
3. THE App SHALL allow at least 20 tags per recipe
4. WHEN the user types at least 1 character into the tag input field, THE App SHALL display up to 10 existing tags whose names contain the typed text using case-insensitive matching
5. IF the user attempts to add a tag that contains only whitespace or exceeds 50 characters, THEN THE App SHALL reject the input and display an error message indicating the tag name constraints
6. THE App SHALL treat tags as case-insensitive for uniqueness purposes, so that "Fitness" and "fitness" are considered the same tag
7. WHEN the user removes a tag from a recipe, THE App SHALL disassociate the tag from that recipe while retaining the tag in the global tag list for future use

### Requirement 6: Suche

**User Story:** Als Nutzer möchte ich Rezepte per Volltextsuche finden, damit ich schnell auf bestimmte Rezepte zugreifen kann.

#### Acceptance Criteria

1. WHEN the user enters a search term of at least 2 characters, THE Search_Engine SHALL perform a case-insensitive substring search across recipe titles, ingredients, categories, tags, and descriptions and display all matching recipes
2. WHILE the user is typing a search term, THE Search_Engine SHALL display matching results within 300 milliseconds of the last keystroke without requiring a submit action
3. WHEN the search yields no results, THE Search_Engine SHALL display a message indicating no matches were found for the entered search term
4. THE Search_Engine SHALL return results within 300 milliseconds for a database of up to 5000 recipes
5. WHEN the search returns multiple results, THE Search_Engine SHALL order results by relevance, prioritizing title matches over ingredient matches over description matches
6. WHEN the user clears the search field or deletes the search term below 2 characters, THE Search_Engine SHALL remove the search results and display the default recipe list
7. IF the search operation fails due to a system error, THEN THE Search_Engine SHALL display an error message indicating the search could not be completed

### Requirement 7: Filter

**User Story:** Als Nutzer möchte ich Rezepte nach verschiedenen Kriterien filtern, damit ich gezielt passende Rezepte finden kann.

#### Acceptance Criteria

1. THE Filter_Engine SHALL support filtering by: category (single or multi-select from available categories), tags (multi-select from available tags), calories (numeric range in kcal), protein (numeric range in grams), fat (numeric range in grams), carbohydrates (numeric range in grams), cooking time (numeric range in minutes), preparation time (numeric range in minutes), difficulty (selection from defined difficulty levels), favorites (toggle on/off), last cooked date (date range), and date added (date range)
2. WHEN the user applies multiple filters, THE Filter_Engine SHALL combine all active filters with AND logic and display only recipes matching all criteria
3. WHEN the user removes a filter, THE Filter_Engine SHALL update the displayed results to reflect the remaining active filters within 1 second
4. WHEN the user specifies a numeric range filter, THE Filter_Engine SHALL include recipes with values greater than or equal to the specified minimum and less than or equal to the specified maximum, and if only a minimum or only a maximum is provided, THE Filter_Engine SHALL treat the unspecified bound as unbounded
5. IF no recipes match the active filter combination, THEN THE Filter_Engine SHALL display an empty-state message indicating that no recipes match the current filters and keep all active filters visible for adjustment

### Requirement 8: Sortierung

**User Story:** Als Nutzer möchte ich Rezepte nach verschiedenen Kriterien sortieren, damit ich die relevantesten Rezepte zuerst sehen kann.

#### Acceptance Criteria

1. THE App SHALL support sorting recipes by: recipe title (alphabetical), newest added, oldest added, cooking time (ascending), protein content (descending), calorie content (ascending), rating (descending), and frequency cooked (descending)
2. WHEN the user selects a sort criterion, THE App SHALL reorder the displayed recipe list according to the selected criterion within 200 milliseconds
3. WHEN the user changes the sort direction, THE App SHALL reverse the order of the currently sorted list within 200 milliseconds
4. WHEN no sort criterion has been explicitly selected, THE App SHALL display recipes sorted by newest added (descending)
5. IF a recipe has no value for the selected sort criterion (e.g., no rating, no cooking time), THEN THE App SHALL place that recipe at the end of the sorted list regardless of sort direction
6. WHEN the user applies or removes a filter while a sort criterion is active, THE App SHALL maintain the current sort criterion and direction on the filtered results

### Requirement 9: Rezeptansicht

**User Story:** Als Nutzer möchte ich ein Rezept in einer übersichtlichen Detailansicht sehen, damit ich alle Informationen beim Kochen verfügbar habe.

#### Acceptance Criteria

1. WHEN the user opens a recipe, THE App SHALL display the following fields in this order: title, image, description, ingredients with amounts and units, portion count, step-by-step instructions numbered sequentially, nutrition values, categories, tags, personal notes, and recipe source
2. IF a recipe field contains no value (null or empty string), THEN THE App SHALL hide that field and its label from the view without leaving visible gaps in the layout
3. WHILE the user is viewing the recipe detail screen, THE App SHALL keep the screen active to prevent automatic screen lock for a maximum of 2 hours, after which the system default screen timeout SHALL resume
4. IF the recipe image fails to load or is unavailable, THEN THE App SHALL display a generic placeholder icon indicating no image is available

### Requirement 10: Zutaten und Portionsberechnung

**User Story:** Als Nutzer möchte ich die Portionsgröße ändern und alle Zutatenmengen automatisch umrechnen lassen, damit ich flexibel für verschiedene Personenzahlen kochen kann.

#### Acceptance Criteria

1. THE Recipe_Manager SHALL store each ingredient with name (maximum 100 characters), amount (numeric value between 0.01 and 99999.99), and unit
2. WHEN the user changes the portion count to a value between 1 and 99, THE App SHALL recalculate all ingredient amounts using the formula (original_amount × new_portion_count / original_portion_count) and display results rounded to 2 decimal places
3. WHEN the user changes the portion count, THE App SHALL display the recalculated amounts within 500 milliseconds without requiring a page reload
4. THE App SHALL display the original portion count and original ingredient amounts alongside the recalculated values so the user can compare them
5. IF the user enters a portion count that is less than 1, greater than 99, or non-numeric, THEN THE App SHALL reject the input, display an error message indicating the valid range, and retain the current portion count unchanged

### Requirement 11: Bilder

**User Story:** Als Nutzer möchte ich Bilder zu meinen Rezepten hinzufügen, damit ich eine visuelle Referenz habe.

#### Acceptance Criteria

1. WHEN the user adds an image to a recipe, THE Recipe_Manager SHALL accept images in JPEG or PNG format with a maximum file size of 10 MB, store the image locally in the Data_Store, and associate it with the recipe
2. THE Recipe_Manager SHALL support one title image and up to 20 additional images per recipe
3. WHEN the user removes an image from a recipe, THE Recipe_Manager SHALL delete the image from the Data_Store; IF the removed image is the title image, THEN THE Recipe_Manager SHALL clear the title image assignment for that recipe
4. IF image storage fails due to insufficient device storage or an unsupported file format, THEN THE Recipe_Manager SHALL display an error message indicating the reason for the failure and preserve the recipe in its previous state without the new image
5. WHEN the user selects an image from the device camera or gallery, THE Recipe_Manager SHALL allow the user to designate it as the title image or as an additional image

### Requirement 12: Persönliche Notizen

**User Story:** Als Nutzer möchte ich persönliche Notizen zu Rezepten hinterlegen, damit ich Änderungen, Tipps und Verbesserungen festhalten kann.

#### Acceptance Criteria

1. WHEN the user adds a note to a recipe, THE Recipe_Manager SHALL store the note as free-text content associated with the recipe, with a maximum length of 5000 characters
2. WHEN the user edits an existing note, THE Recipe_Manager SHALL persist the updated note content before displaying confirmation to the user
3. THE Recipe_Manager SHALL support up to 50 notes per recipe, displayed in reverse chronological order (newest first)
4. IF the user submits a note that is empty or contains only whitespace, THEN THE Recipe_Manager SHALL reject the submission and display an error message indicating that note content is required
5. WHEN the user deletes a note, THE Recipe_Manager SHALL remove the note from the recipe and no longer display it in the notes list
6. IF the user attempts to add a note exceeding 5000 characters, THEN THE Recipe_Manager SHALL prevent submission and display an error message indicating the maximum length has been exceeded

### Requirement 13: Einkaufsliste

**User Story:** Als Nutzer möchte ich Zutaten aus Rezepten in eine Einkaufsliste übernehmen, damit ich gezielt einkaufen kann.

#### Acceptance Criteria

1. WHEN the user adds a recipe to the shopping list, THE Shopping_List_Manager SHALL transfer all ingredients with their quantities based on the user-selected portion size at the time of adding
2. WHEN the user adds multiple recipes to the shopping list, THE Shopping_List_Manager SHALL merge ingredients that share the same name and the same unit of measurement by summing their amounts into a single entry
3. WHEN the user removes an ingredient from the shopping list, THE Shopping_List_Manager SHALL remove only that entry and preserve all other entries unchanged
4. WHEN the user marks an ingredient as purchased, THE Shopping_List_Manager SHALL display that ingredient with a strikethrough style and position it below all unpurchased items
5. IF the user adds recipes containing ingredients with the same name but incompatible units, THEN THE Shopping_List_Manager SHALL list those ingredients as separate entries without merging
6. WHEN the user opens the shopping list, THE Shopping_List_Manager SHALL display each entry showing the ingredient name, the total amount, and the unit of measurement

### Requirement 14: Bring! Integration

**User Story:** Als Nutzer möchte ich Zutaten direkt an die Bring!-App senden, damit ich meine gewohnte Einkaufs-App nutzen kann.

#### Acceptance Criteria

1. WHEN the user triggers "An Bring! senden", THE Bring_Integration SHALL transfer all selected ingredients with amounts multiplied by the ratio of the current portion size to the recipe's base portion size
2. WHEN the user triggers the Bring! transfer, THE Bring_Integration SHALL display all recipe ingredients pre-selected and allow the user to deselect individual ingredients before confirming the transfer
3. WHEN the user sends ingredients to Bring!, THE Bring_Integration SHALL transfer each ingredient with its name and adjusted amount including the unit of measurement
4. IF the Bring! app is not installed on the device, THEN THE Bring_Integration SHALL offer the Android share function as a fallback, sharing a text list of the selected ingredients with their adjusted amounts and units
5. THE Bring_Integration SHALL expose a defined interface for shopping list transfer that is independent of the Bring!-specific logic, so that additional shopping list apps can be added without modifying existing transfer functionality
6. IF the transfer to Bring! fails, THEN THE Bring_Integration SHALL display an error message indicating the transfer was unsuccessful and retain the user's ingredient selection for retry

### Requirement 15: Zuletzt Gekocht

**User Story:** Als Nutzer möchte ich sehen, wann und wie oft ich ein Rezept gekocht habe, damit ich Abwechslung in meinen Speiseplan bringen kann.

#### Acceptance Criteria

1. WHEN the user marks a recipe as cooked, THE Recipe_Manager SHALL record the current date and time as the last cooked date for that recipe
2. WHEN the user marks a recipe as cooked, THE Recipe_Manager SHALL increment the cooked counter for that recipe by 1, starting from 0 for recipes that have never been cooked
3. IF the user marks the same recipe as cooked more than once on the same calendar day, THEN THE Recipe_Manager SHALL record each instance separately, incrementing the counter for each marking
4. WHEN the user views a recipe, THE App SHALL display the last cooked date and the total cooked count for that recipe, or an indication that the recipe has never been cooked
5. THE Filter_Engine SHALL support filtering recipes by last cooked date, allowing the user to specify a date range with a start date and end date, and SHALL include recipes never cooked when filtering for recipes not cooked within a specified range
6. THE App SHALL support sorting the recipe list by cooked frequency (ascending and descending) and by last cooked date (oldest first and newest first), with recipes never cooked placed last when sorting by last cooked date newest-first and first when sorting oldest-first
7. IF the user attempts to mark a recipe as cooked while the device has no available storage to persist the record, THEN THE Recipe_Manager SHALL display an error message indicating the cooking record could not be saved and SHALL NOT increment the cooked counter

### Requirement 16: AI-Unterstützung (Architektur-Vorbereitung)

**User Story:** Als Nutzer möchte ich, dass die App für zukünftige KI-Features vorbereitet ist, damit später intelligente Funktionen ergänzt werden können.

#### Acceptance Criteria

1. THE App SHALL define an AI interface contract that declares separate operation signatures for each of the following capabilities: recipe structuring, category recognition, tag generation, ingredient detection, nutrition estimation, recipe improvement, alternative suggestions, and portion adjustment, such that each capability can be implemented independently without modifying the interface or core components
2. THE App SHALL provide all functionality defined in requirements 1–15 without any AI service connected, using no-operation fallbacks for all AI interface operations
3. WHERE an AI service is configured, THE App SHALL invoke the configured AI service through the AI interface to process Recognition_Engine output and return enriched results to the calling component
4. IF a configured AI service fails to respond within 10 seconds or returns an error, THEN THE App SHALL fall back to the non-AI behavior and continue operating without data loss

### Requirement 17: Datenspeicherung

**User Story:** Als Nutzer möchte ich, dass alle meine Daten lokal auf meinem Gerät gespeichert werden, damit ich die volle Kontrolle über meine Rezepte habe.

#### Acceptance Criteria

1. THE Data_Store SHALL persist all recipe data, images, categories, tags, shopping lists, and user preferences exclusively on the local device storage, with a maximum supported database size of 500 MB
2. THE App SHALL function fully without an internet connection, including creating, reading, updating, and deleting recipes, managing shopping lists, and browsing categories
3. THE Data_Store SHALL not transmit any user data to external servers and SHALL not initiate any outbound network connections for data storage or retrieval purposes
4. IF the app is closed unexpectedly, THEN THE Data_Store SHALL preserve all previously saved data without data loss by using transactional writes that are either fully committed or fully rolled back
5. IF the local storage capacity is insufficient to complete a save operation, THEN THE Data_Store SHALL reject the operation and display an error message indicating insufficient storage space while preserving all previously saved data intact
6. WHEN the user saves a recipe or modifies any stored data, THEN THE Data_Store SHALL persist the change within 2 seconds and confirm the successful save to the user through a visible acknowledgment

### Requirement 18: Export

**User Story:** Als Nutzer möchte ich meine Rezepte in verschiedenen Formaten exportieren, damit ich sie sichern oder teilen kann.

#### Acceptance Criteria

1. WHEN the user exports a recipe, THE Export_Engine SHALL support export in JSON, PDF, Markdown, and plain text formats and present the exported file via the system share sheet or save it to a user-selected location
2. WHEN the user exports in JSON format, THE Export_Engine SHALL include all stored recipe data fields (title, ingredients, preparation steps, servings, categories, tags, notes, and image references) in a valid JSON structure that is compatible with the app's import function for lossless round-trip
3. WHEN the user exports in PDF format, THE Export_Engine SHALL generate a document that contains the recipe title, ingredients list, preparation steps, servings, and embedded image (if available), each in a distinct labeled section
4. WHEN the user exports in Markdown format, THE Export_Engine SHALL produce valid Markdown syntax including headings, lists, and paragraphs representing the recipe structure
5. WHEN the user exports multiple recipes, THE Export_Engine SHALL allow batch export of up to 50 recipes in a single operation, producing one combined file (JSON array, multi-page PDF, or concatenated Markdown) or a ZIP archive containing individual files per recipe
6. IF an export operation fails due to insufficient storage, missing permissions, or an internal error, THEN THE Export_Engine SHALL display an error message indicating the cause of the failure and preserve the original recipe data unchanged

### Requirement 19: Import aus Dateiformaten

**User Story:** Als Nutzer möchte ich Rezepte aus Dateien importieren, damit ich bestehende Sammlungen übernehmen können.

#### Acceptance Criteria

1. WHEN the user imports a JSON file of up to 20 MB, THE Import_Engine SHALL validate the JSON against the recipe schema and create recipes with all available fields
2. WHEN the user imports a Markdown file of up to 20 MB, THE Import_Engine SHALL parse headings as section delimiters, bullet lists as ingredients, and ordered lists as preparation steps to create a structured recipe
3. WHEN the user imports a text file of up to 20 MB, THE Import_Engine SHALL parse the text content and invoke the Recognition_Engine to structure the recipe
4. WHEN the user imports a PDF file of up to 20 MB, THE Import_Engine SHALL extract text from the PDF and invoke the Recognition_Engine to structure the recipe
5. IF an imported file contains invalid JSON, unreadable PDF content, or data that does not conform to the recipe schema, THEN THE Import_Engine SHALL display a descriptive error message specifying the nature of the problem (e.g., invalid JSON syntax, missing required fields, corrupted PDF) and not create a recipe entry
6. IF an imported file exceeds 20 MB, THEN THE Import_Engine SHALL reject the file and display an error message indicating the file size limit

### Requirement 20: Startbildschirm

**User Story:** Als Nutzer möchte ich auf dem Startbildschirm einen schnellen Überblick über meine Rezeptsammlung haben, damit ich sofort loslegen kann.

#### Acceptance Criteria

1. WHEN the app is launched, THE UI SHALL display the following sections in order: a search field, a category overview showing all available categories, a favorites section showing the 10 most recently favorited recipes, a recently added section showing the 10 most recently created recipes, a recently cooked section showing the 10 recipes most recently marked as cooked, and a recommended section showing up to 5 recipes randomly selected from categories the user has cooked most frequently
2. WHEN the user taps the search field on the home screen, THE App SHALL navigate to the full search view
3. WHEN the user taps a category on the home screen, THE App SHALL display all recipes in that category
4. IF a home screen section contains no entries, THEN THE UI SHALL display that section with a placeholder message indicating that no items are available yet
5. THE UI SHALL load the home screen content within 500 milliseconds of app launch for collections of up to 5000 recipes
6. WHEN the user taps a recipe in any home screen section, THE App SHALL navigate to that recipe's detail view

### Requirement 21: Benutzeroberfläche

**User Story:** Als Nutzer möchte ich eine moderne, übersichtliche und intuitive Oberfläche, damit ich die App gerne und effizient nutze.

#### Acceptance Criteria

1. THE UI SHALL follow Material Design guidelines for a consistent, modern appearance
2. THE UI SHALL position primary navigation and frequently used action elements within the lower two-thirds of the screen to enable one-handed smartphone operation
3. THE UI SHALL support both light and dark themes
4. THE UI SHALL provide accessible touch targets with a minimum size of 48x48 density-independent pixels
5. THE UI SHALL support dynamic font scaling up to 200% of the system default font size without content truncation or layout overlap
6. THE UI SHALL operate in portrait orientation as the primary layout mode

### Requirement 22: Performance

**User Story:** Als Nutzer möchte ich, dass die App schnell und flüssig läuft, damit ich sie effizient beim Kochen nutzen kann.

#### Acceptance Criteria

1. THE App SHALL render the home screen in a fully interactive state (all UI elements visible and responsive to touch input) within 2 seconds of cold start, measured from app process creation to first user-interactive frame
2. THE Search_Engine SHALL return results from locally stored data within 300 milliseconds for up to 5000 stored recipes, measured from query submission to first result displayed, regardless of whether the result set is empty or contains matches
3. WHILE the user scrolls through a recipe list containing at least 5000 entries, THE UI SHALL maintain a frame rate of at least 60 frames per second with no individual frame taking longer than 20 milliseconds to render
4. THE App SHALL complete search and filter operations on up to 10000 locally stored recipes within 500 milliseconds, measured from user action to results displayed
5. IF a search or filter operation exceeds 500 milliseconds, THEN THE App SHALL display a loading indicator within 100 milliseconds of the operation start to inform the user that processing is in progress

### Requirement 23: Rezeptparser und Pretty-Printer

**User Story:** Als Nutzer möchte ich, dass Rezepte aus verschiedenen Textformaten korrekt geparst und formatiert ausgegeben werden können, damit Import und Export verlustfrei funktionieren.

#### Acceptance Criteria

1. WHEN structured recipe data is provided in JSON format with a size of at most 5 MB, THE Import_Engine SHALL parse it into an internal Recipe object preserving all defined fields including title, ingredients, steps, servings, preparation time, and metadata with their original data types and values
2. IF the provided JSON input is malformed or does not conform to the recipe schema, THEN THE Import_Engine SHALL reject the input and return an error indication specifying the nature of the validation failure without partial data import
3. THE Export_Engine SHALL format internal Recipe objects into valid JSON that conforms to the recipe schema, using UTF-8 encoding
4. THE round-trip property for JSON SHALL hold: for any valid Recipe object R, parsing the JSON export of R SHALL produce a Recipe object structurally equal to R, meaning all field names, values, data types, and collection ordering are identical
5. WHEN structured recipe data is provided in Markdown format with a size of at most 5 MB, THE Import_Engine SHALL parse it into an internal Recipe object by interpreting headings as section delimiters, bullet lists as ingredients, and ordered lists as preparation steps
6. THE Export_Engine SHALL format internal Recipe objects into valid CommonMark-compliant Markdown using UTF-8 encoding
7. THE round-trip property for Markdown SHALL hold: for any valid Recipe object R, parsing the Markdown export of R SHALL produce a Recipe object semantically equal to R, meaning all field values are preserved though formatting whitespace may differ
8. IF the provided Markdown input cannot be parsed into a complete Recipe object due to missing required sections, THEN THE Import_Engine SHALL reject the input and return an error indication specifying which required sections are absent
