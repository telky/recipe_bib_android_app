# Implementation Plan: Meine Rezeptbibliothek

## Overview

This plan implements a fully offline-first Android recipe management app using Kotlin, Jetpack Compose, Room with FTS4, Hilt DI, and Clean Architecture (MVVM). Implementation proceeds from foundational layers (domain models, database) through business logic (use cases, repositories) to UI, with property-based tests validating correctness properties throughout.

## Tasks

- [x] 1. Project setup and core domain models
  - [x] 1.1 Set up Gradle project with all dependencies
    - Configure Kotlin DSL build scripts with dependencies: Jetpack Compose (BOM), Room + KSP, Hilt, kotlinx.serialization, Coil, Compose Navigation, JUnit5, Kotest property testing
    - Set up module structure and Hilt application class
    - _Requirements: 17.1, 17.2, 21.1_

  - [x] 1.2 Define core domain models and enums
    - Create `Recipe`, `Ingredient`, `NutritionValues`, `Note`, `Difficulty` data classes with kotlinx.serialization annotations
    - Create `RecipeSummary` for list views, `RecipeFilter` sealed class, `ExportFormat` enum
    - Define `ImportResult`, `ExportResult`, `RecognitionResult`, `TransferResult` sealed classes
    - _Requirements: 1.1, 10.1, 7.1_

  - [x] 1.3 Define domain interfaces and contracts
    - Create `RecipeRepository`, `SearchEngine`, `FilterEngine`, `ImportEngine`, `ExportEngine`, `RecognitionEngine`, `ShoppingListManager`, `ShoppingListTransfer` interfaces
    - Create `AIService` interface with all 8 operation signatures and `NoOpAIService` implementation
    - _Requirements: 16.1, 16.2, 14.5_

- [x] 2. Database layer (Room + FTS4)
  - [x] 2.1 Create Room entities and type converters
    - Implement `RecipeEntity`, `IngredientEntity`, `StepEntity`, `CategoryEntity`, `TagEntity`, `RecipeCategoryEntity`, `RecipeTagEntity`, `NoteEntity`, `RecipeImageEntity`, `ShoppingItemEntity`, `CookingRecordEntity`
    - Create type converters for Instant/Long, enum/String conversions
    - _Requirements: 17.1, 17.4_

  - [x] 2.2 Create Room DAOs
    - Implement `RecipeDao` with CRUD, archive, favorite, duplicate, and cooked marking operations
    - Implement `IngredientDao`, `StepDao`, `CategoryDao`, `TagDao`, `NoteDao`, `RecipeImageDao`, `ShoppingItemDao`, `CookingRecordDao`
    - Use `@Transaction` for compound operations
    - _Requirements: 1.1, 1.2, 1.3, 1.4, 1.5, 1.6, 15.1, 15.2_

  - [x] 2.3 Create FTS4 entity and SearchDao
    - Implement `RecipeFtsEntity` with FTS4 annotation linked to `RecipeEntity`
    - Implement `SearchDao` with relevance-ranked queries (title > ingredients > description)
    - Add FTS index rebuild trigger
    - _Requirements: 6.1, 6.4, 6.5_

  - [x] 2.4 Create Room database class with migrations
    - Define `AppDatabase` with all entities and DAOs
    - Add database callback for prepopulating predefined categories
    - Set up migration strategy
    - _Requirements: 4.1, 17.1, 17.4_

  - [x] 2.5 Create entity-to-domain mappers
    - Implement bidirectional mappers between domain models and Room entities
    - Handle null fields, timestamps (epoch millis ↔ Instant), enum conversions
    - _Requirements: 17.1_

- [x] 3. Repository implementations
  - [x] 3.1 Implement RecipeRepository
    - Implement all `RecipeRepository` interface methods using Room DAOs with transactions
    - Include insert (with ingredients, steps, categories, tags), update, delete, duplicate, archive, favorite, markCooked
    - Return `Flow` for observable queries
    - _Requirements: 1.1, 1.2, 1.3, 1.4, 1.5, 1.6, 15.1, 15.2, 15.3_

  - [x] 3.2 Implement CategoryRepository and TagRepository
    - Implement category CRUD with case-insensitive uniqueness check and predefined category protection
    - Implement tag CRUD with normalized name (lowercase) for case-insensitive uniqueness
    - Implement cascade deletion for custom categories
    - _Requirements: 4.3, 4.4, 4.5, 4.6, 4.7, 5.1, 5.2, 5.6, 5.7_

  - [x] 3.3 Implement ShoppingListRepository
    - Implement add ingredients (with portion scaling), merge logic (same name + same unit = sum amounts), remove, mark purchased, clear
    - Separate entries for same name but different units
    - _Requirements: 13.1, 13.2, 13.3, 13.4, 13.5, 13.6_

  - [x] 3.4 Implement ImageRepository
    - Implement local file storage for recipe images (JPEG/PNG, max 10 MB)
    - Handle title image assignment, image deletion, storage error detection
    - _Requirements: 11.1, 11.2, 11.3, 11.4, 11.5_

- [x] 4. Checkpoint - Core data layer verification
  - Ensure all tests pass, ask the user if questions arise.

- [x] 5. Search, filter, and sort engines
  - [x] 5.1 Implement SearchEngine with FTS4
    - Implement `SearchEngine` interface using `SearchDao` with FTS4 MATCH queries
    - Add query sanitization (escape special FTS characters)
    - Implement relevance ranking: title > ingredients > description
    - Add debounce support for live search (300ms target)
    - _Requirements: 6.1, 6.2, 6.4, 6.5_

  - [x] 5.2 Implement FilterEngine with dynamic query builder
    - Implement all `RecipeFilter` sealed class variants with `@RawQuery` support
    - Build dynamic SQL combining all active filters with AND logic
    - Handle unbounded range filters (min-only or max-only)
    - _Requirements: 7.1, 7.2, 7.3, 7.4, 7.5_

  - [x] 5.3 Implement sort logic
    - Implement all sort criteria: title, newest/oldest added, cooking time, protein, calories, rating, frequency cooked
    - Handle null values (place at end regardless of direction)
    - Implement sort direction reversal
    - Default sort: newest added descending
    - _Requirements: 8.1, 8.2, 8.3, 8.4, 8.5, 8.6_

  - [x] 5.4 Write property tests for search, filter, and sort
    - **Property 8: Search Result Correctness** — every result contains query as case-insensitive substring
    - **Property 9: Search Result Relevance Ordering** — title matches before ingredient matches before description matches
    - **Property 10: Filter AND Composition** — all results satisfy all filter predicates
    - **Property 11: Sort Correctness and Stability** — ordered by criterion, nulls at end, direction reversal works
    - **Validates: Requirements 6.1, 6.5, 7.1, 7.2, 7.4, 8.1, 8.3, 8.5, 8.6**

- [x] 6. Recipe management use cases and validation
  - [x] 6.1 Implement recipe CRUD use cases
    - Create `CreateRecipeUseCase` with validation (title required 1-100 chars, at least 1 ingredient)
    - Create `UpdateRecipeUseCase`, `DeleteRecipeUseCase`, `DuplicateRecipeUseCase`
    - Create `ArchiveRecipeUseCase`, `ToggleFavoriteUseCase`, `MarkCookedUseCase`
    - _Requirements: 1.1, 1.2, 1.3, 1.4, 1.5, 1.6, 1.7, 1.8, 15.1, 15.2, 15.3_

  - [x] 6.2 Implement portion scaling logic
    - Implement formula: `round(original_amount × new_portions / original_portions, 2)`
    - Validate portion count (1–99)
    - _Requirements: 10.2, 10.3, 10.5_

  - [x] 6.3 Implement note management use cases
    - Create `AddNoteUseCase`, `EditNoteUseCase`, `DeleteNoteUseCase`
    - Validate: reject whitespace-only, max 5000 chars, max 50 notes per recipe
    - _Requirements: 12.1, 12.2, 12.3, 12.4, 12.5, 12.6_

  - [x] 6.4 Write property tests for recipe management
    - **Property 3: Recipe Creation Persistence** — valid recipe with title + ingredient → persisted and retrievable
    - **Property 4: Recipe Validation Rejects Invalid Input** — missing title or empty ingredients → rejected, store unchanged
    - **Property 5: Duplicate Independence** — copy is deep, modifying copy doesn't change original
    - **Property 6: Archive Exclusion** — archived recipes excluded from default views, present in archive view
    - **Property 7: Portion Scaling Calculation** — formula correctness for all valid amounts and portions
    - **Property 18: Cooked Counter Monotonic Increment** — N + K after K markings
    - **Validates: Requirements 1.1, 1.4, 1.5, 1.7, 10.2, 14.1, 15.2, 15.3**

- [x] 7. Checkpoint - Business logic verification
  - Ensure all tests pass, ask the user if questions arise.

- [x] 8. Import and recognition engines
  - [x] 8.1 Implement RecognitionEngine
    - Parse unstructured text to extract: title, description, ingredients (name/amount/unit), steps, servings, prep/cook time, difficulty, nutrition
    - Handle German locale: fractions ("1/2"), units ("EL", "TL", "ml", "g", "kg", "Stück", "Prise")
    - Reject input with fewer than 3 recognizable words
    - Suggest categories and tags based on detected content
    - _Requirements: 3.1, 3.2, 3.3, 3.4, 3.5, 3.6, 3.7, 3.8, 3.9, 3.10, 3.11, 3.12_

  - [x] 8.2 Implement ImportEngine for text, clipboard, and share intents
    - Implement `importFromText`, `importFromClipboard`, `importFromShareIntent`
    - Invoke RecognitionEngine for structuring
    - Validate result: must have title + at least ingredients or instructions
    - Reject invalid imports without creating partial entries
    - _Requirements: 2.1, 2.4, 2.5, 2.7, 2.8, 2.10_

  - [x] 8.3 Implement ImportEngine for JSON and Markdown files
    - Implement `importFromJson` with schema validation (kotlinx.serialization)
    - Implement `importFromMarkdown` parsing headings, bullet lists, ordered lists
    - Enforce 20 MB file size limit
    - _Requirements: 19.1, 19.2, 19.5, 19.6, 23.1, 23.2, 23.5, 23.8_

  - [x] 8.4 Implement ImportEngine for URL and PDF
    - Implement `importFromUrl` with 30-second timeout and connection error handling
    - Implement `importFromPdf` using Android PDF library for text extraction
    - Invoke RecognitionEngine on extracted content
    - _Requirements: 2.2, 2.3, 2.9, 19.3, 19.4_

  - [x] 8.5 Write property tests for import and recognition
    - **Property 19: Invalid Import Rejection Completeness** — malformed JSON, non-conforming data → rejected entirely, no partial entries
    - **Property 20: Tag and Note Input Validation** — whitespace-only or overlength → rejected, state unchanged
    - **Property 21: German Locale Unit Normalization** — fractions and German units → standard structured format
    - **Validates: Requirements 2.8, 3.11, 5.5, 12.4, 12.6, 19.5, 23.2, 23.8**

- [x] 9. Export engine
  - [x] 9.1 Implement JSON and Markdown export
    - Implement `exportToJson` with full field serialization (kotlinx.serialization), UTF-8 encoding
    - Implement `exportToMarkdown` with CommonMark-compliant format (German section headers)
    - Ensure round-trip fidelity: export → import = identity
    - _Requirements: 18.2, 18.4, 23.3, 23.4, 23.6, 23.7_

  - [x] 9.2 Implement PDF and plain text export
    - Implement `exportToPdf` with labeled sections (title, ingredients, steps, servings, image)
    - Implement `exportToText` with readable plain text format
    - _Requirements: 18.1, 18.3_

  - [x] 9.3 Implement batch export
    - Support batch export of up to 50 recipes
    - Produce combined JSON array, multi-page PDF, concatenated Markdown, or ZIP archive
    - Handle storage/permission errors gracefully
    - _Requirements: 18.5, 18.6_

  - [x] 9.4 Write property tests for export round-trip
    - **Property 1: JSON Round-Trip Fidelity** — export → import = structurally equal Recipe
    - **Property 2: Markdown Round-Trip Semantic Equivalence** — export → import = semantically equal Recipe
    - **Validates: Requirements 18.2, 18.4, 19.1, 19.2, 23.1, 23.3, 23.4, 23.5, 23.6, 23.7**

- [x] 10. Checkpoint - Import/Export verification
  - Ensure all tests pass, ask the user if questions arise.

- [x] 11. Shopping list and Bring! integration
  - [x] 11.1 Implement ShoppingListManager
    - Add recipe ingredients with portion-scaled amounts
    - Merge same-name + same-unit entries (sum amounts)
    - Keep separate entries for same-name but different-unit
    - Mark purchased, clear list, ordering (purchased after unpurchased)
    - _Requirements: 13.1, 13.2, 13.3, 13.4, 13.5, 13.6_

  - [x] 11.2 Implement ShoppingListTransfer interface and Bring! integration
    - Implement `BringTransferImpl` with intent-based transfer and availability check
    - Implement `ShareFallbackTransfer` for when Bring! is not installed
    - Transfer amounts scaled by portion ratio
    - _Requirements: 14.1, 14.2, 14.3, 14.4, 14.5, 14.6_

  - [x] 11.3 Write property tests for shopping list
    - **Property 12: Shopping List Ingredient Merging** — same name+unit → summed; different unit → separate
    - **Property 13: Shopping List Purchased Ordering** — all purchased items after all unpurchased items
    - **Validates: Requirements 13.2, 13.4, 13.5**

- [x] 12. Category and tag management
  - [x] 12.1 Implement category use cases
    - Create/delete custom categories with case-insensitive uniqueness validation
    - Protect predefined categories from deletion
    - Cascade delete: remove category associations from all recipes
    - Max 50 custom categories, name 1-30 chars
    - _Requirements: 4.1, 4.2, 4.3, 4.4, 4.5, 4.6, 4.7_

  - [x] 12.2 Implement tag use cases with autocomplete
    - Create/remove tags with case-insensitive uniqueness (normalized lowercase name)
    - Implement autocomplete: case-insensitive substring match, max 10 results
    - Validate: reject whitespace-only or >50 chars
    - Support at least 20 tags per recipe
    - _Requirements: 5.1, 5.2, 5.3, 5.4, 5.5, 5.6, 5.7_

  - [x] 12.3 Write property tests for categories and tags
    - **Property 14: Category Case-Insensitive Uniqueness** — duplicate name (case-insensitive) → rejected
    - **Property 15: Category Deletion Cascade** — deleting category removes association from all recipes
    - **Property 16: Tag Case-Insensitive Uniqueness** — same name different casing → same tag
    - **Property 17: Tag Autocomplete Correctness** — results contain prefix as substring, max 10 results
    - **Validates: Requirements 4.4, 4.6, 5.4, 5.6**

- [x] 13. Dependency injection setup
  - [x] 13.1 Configure Hilt modules
    - Create `DatabaseModule` providing Room database, all DAOs
    - Create `RepositoryModule` binding repository interfaces to implementations
    - Create `UseCaseModule` providing use case instances
    - Create `IntegrationModule` providing `ShoppingListTransfer`, `AIService` bindings
    - _Requirements: 16.1, 16.2, 17.1_

- [x] 14. Checkpoint - Domain and data layer complete
  - Ensure all tests pass, ask the user if questions arise.

- [x] 15. ViewModels
  - [x] 15.1 Implement HomeViewModel
    - Expose StateFlow for home screen sections: categories, favorites (10), recently added (10), recently cooked (10), recommended (5 random from most-cooked categories)
    - Handle empty sections with placeholder state
    - _Requirements: 20.1, 20.4, 20.5_

  - [x] 15.2 Implement RecipeViewModel
    - Manage recipe detail state, portion scaling UI, mark cooked, favorite toggle
    - Handle screen wake lock state (max 2 hours)
    - Expose note management operations
    - _Requirements: 9.1, 9.2, 9.3, 10.2, 10.3, 10.4, 10.5, 12.1, 12.2, 12.3, 15.1, 15.4_

  - [x] 15.3 Implement SearchViewModel and FilterViewModel
    - Handle live search with debounce (300ms), query state, empty results state
    - Manage active filters as StateFlow, combine with AND logic
    - Handle sort selection and direction
    - _Requirements: 6.1, 6.2, 6.3, 6.6, 6.7, 7.1, 7.2, 7.3, 7.5, 8.1, 8.2, 8.3, 8.4_

  - [x] 15.4 Implement ImportViewModel and ExportViewModel
    - Manage import flow: source selection → processing → review → save
    - Manage export flow: format selection → generation → share/save
    - Handle error states for import failures and export failures
    - _Requirements: 2.1, 2.2, 2.8, 2.9, 2.10, 18.1, 18.5, 18.6_

  - [x] 15.5 Implement ShoppingListViewModel
    - Expose shopping list state with purchased ordering
    - Handle add from recipe, remove, mark purchased, clear, transfer to Bring!
    - _Requirements: 13.1, 13.4, 13.6, 14.1, 14.2, 14.4_

- [x] 16. UI Theme and common components
  - [x] 16.1 Set up Material Design 3 theme and common composables
    - Create light and dark theme definitions with Material3 color schemes
    - Create reusable components: RecipeCard, IngredientRow, NutritionBadge, EmptyState, ErrorSnackbar
    - Ensure 48x48dp minimum touch targets, dynamic font scaling support
    - _Requirements: 21.1, 21.2, 21.3, 21.4, 21.5, 21.6_

- [x] 17. UI Screens - Home and Navigation
  - [x] 17.1 Implement navigation graph and bottom navigation
    - Set up Compose Navigation with routes: Home, Search, ShoppingList, Settings
    - Position navigation in lower third for one-handed use
    - _Requirements: 20.2, 20.3, 21.2_

  - [x] 17.2 Implement HomeScreen composable
    - Display sections: search field, category overview, favorites (10), recently added (10), recently cooked (10), recommended (5)
    - Handle empty sections with placeholder messages
    - Navigate to detail view on recipe tap, search view on search field tap
    - _Requirements: 20.1, 20.2, 20.3, 20.4, 20.6_

- [x] 18. UI Screens - Recipe detail and editing
  - [x] 18.1 Implement RecipeDetailScreen
    - Display all fields in specified order: title, image, description, ingredients, portions, steps, nutrition, categories, tags, notes, source
    - Hide null/empty fields without layout gaps
    - Display placeholder for missing images (Coil)
    - Enable screen wake lock (max 2 hours)
    - Show last cooked date and cooked count
    - _Requirements: 9.1, 9.2, 9.3, 9.4, 15.4_

  - [x] 18.2 Implement portion scaling UI
    - Portion count input with +/- controls (1-99 range)
    - Display original and recalculated amounts side by side
    - Validate input, show error for invalid values
    - _Requirements: 10.2, 10.3, 10.4, 10.5_

  - [x] 18.3 Implement RecipeEditScreen
    - Form for creating and editing recipes with validation (title required, ≥1 ingredient)
    - Category multi-select, tag input with autocomplete
    - Image picker (camera/gallery) with title image designation
    - Note management (add/edit/delete with validation)
    - Retain form data on validation failure
    - _Requirements: 1.1, 1.2, 1.7, 4.2, 5.1, 5.4, 11.1, 11.5, 12.1, 12.4, 12.6_

- [x] 19. UI Screens - Search, filter, and sort
  - [x] 19.1 Implement SearchScreen
    - Search field with live results (debounced 300ms)
    - Display results with relevance ordering
    - Empty state message when no results
    - Clear behavior when <2 characters
    - _Requirements: 6.1, 6.2, 6.3, 6.5, 6.6_

  - [x] 19.2 Implement filter and sort UI
    - Filter panel with all supported criteria (categories, tags, nutrition ranges, time ranges, difficulty, favorites, date ranges)
    - Sort selector with all criteria and direction toggle
    - Show active filter count, empty state when no matches
    - _Requirements: 7.1, 7.3, 7.4, 7.5, 8.1, 8.2, 8.3_

- [x] 20. UI Screens - Import and Export
  - [x] 20.1 Implement ImportScreen
    - Source selection: text, URL, PDF, clipboard, JSON file, Markdown file
    - Processing state with progress indicator
    - Review screen showing structured recipe before save
    - Error display for failed imports with specific cause
    - _Requirements: 2.1, 2.2, 2.3, 2.4, 2.8, 2.9, 2.10, 19.1, 19.5, 19.6_

  - [x] 20.2 Implement ExportScreen
    - Format selection (JSON, PDF, Markdown, plain text)
    - Single and batch export (up to 50 recipes)
    - System share sheet integration or save-to-location
    - Error handling for export failures
    - _Requirements: 18.1, 18.2, 18.3, 18.4, 18.5, 18.6_

- [x] 21. UI Screens - Shopping list
  - [x] 21.1 Implement ShoppingListScreen
    - Display items with name, amount, unit
    - Purchased items with strikethrough below unpurchased items
    - Add from recipe, remove individual items, clear all
    - "An Bring! senden" button with ingredient selection dialog
    - Fallback to Android share when Bring! unavailable
    - _Requirements: 13.1, 13.3, 13.4, 13.6, 14.1, 14.2, 14.3, 14.4, 14.6_

- [x] 22. Checkpoint - UI layer complete
  - Ensure all tests pass, ask the user if questions arise.

- [x] 23. AI interface wiring and share intent receiver
  - [x] 23.1 Implement AIServiceWrapper with timeout fallback
    - Wrap AI service calls with 10-second timeout
    - Fall back to NoOpAIService on timeout or error
    - Wire into RecognitionEngine pipeline
    - _Requirements: 16.3, 16.4_

  - [x] 23.2 Implement Android share intent receiver
    - Register intent filter for text/plain, text/html, application/pdf
    - Route shared content to ImportEngine
    - Handle AI-generated content from share
    - _Requirements: 2.5, 2.6_

- [x] 24. Kotest custom generators and remaining property tests
  - [x] 24.1 Create Kotest custom generators
    - Implement `recipeArb`, `ingredientArb`, `nutritionArb`, `noteArb`, `instantArb` arbitrary generators
    - Create generators for invalid inputs: empty titles, empty ingredient lists, whitespace-only strings, overlength strings
    - Create generators for German-format measurements
    - _Requirements: All properties_

  - [x] 24.2 Write remaining property tests
    - **Property 3: Recipe Creation Persistence** (if not covered in 6.4)
    - **Property 4: Recipe Validation Rejects Invalid Input** (if not covered in 6.4)
    - **Property 5: Duplicate Independence** (if not covered in 6.4)
    - **Property 6: Archive Exclusion** (if not covered in 6.4)
    - Ensure all 21 properties have corresponding test files
    - **Validates: All correctness properties from design**

- [x] 25. Integration wiring and final assembly
  - [x] 25.1 Wire all layers together
    - Verify Hilt graph completeness (all bindings resolve)
    - Connect ViewModels to UI screens via Compose Navigation
    - Register share intent filter in AndroidManifest
    - Configure Coil image loader
    - Set up database pre-population callback for predefined categories
    - _Requirements: 4.1, 17.1, 17.2, 20.1_

  - [x] 25.2 Write integration tests
    - Test Room database operations with actual SQLite
    - Test FTS4 search with sample data
    - Test import/export round-trip end-to-end
    - Test share intent routing
    - _Requirements: 6.4, 17.4, 23.4, 23.7_

- [x] 26. Final checkpoint - Full application verification
  - Ensure all tests pass, ask the user if questions arise.

## Notes

- Tasks marked with `*` are optional and can be skipped for faster MVP
- Each task references specific requirements for traceability
- Checkpoints ensure incremental validation
- Property tests validate universal correctness properties (21 total from design)
- Unit tests validate specific examples and edge cases
- The app uses Kotlin throughout: Jetpack Compose for UI, Room + FTS4 for persistence, Hilt for DI, kotlinx.serialization for JSON, Kotest for property-based testing
- All 21 correctness properties from the design document are covered across tasks 5.4, 6.4, 8.5, 9.4, 11.3, 12.3, and 24.2

## Task Dependency Graph

```json
{
  "waves": [
    { "id": 0, "tasks": ["1.1"] },
    { "id": 1, "tasks": ["1.2", "1.3"] },
    { "id": 2, "tasks": ["2.1", "2.2", "2.3", "2.4", "2.5"] },
    { "id": 3, "tasks": ["3.1", "3.2", "3.3", "3.4", "13.1"] },
    { "id": 4, "tasks": ["5.1", "5.2", "5.3", "6.1", "6.2", "6.3"] },
    { "id": 5, "tasks": ["5.4", "6.4", "8.1"] },
    { "id": 6, "tasks": ["8.2", "8.3", "8.4", "9.1", "9.2"] },
    { "id": 7, "tasks": ["8.5", "9.3", "11.1", "11.2", "12.1", "12.2"] },
    { "id": 8, "tasks": ["9.4", "11.3", "12.3"] },
    { "id": 9, "tasks": ["15.1", "15.2", "15.3", "15.4", "15.5", "24.1"] },
    { "id": 10, "tasks": ["16.1", "23.1", "23.2"] },
    { "id": 11, "tasks": ["17.1", "17.2"] },
    { "id": 12, "tasks": ["18.1", "18.2", "18.3", "19.1", "19.2"] },
    { "id": 13, "tasks": ["20.1", "20.2", "21.1"] },
    { "id": 14, "tasks": ["24.2", "25.1"] },
    { "id": 15, "tasks": ["25.2"] }
  ]
}
```
