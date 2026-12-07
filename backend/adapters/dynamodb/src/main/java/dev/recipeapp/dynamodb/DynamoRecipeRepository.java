package dev.recipeapp.dynamodb;

import dev.recipeapp.application.RecipeView;
import dev.recipeapp.application.RecipeFailure;
import dev.recipeapp.application.RecipeRepository;
import dev.recipeapp.application.RecipeService;
import dev.recipeapp.domain.Recipe;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;
import static dev.recipeapp.application.RecipeFailure.Code.*;

public final class DynamoRecipeRepository implements RecipeRepository {
    private final DynamoDbClient client;
    private final String table;
    public DynamoRecipeRepository(DynamoDbClient client, String table) { this.client = client; this.table = table; }

    public AccountState accountState(String owner) {
        try {
            var item = client.getItem(GetItemRequest.builder().tableName(table).key(key("USER#" + owner, "PROFILE")).consistentRead(true).build()).item();
            if (item.isEmpty()) return AccountState.MISSING;
            try { return AccountState.valueOf(item.get("status").s()); }
            catch (IllegalArgumentException | NullPointerException malformed) { return AccountState.DELETED; }
        } catch (SdkException failure) { throw new RecipeFailure(STORAGE_UNAVAILABLE, failure); }
    }

    public void create(Recipe recipe) {
        var marker = new HashMap<>(key("USER#" + recipe.ownerId(), "OWNED_RECIPE#" + recipe.recipeId()));
        marker.put("recipeId", s(recipe.recipeId()));
        marker.put("entityType", s("OWNED_RECIPE"));
        marker.put("createdAt", s(recipe.createdAt().toString()));
        try {
            client.transactWriteItems(TransactWriteItemsRequest.builder().transactItems(
                TransactWriteItem.builder().conditionCheck(ConditionCheck.builder().tableName(table)
                    .key(key("USER#" + recipe.ownerId(), "PROFILE")).conditionExpression("#status = :active")
                    .expressionAttributeNames(Map.of("#status", "status")).expressionAttributeValues(Map.of(":active", s("ACTIVE"))).build()).build(),
                TransactWriteItem.builder().put(Put.builder().tableName(table).item(encode(recipe))
                    .conditionExpression("attribute_not_exists(PK)").build()).build(),
                TransactWriteItem.builder().put(Put.builder().tableName(table).item(marker)
                    .conditionExpression("attribute_not_exists(PK)").build()).build()).build());
        } catch (TransactionCanceledException failure) {
            var reasons = failure.cancellationReasons();
            if (!reasons.isEmpty() && "ConditionalCheckFailed".equals(reasons.getFirst().code())) {
                var state = accountState(recipe.ownerId());
                if (state != AccountState.ACTIVE) RecipeService.requireActive(state);
                // A concurrent state transition is still a denied write, even if the profile changed back.
                throw new RecipeFailure(ACCOUNT_INACTIVE);
            }
            if (reasons.stream().anyMatch(reason -> "ConditionalCheckFailed".equals(reason.code())))
                throw new RecipeFailure(INTERNAL_ERROR);
            throw new RecipeFailure(STORAGE_UNAVAILABLE, failure);
        } catch (SdkException failure) { throw new RecipeFailure(STORAGE_UNAVAILABLE, failure); }
    }

    public void update(Recipe recipe, long expectedVersion, Recipe.Lifecycle expectedState) {
        try {
            client.transactWriteItems(TransactWriteItemsRequest.builder().transactItems(
                TransactWriteItem.builder().conditionCheck(ConditionCheck.builder().tableName(table)
                    .key(key("USER#" + recipe.ownerId(), "PROFILE")).conditionExpression("#status = :active")
                    .expressionAttributeNames(Map.of("#status", "status"))
                    .expressionAttributeValues(Map.of(":active", s("ACTIVE"))).build()).build(),
                TransactWriteItem.builder().put(Put.builder().tableName(table).item(encode(recipe))
                    .conditionExpression("#owner = :owner AND #entity = :entity AND #version = :version AND #state = :state AND #visibility = :private")
                    .expressionAttributeNames(Map.of("#owner", "ownerId", "#entity", "entityType", "#version", "version", "#state", "lifecycle", "#visibility", "visibility"))
                    .expressionAttributeValues(Map.of(":owner", s(recipe.ownerId()), ":entity", s("RECIPE"), ":version", n(expectedVersion),
                        ":state", s(expectedState.name()), ":private", s("PRIVATE"))).build()).build()).build());
        } catch (TransactionCanceledException failure) {
            if (failure.cancellationReasons().stream().anyMatch(reason -> "ConditionalCheckFailed".equals(reason.code()))) {
                var current = find(recipe.recipeId()).filter(value -> value.ownerId().equals(recipe.ownerId()));
                if (current.isEmpty()) throw new RecipeFailure(NOT_FOUND);
                RecipeService.requireActive(accountState(recipe.ownerId()));
                throw new RecipeFailure(VERSION_CONFLICT);
            }
            throw new RecipeFailure(STORAGE_UNAVAILABLE, failure);
        } catch (SdkException failure) { throw new RecipeFailure(STORAGE_UNAVAILABLE, failure); }
    }

    public Optional<Recipe> find(String id) {
        try {
            var item = client.getItem(GetItemRequest.builder().tableName(table).key(key("RECIPE#" + id, "META")).consistentRead(true).build()).item();
            return item.isEmpty() ? Optional.empty() : Optional.of(decode(item));
        } catch (SdkException | IllegalArgumentException | NullPointerException failure) { throw new RecipeFailure(STORAGE_UNAVAILABLE, failure); }
    }

    public dev.recipeapp.application.RecipePage list(String owner, RecipeView view, int limit, String cursor) {
        return new DynamoRecipeListing(client, table).list(owner, view, limit, cursor);
    }

    public static Map<String, AttributeValue> key(String pk, String sk) { return Map.of("PK", s(pk), "SK", s(sk)); }
    public static AttributeValue s(String value) { return AttributeValue.builder().s(value).build(); }
    private static AttributeValue n(long value) { return AttributeValue.builder().n(Long.toString(value)).build(); }
    private static String read(Map<String, AttributeValue> map, String name) { return map.containsKey(name) ? map.get(name).s() : null; }
    private static void optional(Map<String, AttributeValue> map, String name, String value) { if (value != null) map.put(name, s(value)); }

    private static Map<String, AttributeValue> encode(Recipe recipe) {
        var item = new HashMap<>(key("RECIPE#" + recipe.recipeId(), "META"));
        item.put("entityType", s("RECIPE"));
        item.put("recipeId", s(recipe.recipeId())); item.put("ownerId", s(recipe.ownerId()));
        item.put("rawText", s(recipe.rawText())); item.put("title", s(recipe.title()));
        item.put("lifecycle", s(recipe.lifecycle())); item.put("visibility", s(recipe.visibility()));
        item.put("createdAt", s(recipe.createdAt().toString())); item.put("updatedAt", s(DynamoRecipeSchema.timestamp(recipe.updatedAt())));
        item.put("version", n(recipe.version())); item.put("contentRevision", n(recipe.contentRevision()));
        var source = new HashMap<String, AttributeValue>();
        source.put("type", s(recipe.provenance().type().name()));
        optional(source, "sourceUrl", recipe.provenance().sourceUrl()); optional(source, "sourceName", recipe.provenance().sourceName()); optional(source, "sourceAuthor", recipe.provenance().sourceAuthor());
        item.put("provenance", AttributeValue.builder().m(source).build());
        item.put("ingredients", AttributeValue.builder().l(recipe.ingredients().stream().map(ingredient -> {
            var fields = new HashMap<String, AttributeValue>(); fields.put("rawText", s(ingredient.rawText()));
            optional(fields, "name", ingredient.name());
            if (ingredient.quantity() != null) fields.put("quantity", AttributeValue.builder().n(ingredient.quantity().toPlainString()).build());
            optional(fields, "unit", ingredient.unit()); optional(fields, "notes", ingredient.notes());
            return AttributeValue.builder().m(fields).build();
        }).toList()).build());
        item.put("steps", AttributeValue.builder().l(recipe.steps().stream().map(step -> AttributeValue.builder().m(Map.of("order", n(step.order()), "instruction", s(step.instruction()))).build()).toList()).build());
        return item;
    }

    private static Recipe decode(Map<String, AttributeValue> item) {
        if (!"RECIPE".equals(read(item, "entityType")) || !"PRIVATE".equals(read(item, "visibility")))
            throw new IllegalArgumentException("Unsupported stored recipe state");
        var source = item.get("provenance").m();
        return new Recipe(read(item,"recipeId"), read(item,"ownerId"), read(item,"rawText"), read(item,"title"),
            item.get("ingredients").l().stream().map(value -> { var i = value.m(); return new Recipe.Ingredient(read(i,"rawText"), read(i,"name"), i.containsKey("quantity") ? new java.math.BigDecimal(i.get("quantity").n()) : null, read(i,"unit"), read(i,"notes")); }).toList(),
            item.get("steps").l().stream().map(value -> new Recipe.Step(Integer.parseInt(value.m().get("order").n()), read(value.m(),"instruction"))).toList(),
            new Recipe.Provenance(Recipe.SourceType.valueOf(read(source,"type")), read(source,"sourceUrl"), read(source,"sourceName"), read(source,"sourceAuthor")),
            Instant.parse(read(item,"createdAt")), Instant.parse(read(item,"updatedAt")), Long.parseLong(item.get("version").n()), Long.parseLong(item.get("contentRevision").n()), Recipe.Lifecycle.valueOf(read(item,"lifecycle")));
    }
}
