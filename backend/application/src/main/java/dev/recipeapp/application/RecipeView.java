package dev.recipeapp.application;

import dev.recipeapp.domain.Recipe;

/** Supported owned-catalog views. Visibility remains PRIVATE for both. */
public enum RecipeView {
    DRAFT(Recipe.Lifecycle.DRAFT), PRIVATE(Recipe.Lifecycle.SAVED);
    private final Recipe.Lifecycle lifecycle;
    RecipeView(Recipe.Lifecycle lifecycle) { this.lifecycle = lifecycle; }
    public Recipe.Lifecycle lifecycle() { return lifecycle; }
}
