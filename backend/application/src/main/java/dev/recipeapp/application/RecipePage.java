package dev.recipeapp.application;

import java.util.List;

/** Continuation is opaque to the application; a filtered page can be empty with a cursor. */
public record RecipePage(List<RecipeSummary> items, String nextCursor) {
    public RecipePage { items = List.copyOf(items); }
}
