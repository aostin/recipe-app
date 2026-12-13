package dev.recipeapp.application;

import dev.recipeapp.domain.Recipe;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static dev.recipeapp.application.RecipeFailure.Code.*;

class RecipeServiceTest {
    private final MemoryRepository repository = new MemoryRepository();
    private final Clock clock = Clock.fixed(Instant.parse("2026-10-19T10:00:00Z"), ZoneOffset.UTC);
    private final RecipeService service = service(text -> new RecipeTextParser.ParsedRecipe("", List.of(), List.of()));
    private RecipeService service(RecipeTextParser parser) { return new RecipeService(repository, parser, clock, () -> "recipe-1"); }

    @Test void createsIncompletePrivateDraftWithServerOwnershipAndRevisions() {
        var draft = service.createFromText("owner", "original text", null);
        assertEquals("owner", draft.ownerId());
        assertEquals("DRAFT", draft.lifecycle());
        assertEquals("PRIVATE", draft.visibility());
        assertEquals("", draft.title());
        assertEquals(1, draft.version());
        assertEquals(1, draft.contentRevision());
        assertEquals(clock.instant(), draft.createdAt());
        assertEquals(draft.createdAt(), draft.updatedAt());
        assertEquals(draft, service.get("owner", draft.recipeId()));
    }

    @Test void otherOwnerAndMissingHaveTheSameFailure() {
        service.createFromText("owner", "text", null);
        assertCode(NOT_FOUND, () -> service.get("stranger", "recipe-1"));
        assertCode(NOT_FOUND, () -> service.get("owner", "absent"));
    }

    @Test void rejectsInvalidInputBeforeWriting() {
        for (String input : new String[]{null, "", " \n\t", "a".repeat(20_001)})
            assertCode(VALIDATION_ERROR, () -> service.createFromText("owner", input, null));
        assertCode(UNAUTHENTICATED, () -> service.createFromText(null, "text", null));
        assertTrue(repository.data.isEmpty());
    }

    @Test void rejectsNonActiveProfilesAndChecksAgainAfterParsing() {
        repository.state = RecipeRepository.AccountState.MISSING;
        assertCode(PROFILE_REQUIRED, () -> service.createFromText("owner", "text", null));
        repository.state = RecipeRepository.AccountState.DELETED;
        assertCode(ACCOUNT_INACTIVE, () -> service.createFromText("owner", "text", null));
        repository.state = RecipeRepository.AccountState.ACTIVE;
        var racing = service(text -> {
            repository.state = RecipeRepository.AccountState.DELETING;
            return new RecipeTextParser.ParsedRecipe("title", List.of(), List.of());
        });
        assertCode(ACCOUNT_DELETING, () -> racing.createFromText("owner", "text", null));
        assertTrue(repository.data.isEmpty());
    }

    @Test void rejectsUnsafeProvenanceUrls() {
        assertThrows(IllegalArgumentException.class, () -> new Recipe.Provenance(Recipe.SourceType.EXTERNAL, "file:///tmp/private", null, null));
        assertDoesNotThrow(() -> new Recipe.Provenance(Recipe.SourceType.EXTERNAL, null, null, null));
    }

    @Test void textLimitsCountUnicodeCodePointsInsteadOfUtf16Units() {
        var emoji = "\uD83D\uDE00";
        var accepted = emoji.repeat(10_001);
        assertEquals(accepted, service.createFromText("owner", accepted, null).rawText());
        assertCode(VALIDATION_ERROR, () -> service.createFromText("owner", emoji.repeat(20_001), null));
    }

    @Test void sourceLimitsCountSupplementaryCharactersAsSingleCharacters() {
        var emoji = "\uD83D\uDE00";
        assertDoesNotThrow(() -> new Recipe.Provenance(Recipe.SourceType.EXTERNAL, null, emoji.repeat(200), emoji.repeat(200)));
        assertThrows(IllegalArgumentException.class, () -> new Recipe.Provenance(Recipe.SourceType.EXTERNAL, null, emoji.repeat(201), null));
        assertThrows(IllegalArgumentException.class, () -> new Recipe.Provenance(Recipe.SourceType.EXTERNAL, null, null, emoji.repeat(201)));
        var prefix = "https://example.org/";
        var exactUrl = prefix + emoji.repeat(2048 - prefix.length());
        assertDoesNotThrow(() -> new Recipe.Provenance(Recipe.SourceType.EXTERNAL, exactUrl, null, null));
        assertThrows(IllegalArgumentException.class, () -> new Recipe.Provenance(Recipe.SourceType.EXTERNAL, exactUrl + emoji, null, null));
    }

    @Test void titleLimitIsEnforcedByTheDomainRatherThanOnlyTheLocalParser() {
        var now = clock.instant();
        var emoji = "\uD83D\uDE00";
        assertDoesNotThrow(() -> Recipe.draft("id", "owner", "text", emoji.repeat(200),
            List.of(), List.of(), null, now));
        assertThrows(IllegalArgumentException.class, () -> Recipe.draft("id", "owner", "text", emoji.repeat(201),
            List.of(), List.of(), null, now));
    }

    private static void assertCode(RecipeFailure.Code code, Runnable call) {
        assertEquals(code, assertThrows(RecipeFailure.class, call::run).code());
    }
    private static class MemoryRepository implements RecipeRepository {
        AccountState state = AccountState.ACTIVE;
        Map<String, Recipe> data = new HashMap<>();
        public AccountState accountState(String owner) { return state; }
        public void create(Recipe recipe) { RecipeService.requireActive(state); data.put(recipe.recipeId(), recipe); }
        public void update(Recipe recipe, long expectedVersion, Recipe.Lifecycle state) { throw new UnsupportedOperationException(); }
        public Optional<Recipe> find(String id) { return Optional.ofNullable(data.get(id)); }
        public RecipePage list(String owner, RecipeView view, int limit, String cursor) { return new RecipePage(List.of(), null); }
    }
}
