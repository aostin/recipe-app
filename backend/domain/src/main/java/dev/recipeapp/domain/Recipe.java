package dev.recipeapp.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/** A draft may be incomplete. Its ownership and initial state are server controlled. */
public record Recipe(String recipeId, String ownerId, String rawText, String title,
        List<Ingredient> ingredients, List<Step> steps, Provenance provenance,
        Instant createdAt, Instant updatedAt, long version, long contentRevision) {
    public static final int MAX_TITLE_CODE_POINTS = 200;
    private static final long INITIAL_VERSION = 1L;
    private static final long INITIAL_CONTENT_REVISION = 1L;

    public Recipe {
        if (recipeId == null || recipeId.isBlank() || ownerId == null || ownerId.isBlank())
            throw new IllegalArgumentException("Recipe identity is required");
        Objects.requireNonNull(rawText);
        Objects.requireNonNull(title);
        if (title.codePointCount(0, title.length()) > MAX_TITLE_CODE_POINTS)
            throw new IllegalArgumentException("Recipe title is too long");
        ingredients = List.copyOf(ingredients);
        steps = List.copyOf(steps);
        Objects.requireNonNull(provenance);
        Objects.requireNonNull(createdAt);
        Objects.requireNonNull(updatedAt);
        if (version <= 0 || contentRevision <= 0) throw new IllegalArgumentException("Invalid revision");
    }

    /** Establishes the state and revision invariants of a newly created draft. */
    public static Recipe draft(String recipeId, String ownerId, String rawText, String title,
            List<Ingredient> ingredients, List<Step> steps, Provenance provenance, Instant createdAt) {
        return new Recipe(recipeId, ownerId, rawText, title, ingredients, steps,
                provenance == null ? Provenance.original() : provenance,
                createdAt, createdAt, INITIAL_VERSION, INITIAL_CONTENT_REVISION);
    }

    public String lifecycle() { return "DRAFT"; }
    public String visibility() { return "PRIVATE"; }

    public record Ingredient(String rawText, String name, java.math.BigDecimal quantity, String unit, String notes) {
        public Ingredient { Objects.requireNonNull(rawText); }
    }
    public record Step(int order, String instruction) {
        public Step {
            if (order <= 0) throw new IllegalArgumentException("Invalid step order");
            if (instruction == null || instruction.isBlank()) throw new IllegalArgumentException("Step instruction is required");
        }
    }
    public enum SourceType { ORIGINAL, EXTERNAL }
    public record Provenance(SourceType type, String sourceUrl, String sourceName, String sourceAuthor) {
        private static final int MAX_SOURCE_URL_CODE_POINTS = 2048;
        private static final int MAX_SOURCE_NAME_CODE_POINTS = 200;
        private static final int MAX_SOURCE_AUTHOR_CODE_POINTS = 200;

        public Provenance {
            Objects.requireNonNull(type);
            if (sourceUrl != null) {
                try {
                    var uri = java.net.URI.create(sourceUrl);
                    if (sourceUrl.codePointCount(0, sourceUrl.length()) > MAX_SOURCE_URL_CODE_POINTS || uri.getHost() == null
                            || !("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())))
                        throw new IllegalArgumentException();
                } catch (IllegalArgumentException invalid) {
                    throw new IllegalArgumentException("Source URL must be HTTP or HTTPS");
                }
            }
            if (sourceName != null && sourceName.codePointCount(0, sourceName.length()) > MAX_SOURCE_NAME_CODE_POINTS
                    || sourceAuthor != null && sourceAuthor.codePointCount(0, sourceAuthor.length()) > MAX_SOURCE_AUTHOR_CODE_POINTS)
                throw new IllegalArgumentException("Source metadata is too long");
        }
        public static Provenance original() { return new Provenance(SourceType.ORIGINAL, null, null, null); }
    }
}
