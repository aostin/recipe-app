package dev.recipeapp.application;

import dev.recipeapp.domain.Recipe;
import java.util.Optional;

public interface RecipeRepository {
    enum AccountState { ACTIVE, DELETING, DELETED, MISSING }
    AccountState accountState(String ownerId);
    /** Must atomically check ACTIVE, create recipe and create its ownership marker. */
    void create(Recipe recipe);
    Optional<Recipe> find(String recipeId);
    /** Atomically require an ACTIVE account and the previous owned aggregate version/state. */
    void update(Recipe recipe, long expectedVersion, Recipe.Lifecycle expectedState);
    /** Bounded candidate page, reconciled against current owner/state before returning summaries. */
    RecipePage list(String ownerId, RecipeView view, int limit, String cursor);
}
