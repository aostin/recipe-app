package dev.recipeapp.dynamodb;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.util.List;
import software.amazon.awssdk.services.dynamodb.model.*;

/** Physical schema and sortable timestamps for the owned-recipe access pattern. */
public final class DynamoRecipeSchema {
    public static final String OWNED_RECIPE_INDEX = "GSI1";
    private static final DateTimeFormatter INDEX_TIMESTAMP = new DateTimeFormatterBuilder().appendInstant(9).toFormatter();

    private DynamoRecipeSchema() { }

    public static GlobalSecondaryIndex ownedRecipeIndex() {
        return GlobalSecondaryIndex.builder().indexName(OWNED_RECIPE_INDEX)
            .keySchema(key("ownerId", KeyType.HASH), key("lifecycle", KeyType.HASH), key("visibility", KeyType.HASH),
                key("updatedAt", KeyType.RANGE), key("recipeId", KeyType.RANGE))
            .projection(Projection.builder().projectionType(ProjectionType.KEYS_ONLY).build()).build();
    }

    public static List<AttributeDefinition> attributeDefinitions() {
        return List.of("PK", "SK", "ownerId", "lifecycle", "visibility", "updatedAt", "recipeId").stream()
            .map(name -> AttributeDefinition.builder().attributeName(name).attributeType(ScalarAttributeType.S).build()).toList();
    }

    public static String timestamp(Instant instant) { return INDEX_TIMESTAMP.format(instant); }

    private static KeySchemaElement key(String name, KeyType type) {
        return KeySchemaElement.builder().attributeName(name).keyType(type).build();
    }
}
