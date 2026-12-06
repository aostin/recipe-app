package dev.recipeapp.application;

import dev.recipeapp.domain.Recipe;
import java.util.Optional;

public interface RecipeRepository {
    enum AccountState { ACTIVE, DELETING, DELETED, MISSING }
    AccountState accountState(String ownerId);
    /** Must atomically check ACTIVE, create recipe and create its ownership marker. */
    void create(Recipe recipe);
    Optional<Recipe> find(String recipeId);
}
