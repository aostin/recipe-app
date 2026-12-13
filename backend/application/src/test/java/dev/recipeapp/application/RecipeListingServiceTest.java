package dev.recipeapp.application;

import dev.recipeapp.domain.Recipe;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static dev.recipeapp.application.RecipeFailure.Code.*;
import static org.junit.jupiter.api.Assertions.*;

class RecipeListingServiceTest {
    private final ListingRepository repository = new ListingRepository();
    private final RecipeService service = new RecipeService(repository, text -> { throw new AssertionError("No parsing for lists"); }, Clock.systemUTC(), () -> "unused");

    @Test void defaultsToTwentyCandidatesAndUsesTheServerActor() {
        assertEquals(repository.page, service.listRecipes("owner", null, null, null));
        assertEquals("owner", repository.actor);
        assertEquals(RecipeView.DRAFT, repository.view);
        assertEquals(20, repository.limit);
        assertNull(repository.cursor);
        service.listRecipes("owner", "DRAFT", 50, "opaque_position");
        assertEquals(50, repository.limit);
        assertEquals("opaque_position", repository.cursor);
    }

    @Test void acceptsBothViewsAndExactContractPageAndCursorBoundaries() {
        int maximumCursorLength = 2048;
        String cursor = "x".repeat(maximumCursorLength);
        for (var view : RecipeView.values()) {
            for (int pageSize : new int[]{1, 50}) {
                service.listRecipes("owner", view.name(), pageSize, cursor);
                assertEquals(view, repository.view);
                assertEquals(pageSize, repository.limit);
                assertEquals(cursor, repository.cursor);
            }
        }
    }

    @Test void rejectsUnsupportedViewsLimitsAndOversizedCursorsBeforeStorageAccess() {
        for (String view : List.of("", "PUBLIC", "draft", "ALL"))
            code(VALIDATION_ERROR, () -> service.listRecipes("owner", view, null, null));
        for (int limit : new int[]{-1, 0, 51})
            code(VALIDATION_ERROR, () -> service.listRecipes("owner", "DRAFT", limit, null));
        for (String cursor : List.of("", " ", "x".repeat(2049)))
            code(VALIDATION_ERROR, () -> service.listRecipes("owner", null, null, cursor));
        assertEquals(0, repository.profileReads);
        assertEquals(0, repository.listCalls);
    }

    @Test void requiresAnAuthenticatedActiveProfile() {
        for (String actor : new String[]{null, "", " "}) code(UNAUTHENTICATED, () -> service.listRecipes(actor, null, null, null));
        for (var state : List.of(RecipeRepository.AccountState.MISSING, RecipeRepository.AccountState.DELETING, RecipeRepository.AccountState.DELETED)) {
            repository.state = state;
            var expected = switch (state) { case MISSING -> PROFILE_REQUIRED; case DELETING -> ACCOUNT_DELETING; default -> ACCOUNT_INACTIVE; };
            code(expected, () -> service.listRecipes("owner", null, null, null));
        }
        assertEquals(0, repository.listCalls);
    }

    @Test void readModelDefensivelyCopiesItemsAndAllowsIncompleteTitles() {
        var now = Instant.parse("2026-12-06T12:00:00Z");
        var items = new ArrayList<>(List.of(new RecipeSummary("id", "", Recipe.SourceType.ORIGINAL, null, now, now, Recipe.Lifecycle.DRAFT)));
        var page = new RecipePage(items, "next");
        items.clear();
        assertEquals(1, page.items().size());
        assertThrows(UnsupportedOperationException.class, () -> page.items().clear());
    }

    private static void code(RecipeFailure.Code expected, Runnable action) {
        assertEquals(expected, assertThrows(RecipeFailure.class, action::run).code());
    }

    private static final class ListingRepository implements RecipeRepository {
        AccountState state = AccountState.ACTIVE;
        int profileReads, listCalls, limit;
        String actor, cursor;
        RecipeView view;
        final RecipePage page = new RecipePage(List.of(), null);
        public AccountState accountState(String owner) { profileReads++; return state; }
        public void create(Recipe recipe) { throw new AssertionError("Read-only case"); }
        public void update(Recipe recipe, long expectedVersion, Recipe.Lifecycle state) { throw new UnsupportedOperationException(); }
        public Optional<Recipe> find(String id) { throw new AssertionError("No aggregate hydration"); }
        public RecipePage list(String owner, RecipeView view, int size, String position) {
            listCalls++; actor = owner; this.view = view; limit = size; cursor = position; return page;
        }
    }
}
