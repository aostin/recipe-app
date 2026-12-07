package dev.recipeapp.dynamodb;

import dev.recipeapp.application.RecipeView;
import dev.recipeapp.application.RecipeFailure;
import static dev.recipeapp.application.RecipeService.MAX_LIST_CURSOR_LENGTH;
import java.io.*;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

/** A versioned continuation position, never an authorization capability. */
final class RecipeListCursor {
    private static final int CURSOR_VERSION = 1;
    private static final int MAX_RECIPE_ID_LENGTH = 256;

    private static final String VISIBILITY = "PRIVATE";

    private RecipeListCursor() { }


    static Map<String, AttributeValue> decode(String token, String table, String owner, RecipeView view) {
        if (token == null) return Map.of();
        try {
            if (token.isEmpty() || token.length() > MAX_LIST_CURSOR_LENGTH || !token.matches("[A-Za-z0-9_-]+"))
                throw new IllegalArgumentException();
            byte[] bytes = Base64.getUrlDecoder().decode(token);
            if (!Base64.getUrlEncoder().withoutPadding().encodeToString(bytes).equals(token))
                throw new IllegalArgumentException();
            Position position;
            try (var input = new DataInputStream(new ByteArrayInputStream(bytes))) {
                if (input.readUnsignedByte() != CURSOR_VERSION || !input.readUTF().equals(table)
                        || !input.readUTF().equals(owner) || !input.readUTF().equals(view.name()))
                    throw new IllegalArgumentException();
                position = new Position(input.readUTF(), input.readUTF());
                if (input.read() != -1) throw new IllegalArgumentException();
            }
            validate(position);
            if (!Arrays.equals(bytes, payload(table, owner, view, position))) throw new IllegalArgumentException();
            return positionKey(owner, view, position);
        } catch (IOException | IllegalArgumentException invalid) {
            throw new RecipeFailure(RecipeFailure.Code.VALIDATION_ERROR);
        }
    }


    static String encode(Map<String, AttributeValue> lastKey, String table, String owner, RecipeView view) {
        if (lastKey == null || lastKey.isEmpty()) return null;
        try {
            String id = string(lastKey, "recipeId");
            var position = new Position(string(lastKey, "updatedAt"), id);
            validate(position);
            if (!string(lastKey, "ownerId").equals(owner) || !string(lastKey, "lifecycle").equals(view.lifecycle().name())
                    || !string(lastKey, "visibility").equals(VISIBILITY)
                    || !string(lastKey, "PK").equals("RECIPE#" + id) || !string(lastKey, "SK").equals("META"))
                throw new IllegalArgumentException();
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(payload(table, owner, view, position));
            if (token.length() > MAX_LIST_CURSOR_LENGTH) throw new IllegalArgumentException();
            return token;
        } catch (IOException | IllegalArgumentException invalid) {
            throw new RecipeFailure(RecipeFailure.Code.STORAGE_UNAVAILABLE);
        }
    }

    private static byte[] payload(String table, String owner, RecipeView view, Position position) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var output = new DataOutputStream(bytes)) {
            output.writeByte(CURSOR_VERSION);
            output.writeUTF(table);
            output.writeUTF(owner);
            output.writeUTF(view.name());
            output.writeUTF(position.updatedAt());
            output.writeUTF(position.recipeId());
        }
        return bytes.toByteArray();
    }

    private static void validate(Position position) {
        if (position.recipeId().isBlank() || position.recipeId().length() > MAX_RECIPE_ID_LENGTH)
            throw new IllegalArgumentException();
        try {
            if (!DynamoRecipeSchema.timestamp(Instant.parse(position.updatedAt())).equals(position.updatedAt()))
                throw new IllegalArgumentException();
        } catch (DateTimeException invalid) { throw new IllegalArgumentException(); }
    }

    private static Map<String, AttributeValue> positionKey(String owner, RecipeView view, Position position) {
        return Map.of("PK", DynamoRecipeRepository.s("RECIPE#" + position.recipeId()), "SK", DynamoRecipeRepository.s("META"),
            "ownerId", DynamoRecipeRepository.s(owner), "lifecycle", DynamoRecipeRepository.s(view.lifecycle().name()),
            "visibility", DynamoRecipeRepository.s(VISIBILITY), "updatedAt", DynamoRecipeRepository.s(position.updatedAt()),
            "recipeId", DynamoRecipeRepository.s(position.recipeId()));
    }

    private static String string(Map<String, AttributeValue> fields, String name) {
        var value = fields.get(name);
        if (value == null || value.s() == null || value.s().isBlank()) throw new IllegalArgumentException();
        return value.s();
    }

    private record Position(String updatedAt, String recipeId) { }
}
