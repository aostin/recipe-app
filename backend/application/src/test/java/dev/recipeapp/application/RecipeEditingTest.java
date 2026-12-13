package dev.recipeapp.application;

import dev.recipeapp.domain.Recipe;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static dev.recipeapp.application.RecipeFailure.Code.*;

class RecipeEditingTest {
    private static final Instant NOW = Instant.parse("2026-12-07T12:00:00Z");
    private static Recipe draft() { return Recipe.draft("id", "owner", "retained original", "Soup", List.of(), List.of(), null, NOW); }
    private static Recipe.Content complete(String title) { return new Recipe.Content(title,
        List.of(new Recipe.Ingredient("salt", null, new BigDecimal("1.000"), null, null)), List.of(new Recipe.Step(1, "Mix")), Recipe.Provenance.original()); }

    @Test void draftCanPersistBlankRowsButConfirmationAndSavedRehydrationProtectEveryRow() {
        var partial = new Recipe.Content("", List.of(new Recipe.Ingredient("", " ", null, null, null)), List.of(new Recipe.Step(1, "")), Recipe.Provenance.original());
        assertEquals("DRAFT", draft().edit(partial, false, NOW).lifecycle());
        assertThrows(IllegalArgumentException.class, () -> draft().edit(partial, true, NOW));
        assertThrows(IllegalArgumentException.class, () -> new Recipe("id", "owner", "raw", "Soup", partial.ingredients(), partial.steps(), partial.provenance(), NOW, NOW, 2, 1, Recipe.Lifecycle.SAVED));
        var saved = draft().edit(complete("Soup"), true, NOW);
        assertEquals("SAVED", saved.lifecycle());
        assertThrows(IllegalArgumentException.class, () -> saved.edit(partial, false, NOW));
        assertThrows(IllegalArgumentException.class, () -> saved.edit(complete("Soup"), true, NOW));
    }

    @Test void everyWriteAdvancesVersionButOnlyCulinaryChangesAdvanceContentRevision() {
        var initial = draft().edit(complete("Soup"), false, NOW.plusSeconds(1));
        var noChange = initial.edit(complete("Soup"), false, NOW.plusSeconds(2));
        assertEquals(3, noChange.version()); assertEquals(2, noChange.contentRevision());
        assertEquals(NOW.plusSeconds(2), noChange.updatedAt());
        var provenanceOnly = noChange.edit(new Recipe.Content(noChange.title(), noChange.ingredients(), noChange.steps(),
            new Recipe.Provenance(Recipe.SourceType.EXTERNAL, null, "Author", null)), false, NOW);
        assertEquals(4, provenanceOnly.version()); assertEquals(2, provenanceOnly.contentRevision());
        var stateOnly = provenanceOnly.edit(provenanceOnly.content(), true, NOW);
        assertEquals(5, stateOnly.version()); assertEquals(2, stateOnly.contentRevision());
        var editedSaved = stateOnly.edit(complete("New title"), false, NOW);
        assertEquals("SAVED", editedSaved.lifecycle()); assertEquals(3, editedSaved.contentRevision());
        assertEquals("retained original", editedSaved.rawText()); assertEquals(NOW, editedSaved.createdAt());
    }

    @Test void quantityNormalizesEquivalentDecimalsAndRejectsUnsafeBounds() {
        assertEquals(new Recipe.Ingredient("salt",null,new BigDecimal("1.000"),null,null), new Recipe.Ingredient("salt",null,BigDecimal.ONE,null,null));
        for (String value : List.of("0", "-1", "1000000", "0.0001", "999999.9991"))
            assertThrows(IllegalArgumentException.class, () -> new Recipe.Ingredient("salt",null,new BigDecimal(value),null,null));
        assertDoesNotThrow(() -> new Recipe.Ingredient("salt",null,new BigDecimal("999999.999000"),null,null));
    }

    @Test void unicodeRowLimitsAndConsecutiveOrdersProtectBothCreationAndRehydration() {
        assertDoesNotThrow(() -> new Recipe.Step(1, "😀".repeat(4000)));
        assertThrows(IllegalArgumentException.class, () -> new Recipe.Step(1, "😀".repeat(4001)));
        assertThrows(IllegalArgumentException.class, () -> new Recipe.Ingredient("", " ".repeat(201), null, null, null));
        assertThrows(IllegalArgumentException.class, () -> new Recipe.Content("", List.of(), List.of(new Recipe.Step(2,"")), Recipe.Provenance.original()));
        assertThrows(IllegalArgumentException.class, () -> new Recipe.Content("", Collections.nCopies(101, new Recipe.Ingredient("", null, null, null, null)), List.of(), Recipe.Provenance.original()));
    }

    @Test void useCaseGuardsOwnershipActiveAccountVersionAndUtf8Budget() {
        var repository = new Memory();
        var service = new RecipeService(repository, text -> { throw new AssertionError(); }, Clock.fixed(NOW, ZoneOffset.UTC), () -> "unused");
        code(NOT_FOUND, () -> service.update("other", "id", 999, complete("Soup"), false));
        code(NOT_FOUND, () -> service.update("owner", "missing", 999, complete("Soup"), false));
        code(VERSION_CONFLICT, () -> service.update("owner", "id", 2, complete("Soup"), false));
        repository.state = RecipeRepository.AccountState.DELETING;
        code(ACCOUNT_DELETING, () -> service.update("owner", "id", 1, complete("Soup"), false));
        repository.state = RecipeRepository.AccountState.ACTIVE;
    }

    @Test void utf8BudgetIsApplicationPolicyIndependentOfValidIndividualRows() {
        var repository = new Memory();
        var service = new RecipeService(repository, text -> { throw new AssertionError(); }, Clock.fixed(NOW, ZoneOffset.UTC), () -> "unused");
        var steps = java.util.stream.IntStream.rangeClosed(1, 5).mapToObj(i -> new Recipe.Step(i, "😀".repeat(4000))).toList();
        code(VALIDATION_ERROR, () -> service.update("owner", "id", 1, new Recipe.Content("Soup", List.of(), steps, Recipe.Provenance.original()), false));
        var changed = service.update("owner", "id", 1, complete("Soup"), true);
        assertEquals("SAVED", changed.lifecycle()); assertEquals(2, changed.version()); assertEquals(1, repository.writes);
    }
    @Test void editableBudgetAcceptsExactly65536Utf8BytesAndRejectsOneMore() {
        var repository = new Memory();
        var service = new RecipeService(repository, text -> { throw new AssertionError(); }, Clock.fixed(NOW, ZoneOffset.UTC), () -> "unused");
        var steps = new ArrayList<Recipe.Step>();
        for (int i = 1; i <= 16; i++) steps.add(new Recipe.Step(i, "a".repeat(4000)));
        // 4 title + 8 provenance type + 64000 + 1524 = 65536 edited UTF-8 bytes.
        steps.add(new Recipe.Step(17, "a".repeat(1524)));
        assertEquals(2, service.update("owner", "id", 1, new Recipe.Content("Soup", List.of(), steps, Recipe.Provenance.original()), false).version());
        steps.set(16, new Recipe.Step(17, "a".repeat(1525)));
        code(VALIDATION_ERROR, () -> service.update("owner", "id", 2, new Recipe.Content("Soup", List.of(), steps, Recipe.Provenance.original()), false));
        assertEquals(1, repository.writes);
    }

    private static void code(RecipeFailure.Code code, Runnable action) { assertEquals(code, assertThrows(RecipeFailure.class, action::run).code()); }
    private static class Memory implements RecipeRepository {
        Recipe recipe = draft(); AccountState state = AccountState.ACTIVE; int writes;
        public AccountState accountState(String owner) { return state; }
        public void create(Recipe value) { throw new AssertionError(); }
        public Optional<Recipe> find(String id) { return id.equals(recipe.recipeId()) ? Optional.of(recipe) : Optional.empty(); }
        public void update(Recipe value, long expected, Recipe.Lifecycle previousState) {
            assertEquals(recipe.version(), expected); assertEquals(recipe.state(), previousState);
            recipe = value; writes++;
        }
        public RecipePage list(String owner, RecipeView view, int limit, String cursor) { throw new AssertionError(); }
    }
}
