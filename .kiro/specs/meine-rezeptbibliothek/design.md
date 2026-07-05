# Design Document: Meine Rezeptbibliothek

## Overview

"Meine Rezeptbibliothek" is an Android-native recipe management app built with Kotlin, Jetpack Compose, and Room database for fully offline-first operation. The app targets fitness-oriented users managing personal recipe collections with strong import/export capabilities, intelligent search, and modular architecture for future AI integration.

### Key Design Decisions

1. **Kotlin + Jetpack Compose**: Modern declarative UI with Material Design 3 for consistent, accessible UX
2. **Room + SQLite FTS4**: Local-first persistence with full-text search capable of sub-300ms queries on 10,000+ recipes
3. **Clean Architecture (MVVM)**: Domain-driven layers enabling testability and future AI module integration
4. **kotlinx.serialization**: Type-safe JSON serialization with guaranteed round-trip fidelity
5. **Kotest Property Testing**: Property-based testing framework for Kotlin with built-in generators
6. **Modular Interface Pattern**: Abstract AI interface with no-op fallbacks, enabling plug-in AI services without core changes

### Technology Stack

| Layer | Technology |
|-------|-----------|
| UI | Jetpack Compose + Material Design 3 |
| Navigation | Compose Navigation |
| Architecture | MVVM + Clean Architecture |
| DI | Hilt |
| Database | Room + SQLite FTS4 |
| Serialization | kotlinx.serialization |
| PDF | iText / Android PDF libraries |
| Image Loading | Coil |
| Testing | JUnit5 + Kotest (property-based) |
| Build | Gradle (Kotlin DSL) |

## Architecture

### High-Level Architecture

```mermaid
graph TB
    subgraph UI["UI Layer (Jetpack Compose)"]
        HomeScreen
        RecipeDetailScreen
        SearchScreen
        ImportScreen
        ExportScreen
        ShoppingListScreen
        SettingsScreen
    end

    subgraph VM["ViewModel Layer"]
        HomeVM[HomeViewModel]
        RecipeVM[RecipeViewModel]
        SearchVM[SearchViewModel]
        ImportVM[ImportViewModel]
        ExportVM[ExportViewModel]
        ShoppingVM[ShoppingListViewModel]
    end

    subgraph Domain["Domain Layer"]
        RecipeManager
        ImportEngine
        ExportEngine
        RecognitionEngine
        SearchEngine
        FilterEngine
        ShoppingListManager
        BringIntegration
        AIInterface
    end

    subgraph Data["Data Layer"]
        RecipeRepo[RecipeRepository]
        CategoryRepo[CategoryRepository]
        TagRepo[TagRepository]
        ShoppingRepo[ShoppingListRepository]
        RoomDB[(Room Database)]
        FTS[(FTS4 Index)]
        ImageStore[Image Storage]
    end

    UI --> VM
    VM --> Domain
    Domain --> Data
    Data --> RoomDB
    Data --> FTS
    Data --> ImageStore
```

### Layer Responsibilities

**UI Layer**: Composable screens and components implementing Material Design 3. Stateless UI driven by ViewModel state flows. Handles user input events and delegates to ViewModels.

**ViewModel Layer**: Holds UI state as `StateFlow`, transforms domain results into UI models, handles lifecycle-aware coroutine scopes.

**Domain Layer**: Pure business logic. Use cases orchestrate repository calls and enforce business rules. No Android framework dependencies.

**Data Layer**: Room DAOs, repository implementations, file I/O for images and exports. Manages FTS index synchronization.

### Modular Structure

```
app/
├── ui/                    # Compose screens, components, theme
│   ├── home/
│   ├── recipe/
│   ├── search/
│   ├── import_export/
│   ├── shopping/
│   └── theme/
├── viewmodel/             # ViewModels
├── domain/                # Use cases, domain models, interfaces
│   ├── model/
│   ├── usecase/
│   └── ai/               # AI interface contract
├── data/                  # Repositories, DAOs, mappers
│   ├── local/
│   ├── repository/
│   └── mapper/
├── import/                # Import engines (text, URL, PDF, clipboard)
├── export/                # Export engines (JSON, PDF, Markdown, Text)
├── recognition/           # Content recognition and structuring
├── integration/           # External app integrations (Bring!, share)
└── di/                    # Hilt modules
```

## Components and Interfaces

### Core Domain Interfaces

```kotlin
// Recipe Management
interface RecipeRepository {
    suspend fun insert(recipe: Recipe): Long
    suspend fun update(recipe: Recipe)
    suspend fun delete(recipeId: Long)
    suspend fun getById(recipeId: Long): Recipe?
    fun observeAll(): Flow<List<RecipeSummary>>
    fun observeByCategory(categoryId: Long): Flow<List<RecipeSummary>>
    fun observeFavorites(): Flow<List<RecipeSummary>>
    fun observeArchived(): Flow<List<RecipeSummary>>
    suspend fun duplicate(recipeId: Long): Long
    suspend fun setArchived(recipeId: Long, archived: Boolean)
    suspend fun setFavorite(recipeId: Long, favorite: Boolean)
    suspend fun markCooked(recipeId: Long, timestamp: Instant)
}

// Search
interface SearchEngine {
    fun search(query: String): Flow<List<RecipeSummary>>
    suspend fun rebuildIndex()
}

// Filter
interface FilterEngine {
    fun applyFilters(filters: Set<RecipeFilter>): Flow<List<RecipeSummary>>
}

// Import
interface ImportEngine {
    suspend fun importFromText(content: String): ImportResult
    suspend fun importFromUrl(url: String): ImportResult
    suspend fun importFromPdf(uri: Uri): ImportResult
    suspend fun importFromClipboard(): ImportResult
    suspend fun importFromShareIntent(intent: Intent): ImportResult
    suspend fun importFromJson(content: String): ImportResult
    suspend fun importFromMarkdown(content: String): ImportResult
}

// Export
interface ExportEngine {
    suspend fun exportToJson(recipe: Recipe): String
    suspend fun exportToPdf(recipe: Recipe): ByteArray
    suspend fun exportToMarkdown(recipe: Recipe): String
    suspend fun exportToText(recipe: Recipe): String
    suspend fun batchExport(recipes: List<Recipe>, format: ExportFormat): ExportResult
}

// Recognition
interface RecognitionEngine {
    suspend fun recognize(rawContent: String): RecognitionResult
}

// Shopping List
interface ShoppingListManager {
    fun observeShoppingList(): Flow<List<ShoppingItem>>
    suspend fun addRecipeIngredients(recipeId: Long, portionCount: Int)
    suspend fun removeItem(itemId: Long)
    suspend fun markPurchased(itemId: Long, purchased: Boolean)
    suspend fun clearList()
}

// Shopping List Transfer (modular for Bring! and future integrations)
interface ShoppingListTransfer {
    suspend fun transfer(items: List<TransferItem>): TransferResult
    fun isAvailable(): Boolean
}

// AI Interface Contract
interface AIService {
    suspend fun structureRecipe(rawContent: String): RecognitionResult?
    suspend fun suggestCategories(recipe: Recipe): List<String>
    suspend fun suggestTags(recipe: Recipe): List<String>
    suspend fun detectIngredients(text: String): List<Ingredient>
    suspend fun estimateNutrition(ingredients: List<Ingredient>): NutritionValues?
    suspend fun suggestImprovements(recipe: Recipe): List<String>
    suspend fun suggestAlternatives(ingredient: Ingredient): List<Ingredient>
    suspend fun adjustPortion(recipe: Recipe, newPortions: Int): Recipe
}
```

### AI Interface Design

The AI interface uses a no-op fallback pattern. Each operation is independently implementable:

```kotlin
class NoOpAIService : AIService {
    override suspend fun structureRecipe(rawContent: String) = null
    override suspend fun suggestCategories(recipe: Recipe) = emptyList<String>()
    override suspend fun suggestTags(recipe: Recipe) = emptyList<String>()
    override suspend fun detectIngredients(text: String) = emptyList<Ingredient>()
    override suspend fun estimateNutrition(ingredients: List<Ingredient>) = null
    override suspend fun suggestImprovements(recipe: Recipe) = emptyList<String>()
    override suspend fun suggestAlternatives(ingredient: Ingredient) = emptyList<Ingredient>()
    override suspend fun adjustPortion(recipe: Recipe, newPortions: Int) = recipe
}

class AIServiceWrapper(
    private val delegate: AIService,
    private val fallback: NoOpAIService = NoOpAIService(),
    private val timeoutMs: Long = 10_000
) : AIService {
    override suspend fun structureRecipe(rawContent: String): RecognitionResult? {
        return withTimeoutOrFallback { delegate.structureRecipe(rawContent) }
            ?: fallback.structureRecipe(rawContent)
    }
    // ... same pattern for all operations
    
    private suspend fun <T> withTimeoutOrFallback(block: suspend () -> T): T? {
        return try {
            withTimeout(timeoutMs) { block() }
        } catch (e: Exception) {
            null
        }
    }
}
```

### Bring! Integration Design

The integration uses the `ShoppingListTransfer` interface, making it replaceable:

```kotlin
class BringTransferImpl(private val context: Context) : ShoppingListTransfer {
    override fun isAvailable(): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage("ch.publisheria.bring")
        return intent != null
    }

    override suspend fun transfer(items: List<TransferItem>): TransferResult {
        if (!isAvailable()) {
            return TransferResult.Unavailable
        }
        // Use Bring! deep link / intent API
        val intent = Intent().apply {
            action = "ch.publisheria.bring.ADD_ITEMS"
            putExtra("items", items.toJsonString())
        }
        return try {
            context.startActivity(intent)
            TransferResult.Success
        } catch (e: Exception) {
            TransferResult.Error(e.message ?: "Transfer failed")
        }
    }
}

class ShareFallbackTransfer(private val context: Context) : ShoppingListTransfer {
    override fun isAvailable() = true
    override suspend fun transfer(items: List<TransferItem>): TransferResult {
        val text = items.joinToString("\n") { "${it.amount} ${it.unit} ${it.name}" }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Einkaufsliste teilen"))
        return TransferResult.Success
    }
}
```

### Search Engine Design

Search uses Room's FTS4 support for sub-300ms queries across 10,000+ recipes:

```kotlin
@Fts4(contentEntity = RecipeEntity::class)
@Entity(tableName = "recipe_fts")
data class RecipeFtsEntity(
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "description") val description: String,
    @ColumnInfo(name = "ingredients_text") val ingredientsText: String,
    @ColumnInfo(name = "categories_text") val categoriesText: String,
    @ColumnInfo(name = "tags_text") val tagsText: String
)

@Dao
interface SearchDao {
    @Query("""
        SELECT r.* FROM recipe r
        JOIN recipe_fts f ON r.id = f.rowid
        WHERE recipe_fts MATCH :query
        ORDER BY 
            CASE WHEN r.title LIKE '%' || :rawQuery || '%' THEN 0 ELSE 1 END,
            CASE WHEN f.ingredients_text LIKE '%' || :rawQuery || '%' THEN 0 ELSE 1 END,
            r.created_at DESC
    """)
    fun search(query: String, rawQuery: String): Flow<List<RecipeEntity>>
}
```

Relevance ranking: title matches > ingredient matches > description matches, implemented via SQL CASE expressions for efficient in-database sorting.

### Filter Engine Design

Filters use dynamic query building with Room's `@RawQuery`:

```kotlin
sealed class RecipeFilter {
    data class ByCategory(val categoryIds: Set<Long>) : RecipeFilter()
    data class ByTags(val tagIds: Set<Long>) : RecipeFilter()
    data class ByCalories(val min: Int?, val max: Int?) : RecipeFilter()
    data class ByProtein(val min: Float?, val max: Float?) : RecipeFilter()
    data class ByFat(val min: Float?, val max: Float?) : RecipeFilter()
    data class ByCarbs(val min: Float?, val max: Float?) : RecipeFilter()
    data class ByCookingTime(val min: Int?, val max: Int?) : RecipeFilter()
    data class ByPrepTime(val min: Int?, val max: Int?) : RecipeFilter()
    data class ByDifficulty(val levels: Set<Difficulty>) : RecipeFilter()
    data class ByFavorites(val favoritesOnly: Boolean) : RecipeFilter()
    data class ByLastCooked(val from: LocalDate?, val to: LocalDate?) : RecipeFilter()
    data class ByDateAdded(val from: LocalDate?, val to: LocalDate?) : RecipeFilter()
}
```

All active filters are combined with AND logic. Dynamic SQL is built at runtime and executed via `SupportSQLiteQuery`.

## Data Models

### Core Domain Models

```kotlin
@Serializable
data class Recipe(
    val id: Long = 0,
    val title: String,
    val description: String? = null,
    val ingredients: List<Ingredient>,
    val steps: List<String>,
    val servings: Int = 1,
    val prepTimeMinutes: Int? = null,
    val cookTimeMinutes: Int? = null,
    val difficulty: Difficulty? = null,
    val nutrition: NutritionValues? = null,
    val categories: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val notes: List<Note> = emptyList(),
    val imageRefs: List<String> = emptyList(),
    val titleImageRef: String? = null,
    val source: String? = null,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val cookedCount: Int = 0,
    val lastCookedAt: Instant? = null,
    val createdAt: Instant,
    val updatedAt: Instant
)

@Serializable
data class Ingredient(
    val name: String,
    val amount: Double? = null,
    val unit: String? = null
)

@Serializable
data class NutritionValues(
    val caloriesKcal: Double? = null,
    val proteinGrams: Double? = null,
    val fatGrams: Double? = null,
    val carbsGrams: Double? = null
)

@Serializable
data class Note(
    val id: Long = 0,
    val content: String,
    val createdAt: Instant
)

@Serializable
enum class Difficulty {
    @SerialName("easy") EASY,
    @SerialName("medium") MEDIUM,
    @SerialName("hard") HARD
}
```

### Database Schema (Room Entities)

```kotlin
@Entity(tableName = "recipe")
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String?,
    val servings: Int,
    val prepTimeMinutes: Int?,
    val cookTimeMinutes: Int?,
    val difficulty: String?,
    val caloriesKcal: Double?,
    val proteinGrams: Double?,
    val fatGrams: Double?,
    val carbsGrams: Double?,
    val titleImageRef: String?,
    val source: String?,
    val isFavorite: Boolean,
    val isArchived: Boolean,
    val cookedCount: Int,
    val lastCookedAt: Long?,  // epoch millis
    val createdAt: Long,      // epoch millis
    val updatedAt: Long       // epoch millis
)

@Entity(tableName = "ingredient", 
    foreignKeys = [ForeignKey(entity = RecipeEntity::class, 
        parentColumns = ["id"], childColumns = ["recipeId"],
        onDelete = ForeignKey.CASCADE)])
data class IngredientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipeId: Long,
    val name: String,
    val amount: Double?,
    val unit: String?,
    val sortOrder: Int
)

@Entity(tableName = "step",
    foreignKeys = [ForeignKey(entity = RecipeEntity::class,
        parentColumns = ["id"], childColumns = ["recipeId"],
        onDelete = ForeignKey.CASCADE)])
data class StepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipeId: Long,
    val content: String,
    val sortOrder: Int
)

@Entity(tableName = "category")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isPredefined: Boolean
)

@Entity(tableName = "tag")
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val normalizedName: String  // lowercase for case-insensitive uniqueness
)

@Entity(tableName = "recipe_category",
    primaryKeys = ["recipeId", "categoryId"])
data class RecipeCategoryEntity(
    val recipeId: Long,
    val categoryId: Long
)

@Entity(tableName = "recipe_tag",
    primaryKeys = ["recipeId", "tagId"])
data class RecipeTagEntity(
    val recipeId: Long,
    val tagId: Long
)

@Entity(tableName = "note",
    foreignKeys = [ForeignKey(entity = RecipeEntity::class,
        parentColumns = ["id"], childColumns = ["recipeId"],
        onDelete = ForeignKey.CASCADE)])
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipeId: Long,
    val content: String,
    val createdAt: Long
)

@Entity(tableName = "recipe_image",
    foreignKeys = [ForeignKey(entity = RecipeEntity::class,
        parentColumns = ["id"], childColumns = ["recipeId"],
        onDelete = ForeignKey.CASCADE)])
data class RecipeImageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipeId: Long,
    val filePath: String,
    val isTitleImage: Boolean,
    val sortOrder: Int
)

@Entity(tableName = "shopping_item")
data class ShoppingItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ingredientName: String,
    val amount: Double,
    val unit: String?,
    val isPurchased: Boolean = false,
    val sourceRecipeId: Long?
)

@Entity(tableName = "cooking_record",
    foreignKeys = [ForeignKey(entity = RecipeEntity::class,
        parentColumns = ["id"], childColumns = ["recipeId"],
        onDelete = ForeignKey.CASCADE)])
data class CookingRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipeId: Long,
    val cookedAt: Long  // epoch millis
)
```

### Import/Export Data Flow

```mermaid
flowchart LR
    subgraph Import
        Text[Text Input]
        URL[URL]
        PDF[PDF File]
        Clip[Clipboard]
        Share[Share Intent]
        JSON_I[JSON File]
        MD_I[Markdown File]
    end

    subgraph Processing
        IE[Import Engine]
        RE[Recognition Engine]
        AI[AI Service - optional]
        Val[Validator]
    end

    subgraph Storage
        DB[(Room DB)]
        FS[File System - Images]
    end

    Text --> IE
    URL --> IE
    PDF --> IE
    Clip --> IE
    Share --> IE
    JSON_I --> IE
    MD_I --> IE

    IE --> RE
    RE --> AI
    AI --> Val
    RE --> Val
    Val --> DB
    Val --> FS
```

### JSON Schema for Import/Export Round-Trip

```json
{
  "$schema": "http://json-schema.org/draft-07/schema#",
  "type": "object",
  "required": ["title", "ingredients"],
  "properties": {
    "title": { "type": "string", "maxLength": 100 },
    "description": { "type": ["string", "null"], "maxLength": 2000 },
    "ingredients": {
      "type": "array",
      "items": {
        "type": "object",
        "required": ["name"],
        "properties": {
          "name": { "type": "string", "maxLength": 100 },
          "amount": { "type": ["number", "null"], "minimum": 0.01, "maximum": 99999.99 },
          "unit": { "type": ["string", "null"] }
        }
      },
      "minItems": 1,
      "maxItems": 100
    },
    "steps": { "type": "array", "items": { "type": "string" }, "maxItems": 100 },
    "servings": { "type": "integer", "minimum": 1, "maximum": 999 },
    "prepTimeMinutes": { "type": ["integer", "null"], "minimum": 0, "maximum": 6000 },
    "cookTimeMinutes": { "type": ["integer", "null"], "minimum": 0, "maximum": 6000 },
    "difficulty": { "type": ["string", "null"], "enum": ["easy", "medium", "hard", null] },
    "nutrition": {
      "type": ["object", "null"],
      "properties": {
        "caloriesKcal": { "type": ["number", "null"] },
        "proteinGrams": { "type": ["number", "null"] },
        "fatGrams": { "type": ["number", "null"] },
        "carbsGrams": { "type": ["number", "null"] }
      }
    },
    "categories": { "type": "array", "items": { "type": "string" } },
    "tags": { "type": "array", "items": { "type": "string" } },
    "notes": {
      "type": "array",
      "items": {
        "type": "object",
        "required": ["content", "createdAt"],
        "properties": {
          "content": { "type": "string", "maxLength": 5000 },
          "createdAt": { "type": "string", "format": "date-time" }
        }
      }
    },
    "imageRefs": { "type": "array", "items": { "type": "string" } },
    "titleImageRef": { "type": ["string", "null"] },
    "source": { "type": ["string", "null"] },
    "isFavorite": { "type": "boolean" },
    "cookedCount": { "type": "integer", "minimum": 0 },
    "lastCookedAt": { "type": ["string", "null"], "format": "date-time" },
    "createdAt": { "type": "string", "format": "date-time" },
    "updatedAt": { "type": "string", "format": "date-time" }
  }
}
```

### Markdown Export Format

```markdown
# {title}

{description}

## Zutaten ({servings} Portionen)

- {amount} {unit} {name}
- ...

## Zubereitung

1. {step 1}
2. {step 2}
...

## Nährwerte (pro Portion)

- Kalorien: {calories} kcal
- Protein: {protein} g
- Fett: {fat} g
- Kohlenhydrate: {carbs} g

## Informationen

- Zubereitungszeit: {prepTime} Min.
- Kochzeit: {cookTime} Min.
- Schwierigkeit: {difficulty}

## Kategorien

{category1}, {category2}

## Tags

{tag1}, {tag2}

## Notizen

### {date}
{note content}
```

## Correctness Properties

*A property is a characteristic or behavior that should hold true across all valid executions of a system — essentially, a formal statement about what the system should do. Properties serve as the bridge between human-readable specifications and machine-verifiable correctness guarantees.*

### Property 1: JSON Round-Trip Fidelity

*For any* valid Recipe object R, exporting R to JSON via the Export_Engine and then parsing that JSON back via the Import_Engine SHALL produce a Recipe object structurally equal to R — all field names, values, data types, and collection ordering are identical.

**Validates: Requirements 18.2, 19.1, 23.1, 23.3, 23.4**

### Property 2: Markdown Round-Trip Semantic Equivalence

*For any* valid Recipe object R, exporting R to Markdown via the Export_Engine and then parsing that Markdown back via the Import_Engine SHALL produce a Recipe object semantically equal to R — all field values are preserved though formatting whitespace may differ.

**Validates: Requirements 18.4, 19.2, 23.5, 23.6, 23.7**

### Property 3: Recipe Creation Persistence

*For any* valid recipe with a non-empty title (1-100 characters) and at least one ingredient, submitting the recipe to the Recipe_Manager SHALL result in the recipe being retrievable from the Data_Store with all submitted field values intact.

**Validates: Requirements 1.1**

### Property 4: Recipe Validation Rejects Invalid Input

*For any* recipe submission missing a title or containing an empty ingredients list, the Recipe_Manager SHALL reject the submission and leave the Data_Store unchanged.

**Validates: Requirements 1.7**

### Property 5: Duplicate Independence

*For any* recipe R, duplicating R SHALL produce a new recipe R' where all data fields of R' equal R (except id and title), and subsequently modifying any field of R' SHALL not change any field of R.

**Validates: Requirements 1.5**

### Property 6: Archive Exclusion

*For any* recipe R, archiving R SHALL cause R to be absent from default recipe list queries and present in archived recipe list queries; un-archiving SHALL reverse this.

**Validates: Requirements 1.4**

### Property 7: Portion Scaling Calculation

*For any* recipe with ingredients having numeric amounts, and for any valid new portion count P (1 ≤ P ≤ 99), each ingredient amount SHALL be recalculated as `round(original_amount × P / original_portions, 2)` and the same formula SHALL apply to Bring! transfer amounts.

**Validates: Requirements 10.2, 14.1**

### Property 8: Search Result Correctness

*For any* search query Q of at least 2 characters and any recipe database, every recipe in the search results SHALL contain Q as a case-insensitive substring in at least one of: title, ingredients, categories, tags, or description.

**Validates: Requirements 6.1**

### Property 9: Search Result Relevance Ordering

*For any* search query Q returning multiple results, results with title matches SHALL appear before results with only ingredient matches, which SHALL appear before results with only description matches.

**Validates: Requirements 6.5**

### Property 10: Filter AND Composition

*For any* set of active filters F1, F2, ..., Fn applied simultaneously, every recipe in the filtered results SHALL satisfy ALL filter predicates, and no recipe satisfying all predicates SHALL be excluded from results.

**Validates: Requirements 7.1, 7.2, 7.4**

### Property 11: Sort Correctness and Stability

*For any* recipe list and any selected sort criterion, the resulting list SHALL be ordered according to that criterion, reversing direction SHALL produce the reverse ordering, recipes with null values for the sort field SHALL appear at the end regardless of direction, and applying/removing a filter SHALL preserve the active sort order on remaining results.

**Validates: Requirements 8.1, 8.3, 8.5, 8.6**

### Property 12: Shopping List Ingredient Merging

*For any* set of ingredients added to the shopping list, ingredients sharing the same name AND same unit SHALL be merged into a single entry with summed amounts, while ingredients sharing the same name but DIFFERENT units SHALL remain as separate entries.

**Validates: Requirements 13.2, 13.5**

### Property 13: Shopping List Purchased Ordering

*For any* shopping list with items marked as purchased and items not yet purchased, ALL purchased items SHALL appear after ALL unpurchased items in the displayed list.

**Validates: Requirements 13.4**

### Property 14: Category Case-Insensitive Uniqueness

*For any* category name N, attempting to create a custom category with a name that matches an existing category name when compared case-insensitively SHALL be rejected.

**Validates: Requirements 4.4**

### Property 15: Category Deletion Cascade

*For any* custom category C assigned to multiple recipes, deleting C SHALL remove the category association from ALL recipes that reference it, without affecting any other category assignments on those recipes.

**Validates: Requirements 4.6**

### Property 16: Tag Case-Insensitive Uniqueness

*For any* tag name T, creating a tag with a name that differs only in letter casing from an existing tag SHALL be treated as the same tag (no duplicate created).

**Validates: Requirements 5.6**

### Property 17: Tag Autocomplete Correctness

*For any* typed prefix P of at least 1 character and any set of existing tags, the autocomplete results SHALL contain only tags whose names include P as a case-insensitive substring, and SHALL return at most 10 results.

**Validates: Requirements 5.4**

### Property 18: Cooked Counter Monotonic Increment

*For any* recipe R with an initial cooked count of N, marking R as cooked K times SHALL result in a cooked count of exactly N + K, regardless of whether markings occur on the same or different days.

**Validates: Requirements 15.2, 15.3**

### Property 19: Invalid Import Rejection Completeness

*For any* malformed JSON, non-conforming data, or content from which no title and at least one of ingredients/instructions can be extracted, the Import_Engine SHALL reject the input entirely without creating any partial recipe entry.

**Validates: Requirements 2.8, 19.5, 23.2, 23.8**

### Property 20: Tag and Note Input Validation

*For any* string composed entirely of whitespace characters or exceeding the maximum length (50 chars for tags, 5000 chars for notes), the system SHALL reject the input and maintain the current state unchanged.

**Validates: Requirements 5.5, 12.4, 12.6**

### Property 21: German Locale Unit Normalization

*For any* ingredient text containing German-format measurements (fractions like "1/2", locale-specific units like "EL", "TL", "ml", "g"), the Recognition_Engine SHALL parse and normalize these values into the standard structured format with numeric amount and standardized unit string.

**Validates: Requirements 3.11**

## Error Handling

### Error Handling Strategy

The app follows a layered error handling approach:

1. **Domain Layer**: Throws typed exceptions or returns `Result<T>` / sealed classes
2. **ViewModel Layer**: Catches exceptions, maps to user-facing error states
3. **UI Layer**: Displays error messages via Snackbar or inline error indicators

### Error Types

```kotlin
sealed class AppError {
    data class ValidationError(val field: String, val message: String) : AppError()
    data class StorageError(val cause: String) : AppError()
    data class ImportError(val source: String, val cause: String) : AppError()
    data class ExportError(val format: String, val cause: String) : AppError()
    data class NetworkError(val url: String, val cause: String) : AppError()
    data class TransferError(val target: String, val cause: String) : AppError()
    data class AITimeoutError(val operation: String) : AppError()
}
```

### Error Scenarios and Responses

| Scenario | Response | Data Impact |
|----------|----------|-------------|
| Recipe validation fails (no title / no ingredient) | Inline error, retain form data | None |
| Storage capacity insufficient | Error dialog with cause | Preserve existing data |
| Import file malformed/invalid | Error with specific cause | No partial data created |
| Import URL unreachable/timeout (30s) | Error indicating connection issue | No recipe created |
| Export fails (storage/permission/internal) | Error indicating cause | Original data unchanged |
| Bring! transfer fails | Error, retain ingredient selection | None |
| Bring! not installed | Offer Android share fallback | None |
| AI service timeout (10s) | Silent fallback to non-AI behavior | No data loss |
| Unexpected app closure | Transactional writes ensure no data loss | All committed data preserved |
| Tag/note whitespace-only or exceeds max length | Inline error with constraints | Input rejected |
| Category name already exists (case-insensitive) | Error indicating duplicate | Creation rejected |
| File exceeds 20 MB (import) / 10 MB (image) | Error indicating size limit | File rejected |

### Transaction Safety

All write operations use Room's `@Transaction` annotation or `withTransaction {}` block to ensure atomicity:

```kotlin
@Transaction
suspend fun insertRecipeWithRelations(
    recipe: RecipeEntity,
    ingredients: List<IngredientEntity>,
    steps: List<StepEntity>,
    categoryIds: List<Long>,
    tagIds: List<Long>
) {
    val recipeId = recipeDao.insert(recipe)
    ingredientDao.insertAll(ingredients.map { it.copy(recipeId = recipeId) })
    stepDao.insertAll(steps.map { it.copy(recipeId = recipeId) })
    recipeCategoryDao.insertAll(categoryIds.map { RecipeCategoryEntity(recipeId, it) })
    recipeTagDao.insertAll(tagIds.map { RecipeTagEntity(recipeId, it) })
}
```

If any step fails, the entire transaction rolls back, preserving data integrity.

## Testing Strategy

### Dual Testing Approach

The testing strategy combines property-based testing for universal correctness guarantees with example-based unit tests for specific scenarios and integration tests for platform interactions.

### Property-Based Testing (Kotest)

**Library**: [Kotest Property Testing](https://kotest.io/docs/proptest/property-based-testing.html)

**Configuration**: Minimum 100 iterations per property test.

**Tag Format**: Each property test is tagged with a comment referencing the design property:
```kotlin
// Feature: meine-rezeptbibliothek, Property 1: JSON round-trip fidelity
```

**Properties to Implement**:

| Property | What It Tests | Generator Strategy |
|----------|--------------|-------------------|
| 1: JSON Round-Trip | Export → Import = identity | Random valid Recipe objects with all field variations |
| 2: Markdown Round-Trip | Export → Import = semantic identity | Random valid Recipe objects |
| 3: Recipe Creation | Valid recipe → persisted correctly | Random valid titles (1-100 chars) + random ingredients |
| 4: Validation Rejection | Invalid recipes rejected | Random recipes with empty title OR empty ingredients |
| 5: Duplicate Independence | Copy is deep and independent | Random recipes, modify copy, verify original unchanged |
| 6: Archive Exclusion | Archived ↔ default view toggle | Random recipes, toggle archive |
| 7: Portion Scaling | Mathematical formula correctness | Random amounts × random portion counts |
| 8: Search Correctness | Results contain query | Random recipe data + random queries |
| 9: Search Relevance | Title > ingredient > description | Recipes with term in specific fields |
| 10: Filter AND | All filters satisfied | Random recipes + random filter sets |
| 11: Sort Correctness | Ordering + null placement + stability | Random recipe lists with nulls |
| 12: Shopping Merge | Same name+unit → sum; different unit → separate | Random ingredient lists with overlaps |
| 13: Purchased Ordering | Purchased after unpurchased | Random purchase statuses |
| 14: Category Uniqueness | Case-insensitive duplicate rejected | Random names with case variations |
| 15: Category Cascade | Delete removes from all recipes | Random recipes sharing category |
| 16: Tag Uniqueness | Case-insensitive same tag | Random tag names |
| 17: Tag Autocomplete | Substring match + max 10 | Random tag DBs + random prefixes |
| 18: Cooked Counter | N + K after K markings | Random initial counts + random K |
| 19: Invalid Import Rejection | No partial data on error | Random malformed inputs |
| 20: Input Validation | Whitespace/overlength rejected | Random invalid strings |
| 21: German Locale Parse | Fractions/units normalized | Random German-format measurements |

### Custom Generators

```kotlin
// Recipe generator for Kotest
val recipeArb: Arb<Recipe> = arbitrary {
    Recipe(
        title = Arb.string(1..100).bind(),
        description = Arb.string(0..2000).orNull().bind(),
        ingredients = Arb.list(ingredientArb, 1..20).bind(),
        steps = Arb.list(Arb.string(1..500), 0..30).bind(),
        servings = Arb.int(1..999).bind(),
        prepTimeMinutes = Arb.int(0..6000).orNull().bind(),
        cookTimeMinutes = Arb.int(0..6000).orNull().bind(),
        difficulty = Arb.enum<Difficulty>().orNull().bind(),
        nutrition = nutritionArb.orNull().bind(),
        categories = Arb.list(Arb.string(1..30), 0..10).bind(),
        tags = Arb.list(Arb.string(1..50), 0..20).bind(),
        notes = Arb.list(noteArb, 0..10).bind(),
        imageRefs = emptyList(),
        titleImageRef = null,
        source = Arb.string(0..200).orNull().bind(),
        isFavorite = Arb.boolean().bind(),
        isArchived = false,
        cookedCount = Arb.int(0..1000).bind(),
        lastCookedAt = instantArb.orNull().bind(),
        createdAt = instantArb.bind(),
        updatedAt = instantArb.bind()
    )
}

val ingredientArb: Arb<Ingredient> = arbitrary {
    Ingredient(
        name = Arb.string(1..100).bind(),
        amount = Arb.double(0.01..99999.99).orNull().bind(),
        unit = Arb.element("g", "kg", "ml", "l", "EL", "TL", "Stück", "Prise", null).bind()
    )
}
```

### Unit Tests (JUnit5)

Example-based tests cover:
- Specific UI interactions (favorite toggle, deletion confirmation cancel)
- Default sort order (newest first)
- Home screen section content
- Image placeholder display
- Predefined category existence
- Individual export format validity (PDF sections, text format)
- Specific error messages and error states

### Integration Tests

- Room database operations with actual SQLite
- FTS4 search performance benchmarks (5000+ recipes, <300ms)
- Import from actual PDF and URL (mocked HTTP)
- Android share intent handling
- Bring! intent construction and fallback
- Wake lock behavior during recipe viewing
- File system image storage and retrieval

### Performance Tests

| Metric | Target | Test Approach |
|--------|--------|---------------|
| Home screen load | < 2s cold start | Instrumented test with 5000 recipes |
| Search latency | < 300ms | Benchmark with FTS4 on 5000 recipes |
| Filter/sort on 10,000 recipes | < 500ms | Benchmark with large dataset |
| Scroll frame rate | 60 fps | UI performance trace |
| Sort reorder | < 200ms | Benchmark on 5000 recipes |
| Portion recalculation | < 500ms | Trivial (pure math) |
| Data persistence | < 2s | Benchmark Room insert/update |

### Test Organization

```
app/src/test/          # Unit + property tests (JVM)
├── domain/
│   ├── property/      # Property-based tests (Kotest)
│   └── unit/          # Example-based unit tests
├── data/
│   └── mapper/        # Data mapper tests
└── export/            # Export format tests

app/src/androidTest/   # Instrumented tests (device)
├── data/              # Room DB integration tests
├── ui/                # Compose UI tests
├── import/            # Import integration tests
└── performance/       # Benchmark tests
```
