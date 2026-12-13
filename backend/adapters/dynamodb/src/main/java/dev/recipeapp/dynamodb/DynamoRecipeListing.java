package dev.recipeapp.dynamodb;

import dev.recipeapp.application.*;
import dev.recipeapp.domain.Recipe;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;
import static dev.recipeapp.dynamodb.DynamoRecipeRepository.*;

/** GSI discovery followed by bounded, strongly consistent, canonical summary reads. */
final class DynamoRecipeListing {
    private static final Map<String, String> SUMMARY_NAMES = Map.of(
        "#entity", "entityType", "#id", "recipeId", "#owner", "ownerId", "#state", "lifecycle",
        "#visibility", "visibility", "#title", "title", "#source", "provenance", "#created", "createdAt", "#updated", "updatedAt");
    private static final String SUMMARY_PROJECTION = "#entity, #id, #owner, #state, #visibility, #title, #source, #created, #updated";
    private final DynamoDbClient client;
    private final String table;

    DynamoRecipeListing(DynamoDbClient client, String table) { this.client = client; this.table = table; }

    RecipePage list(String owner, RecipeView view, int limit, String cursor) {
        var startKey = RecipeListCursor.decode(cursor, table, owner, view);
        try {
            var result = queryCandidates(owner, view, limit, startKey);
            String nextCursor = RecipeListCursor.encode(result.lastEvaluatedKey(), table, owner, view);
            var summaries = new ArrayList<RecipeSummary>();
            // Keep storage reads visibly sequential and bounded by the query limit.
            for (var candidate : result.items())
                readCurrentSummary(candidate, owner, view).ifPresent(summaries::add);
            return new RecipePage(summaries, nextCursor);
        } catch (SdkException | IllegalArgumentException | DateTimeException invalid) {
            throw new RecipeFailure(RecipeFailure.Code.STORAGE_UNAVAILABLE, invalid);
        }
    }

    private QueryResponse queryCandidates(String owner, RecipeView view, int limit, Map<String, AttributeValue> startKey) {
        var query = QueryRequest.builder().tableName(table).indexName(DynamoRecipeSchema.OWNED_RECIPE_INDEX)
            .keyConditionExpression("#owner = :owner AND #state = :state AND #visibility = :private")
            .expressionAttributeNames(Map.of("#owner", "ownerId", "#state", "lifecycle", "#visibility", "visibility"))
            .expressionAttributeValues(Map.of(":owner", s(owner), ":state", s(view.lifecycle().name()), ":private", s("PRIVATE")))
            .scanIndexForward(false).consistentRead(false).limit(limit);
        if (!startKey.isEmpty()) query.exclusiveStartKey(startKey);
        return client.query(query.build());
    }

    private Optional<RecipeSummary> readCurrentSummary(Map<String, AttributeValue> candidate, String owner, RecipeView view) {
        if (!text(candidate, "ownerId").equals(owner)) return Optional.empty();
        var position = validateCandidate(candidate, view);
        var canonical = client.getItem(GetItemRequest.builder().tableName(table)
            .key(key("RECIPE#" + position.recipeId(), "META")).consistentRead(true)
            .projectionExpression(SUMMARY_PROJECTION).expressionAttributeNames(SUMMARY_NAMES).build()).item();
        if (!matchesCurrentRecipe(canonical, owner, view, position)) return Optional.empty();
        return Optional.of(summary(canonical, view));
    }

    private static IndexPosition validateCandidate(Map<String, AttributeValue> candidate, RecipeView view) {
        String id = text(candidate, "recipeId");
        if (!text(candidate, "PK").equals("RECIPE#" + id) || !text(candidate, "SK").equals("META")
                || !text(candidate, "lifecycle").equals(view.lifecycle().name()) || !text(candidate, "visibility").equals("PRIVATE"))
            throw new IllegalArgumentException("Malformed index candidate");
        String updatedAt = text(candidate, "updatedAt");
        sortableInstant(updatedAt);
        return new IndexPosition(id, updatedAt);
    }

    private static boolean matchesCurrentRecipe(Map<String, AttributeValue> canonical, String owner, RecipeView view, IndexPosition position) {
        return !canonical.isEmpty()
            && text(canonical, "ownerId").equals(owner)
            && text(canonical, "entityType").equals("RECIPE")
            && text(canonical, "recipeId").equals(position.recipeId())
            && text(canonical, "lifecycle").equals(view.lifecycle().name())
            && text(canonical, "visibility").equals("PRIVATE")
            && text(canonical, "updatedAt").equals(position.updatedAt());
    }

    private static RecipeSummary summary(Map<String, AttributeValue> canonical, RecipeView view) {
        var sourceAttribute = canonical.get("provenance");
        if (sourceAttribute == null || !sourceAttribute.hasM()) throw new IllegalArgumentException("Missing provenance");
        var source = sourceAttribute.m();
        // Empty titles are valid for incomplete drafts.
        var title = canonical.get("title");
        if (title == null || title.s() == null) throw new IllegalArgumentException("Missing title");
        var sourceName = source.get("sourceName");
        if (sourceName != null && sourceName.s() == null) throw new IllegalArgumentException("Invalid source name");
        return new RecipeSummary(text(canonical, "recipeId"), title.s(), Recipe.SourceType.valueOf(text(source, "type")),
            sourceName == null ? null : sourceName.s(), Instant.parse(text(canonical, "createdAt")),
            sortableInstant(text(canonical, "updatedAt")), view.lifecycle());
    }

    private record IndexPosition(String recipeId, String updatedAt) { }

    private static Instant sortableInstant(String value) {
        var instant = Instant.parse(value);
        if (!DynamoRecipeSchema.timestamp(instant).equals(value)) throw new IllegalArgumentException("Noncanonical index time");
        return instant;
    }

    private static String text(Map<String, AttributeValue> fields, String name) {
        var value = fields.get(name);
        if (value == null || value.s() == null || value.s().isBlank()) throw new IllegalArgumentException("Invalid listing data");
        return value.s();
    }
}
