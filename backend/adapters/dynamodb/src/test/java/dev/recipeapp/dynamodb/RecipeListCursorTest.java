package dev.recipeapp.dynamodb;

import dev.recipeapp.application.RecipeFailure;
import dev.recipeapp.application.RecipeView;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import static dev.recipeapp.dynamodb.DynamoRecipeRepository.s;
import static org.junit.jupiter.api.Assertions.*;

class RecipeListCursorTest {
    static final String TIME = "2026-12-06T12:00:00.123456789Z";

    @Test void roundTripBindsPositionToTableActorAndDraftView() {
        var key = position("owner", "id", TIME);
        String token = RecipeListCursor.encode(key, "table", "owner", RecipeView.DRAFT);
        assertTrue(token.matches("[A-Za-z0-9_-]+"));
        assertEquals(key, RecipeListCursor.decode(token, "table", "owner", RecipeView.DRAFT));
        invalid(token, "another-table", "owner");
        invalid(token, "table", "stranger");
        assertTrue(RecipeListCursor.decode(null, "table", "owner", RecipeView.DRAFT).isEmpty());
        assertNull(RecipeListCursor.encode(Map.of(), "table", "owner", RecipeView.DRAFT));
    }

    @Test void rejectsMalformedVersionsViewsDatesEncodingAndTrailingBytes() throws Exception {
        for (String token : List.of("", " ", "not.a.cursor", "x".repeat(2049), "AA=", "A")) invalid(token, "table", "owner");
        invalid(token(2, "DRAFT", TIME, "id", false), "table", "owner");
        invalid(token(1, "PUBLIC", TIME, "id", false), "table", "owner");
        invalid(token(1, "DRAFT", "2026-12-06T12:00:00Z", "id", false), "table", "owner");
        invalid(token(1, "DRAFT", TIME, " ", false), "table", "owner");
        invalid(token(1, "DRAFT", TIME, "id", true), "table", "owner");
        invalid(token(1, "DRAFT", TIME, "x".repeat(257), false), "table", "owner");
    }

    @Test void refusesToEncodeMalformedOrForeignStorageKeys() {
        var key = new HashMap<>(position("stranger", "id", TIME));
        assertEquals(RecipeFailure.Code.STORAGE_UNAVAILABLE,
            assertThrows(RecipeFailure.class, () -> RecipeListCursor.encode(key, "table", "owner", RecipeView.DRAFT)).code());
    }

    static Map<String, AttributeValue> position(String owner, String id, String time) {
        return Map.of("PK", s("RECIPE#" + id), "SK", s("META"), "ownerId", s(owner),
            "lifecycle", s("DRAFT"), "visibility", s("PRIVATE"), "updatedAt", s(time), "recipeId", s(id));
    }

    private static void invalid(String token, String table, String owner) {
        assertEquals(RecipeFailure.Code.VALIDATION_ERROR,
            assertThrows(RecipeFailure.class, () -> RecipeListCursor.decode(token, table, owner, RecipeView.DRAFT)).code());
    }

    private static String token(int version, String view, String time, String id, boolean trailing) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var output = new DataOutputStream(bytes)) {
            output.writeByte(version); output.writeUTF("table"); output.writeUTF("owner");
            output.writeUTF(view); output.writeUTF(time); output.writeUTF(id);
            if (trailing) output.writeByte(0);
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
    }
}
