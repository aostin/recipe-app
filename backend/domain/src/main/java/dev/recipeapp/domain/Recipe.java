package dev.recipeapp.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/** Immutable owned aggregate. Construction also protects persisted-state rehydration. */
public record Recipe(String recipeId, String ownerId, String rawText, String title,
        List<Ingredient> ingredients, List<Step> steps, Provenance provenance,
        Instant createdAt, Instant updatedAt, long version, long contentRevision, Lifecycle state) {
    public static final int MAX_TITLE_CODE_POINTS = 200;
    public static final int MAX_INGREDIENTS = 100;
    public static final int MAX_STEPS = 100;
    public static final int MAX_INGREDIENT_RAW_TEXT_CODE_POINTS = 2048;
    public static final int MAX_INGREDIENT_NAME_CODE_POINTS = 200;
    public static final int MAX_INGREDIENT_UNIT_CODE_POINTS = 100;
    public static final int MAX_INGREDIENT_NOTES_CODE_POINTS = 2000;
    public static final int MAX_INSTRUCTION_CODE_POINTS = 4000;
    public static final BigDecimal MAX_QUANTITY = new BigDecimal("999999.999");
    public static final int MAX_QUANTITY_SCALE = 3;
    public enum Lifecycle { DRAFT, SAVED }

    public Recipe {
        if (recipeId == null || recipeId.isBlank() || ownerId == null || ownerId.isBlank())
            throw new IllegalArgumentException("Recipe identity is required");
        Objects.requireNonNull(rawText);
        var content = new Content(title, ingredients, steps, provenance);
        ingredients = content.ingredients(); steps = content.steps();
        Objects.requireNonNull(createdAt); Objects.requireNonNull(updatedAt); Objects.requireNonNull(state);
        if (version <= 0 || contentRevision <= 0) throw new IllegalArgumentException("Invalid revision");
        if (state == Lifecycle.SAVED && (title.isBlank() || ingredients.isEmpty() || steps.isEmpty()
                || ingredients.stream().anyMatch(i -> i.rawText().isBlank() && i.name() == null)
                || steps.stream().anyMatch(s -> s.instruction().isBlank())))
            throw new IllegalArgumentException("Saved recipes require a title, valid ingredients and steps");
    }

    public static Recipe draft(String recipeId, String ownerId, String rawText, String title,
            List<Ingredient> ingredients, List<Step> steps, Provenance provenance, Instant createdAt) {
        return new Recipe(recipeId, ownerId, rawText, title, ingredients, steps,
                provenance == null ? Provenance.original() : provenance, createdAt, createdAt, 1, 1, Lifecycle.DRAFT);
    }

    public Recipe edit(Content content, boolean confirm, Instant now) {
        if (confirm && state != Lifecycle.DRAFT) throw new IllegalArgumentException("Only drafts can be confirmed");
        boolean changed = !title.equals(content.title()) || !ingredients.equals(content.ingredients()) || !steps.equals(content.steps());
        return new Recipe(recipeId, ownerId, rawText, content.title(), content.ingredients(), content.steps(), content.provenance(),
                createdAt, now, Math.incrementExact(version), changed ? Math.incrementExact(contentRevision) : contentRevision,
                confirm ? Lifecycle.SAVED : state);
    }

    public String lifecycle() { return state.name(); }
    public String visibility() { return "PRIVATE"; }
    public Content content() { return new Content(title, ingredients, steps, provenance); }

    public record Content(String title, List<Ingredient> ingredients, List<Step> steps, Provenance provenance) {
        public Content {
            requiredLength(title, MAX_TITLE_CODE_POINTS);
            ingredients = List.copyOf(ingredients); steps = List.copyOf(steps); Objects.requireNonNull(provenance);
            if (ingredients.size() > MAX_INGREDIENTS || steps.size() > MAX_STEPS) throw new IllegalArgumentException("Too many rows");
            for (int i = 0; i < steps.size(); i++)
                if (steps.get(i).order() != i + 1) throw new IllegalArgumentException("Step orders must be consecutive");
        }
    }

    public record Ingredient(String rawText, String name, BigDecimal quantity, String unit, String notes) {
        public Ingredient {
            requiredLength(rawText, MAX_INGREDIENT_RAW_TEXT_CODE_POINTS);
            name = optionalText(name, MAX_INGREDIENT_NAME_CODE_POINTS);
            unit = optionalText(unit, MAX_INGREDIENT_UNIT_CODE_POINTS);
            notes = optionalText(notes, MAX_INGREDIENT_NOTES_CODE_POINTS);
            if (quantity != null) {
                quantity = quantity.stripTrailingZeros();
                if (quantity.signum() <= 0 || quantity.compareTo(MAX_QUANTITY) > 0 || quantity.scale() > MAX_QUANTITY_SCALE)
                    throw new IllegalArgumentException("Invalid quantity");
            }
        }
    }
    public record Step(int order, String instruction) {
        public Step {
            if (order <= 0) throw new IllegalArgumentException("Invalid step order");
            requiredLength(instruction, MAX_INSTRUCTION_CODE_POINTS);
        }
    }
    private static void requiredLength(String text, int maximum) {
        Objects.requireNonNull(text);
        if (text.codePointCount(0, text.length()) > maximum) throw new IllegalArgumentException("Text exceeds its domain limit");
    }
    private static String optionalText(String text, int maximum) {
        if (text == null) return null;
        requiredLength(text, maximum);
        return text.isBlank() ? null : text;
    }
    public enum SourceType { ORIGINAL, EXTERNAL }
    public record Provenance(SourceType type, String sourceUrl, String sourceName, String sourceAuthor) {
        public static final int MAX_SOURCE_URL_CODE_POINTS = 2048;
        public static final int MAX_SOURCE_NAME_CODE_POINTS = 200;
        public static final int MAX_SOURCE_AUTHOR_CODE_POINTS = 200;
        public Provenance {
            Objects.requireNonNull(type);
            sourceUrl = optionalText(sourceUrl, MAX_SOURCE_URL_CODE_POINTS);
            sourceName = optionalText(sourceName, MAX_SOURCE_NAME_CODE_POINTS);
            sourceAuthor = optionalText(sourceAuthor, MAX_SOURCE_AUTHOR_CODE_POINTS);
            if (sourceUrl != null) {
                try {
                    var uri = java.net.URI.create(sourceUrl);
                    if (uri.getHost() == null || !("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())))
                        throw new IllegalArgumentException();
                } catch (IllegalArgumentException invalid) { throw new IllegalArgumentException("Source URL must be HTTP or HTTPS"); }
            }
        }
        public static Provenance original() { return new Provenance(SourceType.ORIGINAL, null, null, null); }
    }
}
