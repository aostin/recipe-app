package dev.recipeapp.application;

import dev.recipeapp.domain.Recipe.SourceType;
import java.time.Instant;
import java.util.Objects;

/** A private-list read model; deliberately excludes the original text and recipe body. */
public record RecipeSummary(String recipeId, String title, SourceType sourceType,
        String sourceName, Instant createdAt, Instant updatedAt) {
    public RecipeSummary {
        if (recipeId == null || recipeId.isBlank()) throw new IllegalArgumentException("Recipe identity is required");
        Objects.requireNonNull(title);
        Objects.requireNonNull(sourceType);
        Objects.requireNonNull(createdAt);
        Objects.requireNonNull(updatedAt);
    }
}
