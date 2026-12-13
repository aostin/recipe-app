package dev.recipeapp.application;

import dev.recipeapp.domain.Recipe;
import dev.recipeapp.domain.Recipe.Provenance;
import java.time.Clock;
import java.util.Objects;
import java.util.function.Supplier;
import static dev.recipeapp.application.RecipeFailure.Code.*;

public final class RecipeService {
    private static final int MAX_RAW_TEXT_CODE_POINTS = 20_000;
    public static final int DEFAULT_LIST_PAGE_SIZE = 20;
    public static final int MIN_LIST_PAGE_SIZE = 1;
    public static final int MAX_LIST_PAGE_SIZE = 50;
    public static final int MAX_LIST_CURSOR_LENGTH = 2_048;
    public static final int MAX_EDITABLE_TEXT_UTF8_BYTES = 65_536;
    private final RecipeRepository repository;
    private final RecipeTextParser parser;
    private final Clock clock;
    private final Supplier<String> ids;

    public RecipeService(RecipeRepository repository, RecipeTextParser parser, Clock clock, Supplier<String> ids) {
        this.repository = Objects.requireNonNull(repository);
        this.parser = Objects.requireNonNull(parser);
        this.clock = Objects.requireNonNull(clock);
        this.ids = Objects.requireNonNull(ids);
    }

    public Recipe createFromText(String actor, String text, Provenance source) {
        requireActor(actor);
        if (text == null || text.isBlank() || text.codePointCount(0, text.length()) > MAX_RAW_TEXT_CODE_POINTS)
            throw new RecipeFailure(VALIDATION_ERROR);
        requireActive(repository.accountState(actor));
        var parsed = parser.parse(text);
        var now = clock.instant();
        var recipe = Recipe.draft(ids.get(), actor, text, parsed.title(), parsed.ingredients(),
                parsed.steps(), source, now);
        repository.create(recipe);
        return recipe;
    }

    public Recipe get(String actor, String id) {
        requireActor(actor);
        if (id == null || id.isBlank()) throw new RecipeFailure(NOT_FOUND);
        var recipe = repository.find(id).orElseThrow(() -> new RecipeFailure(NOT_FOUND));
        if (!recipe.ownerId().equals(actor)) throw new RecipeFailure(NOT_FOUND);
        return recipe;
    }

    public RecipePage listRecipes(String actor, String view, Integer limit, String cursor) {
        requireActor(actor);
        var selectedView = requestedView(view);
        int pageSize = requestedPageSize(limit);
        requireValidCursor(cursor);
        requireActive(repository.accountState(actor));
        return repository.list(actor, selectedView, pageSize, cursor);
    }

    private static RecipeView requestedView(String view) {
        if (view == null) return RecipeView.DRAFT;
        try { return RecipeView.valueOf(view); }
        catch (IllegalArgumentException invalid) { throw new RecipeFailure(VALIDATION_ERROR); }
    }

    private static int requestedPageSize(Integer limit) {
        int pageSize = limit == null ? DEFAULT_LIST_PAGE_SIZE : limit;
        if (pageSize < MIN_LIST_PAGE_SIZE || pageSize > MAX_LIST_PAGE_SIZE)
            throw new RecipeFailure(VALIDATION_ERROR);
        return pageSize;
    }

    private static void requireValidCursor(String cursor) {
        if (cursor == null) return;
        if (cursor.isBlank() || cursor.length() > MAX_LIST_CURSOR_LENGTH)
            throw new RecipeFailure(VALIDATION_ERROR);
    }

    public Recipe update(String actor, String id, long expectedVersion, Recipe.Content content, boolean confirm) {
        var previous = get(actor, id); // Ownership is checked before revealing version/account state.
        requireActive(repository.accountState(actor));
        if (expectedVersion != previous.version()) throw new RecipeFailure(VERSION_CONFLICT);
        if (editableBytes(content) > MAX_EDITABLE_TEXT_UTF8_BYTES) throw new RecipeFailure(VALIDATION_ERROR);
        Recipe updated;
        try { updated = previous.edit(content, confirm, clock.instant()); }
        catch (IllegalArgumentException | ArithmeticException invalid) { throw new RecipeFailure(VALIDATION_ERROR); }
        repository.update(updated, expectedVersion, previous.state());
        return updated;
    }

    private static long editableBytes(Recipe.Content content) {
        long bytes = bytes(content.title());
        for (var ingredient : content.ingredients())
            bytes += bytes(ingredient.rawText()) + bytes(ingredient.name()) + bytes(ingredient.unit()) + bytes(ingredient.notes());
        for (var step : content.steps()) bytes += bytes(step.instruction());
        var source = content.provenance();
        return bytes + bytes(source.type().name()) + bytes(source.sourceUrl()) + bytes(source.sourceName()) + bytes(source.sourceAuthor());
    }
    private static int bytes(String value) { return value == null ? 0 : value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length; }

    public static void requireActive(RecipeRepository.AccountState state) {
        switch (state) {
            case ACTIVE -> { }
            case MISSING -> throw new RecipeFailure(PROFILE_REQUIRED);
            case DELETING -> throw new RecipeFailure(ACCOUNT_DELETING);
            case DELETED -> throw new RecipeFailure(ACCOUNT_INACTIVE);
        }
    }

    private static void requireActor(String actor) {
        if (actor == null || actor.isBlank()) throw new RecipeFailure(UNAUTHENTICATED);
    }
}
