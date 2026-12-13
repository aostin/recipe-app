package dev.recipeapp.dynamodb;

import dev.recipeapp.application.RecipeView;
import dev.recipeapp.application.RecipeFailure;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;
import static dev.recipeapp.dynamodb.DynamoRecipeRepository.s;
import static dev.recipeapp.dynamodb.RecipeListCursorTest.*;
import static org.junit.jupiter.api.Assertions.*;

class DynamoRecipeListingTest {
    @Test void usesOneBoundedIndexQueryAndStrongAllowlistedReadsIncludingEmptyTitles() {
        var queries = new ArrayList<QueryRequest>();
        var reads = new ArrayList<GetItemRequest>();
        var candidate = position("owner", "id", TIME);
        var client = client(request -> {
            if (request instanceof QueryRequest query) { queries.add(query); return QueryResponse.builder().items(candidate).build(); }
            var get = (GetItemRequest) request; reads.add(get);
            return GetItemResponse.builder().item(canonical("owner", "id", TIME, "")).build();
        });
        var page = new DynamoRecipeRepository(client, "table").list("owner", RecipeView.DRAFT, 20, null);
        assertEquals(1, page.items().size()); assertEquals("", page.items().getFirst().title());
        assertEquals(1, queries.size()); assertEquals(20, queries.getFirst().limit());
        assertFalse(queries.getFirst().scanIndexForward()); assertEquals("GSI1", queries.getFirst().indexName());
        assertEquals(s("owner"), queries.getFirst().expressionAttributeValues().get(":owner"));
        assertEquals(1, reads.size()); assertTrue(reads.getFirst().consistentRead());
        assertFalse(reads.getFirst().expressionAttributeNames().containsValue("rawText"));
        assertFalse(reads.getFirst().expressionAttributeNames().containsValue("ingredients"));
        assertFalse(reads.getFirst().expressionAttributeNames().containsValue("steps"));
    }

    @Test void filteredEmptyPagePreservesContinuationAndNeverRefills() {
        var candidates = new ArrayList<Map<String, AttributeValue>>();
        for (String id : List.of("foreign", "saved", "public", "time", "identity", "deleted")) candidates.add(position("owner", id, TIME));
        var queries = new AtomicInteger();
        var client = client(request -> {
            if (request instanceof QueryRequest) {
                queries.incrementAndGet();
                return QueryResponse.builder().items(candidates).lastEvaluatedKey(candidates.getLast()).build();
            }
            String id = ((GetItemRequest) request).key().get("PK").s().substring("RECIPE#".length());
            var item = new HashMap<>(canonical("owner", id, TIME, "title"));
            switch (id) {
                case "foreign" -> item.put("ownerId", s("stranger"));
                case "saved" -> item.put("lifecycle", s("SAVED"));
                case "public" -> item.put("visibility", s("PUBLIC"));
                case "time" -> item.put("updatedAt", s("2026-12-06T12:00:01.000000000Z"));
                case "identity" -> item.put("recipeId", s("different"));
                case "deleted" -> item.clear();
                default -> throw new AssertionError();
            }
            return GetItemResponse.builder().item(item).build();
        });
        var page = new DynamoRecipeRepository(client, "table").list("owner", RecipeView.DRAFT, 20, null);
        assertTrue(page.items().isEmpty()); assertNotNull(page.nextCursor()); assertEquals(1, queries.get());
        assertEquals(candidates.getLast(), RecipeListCursor.decode(page.nextCursor(), "table", "owner", RecipeView.DRAFT));
    }

    @Test void foreignIndexCandidatesAreIgnoredBeforeCanonicalReads() {
        var client = client(request -> {
            assertInstanceOf(QueryRequest.class, request);
            return QueryResponse.builder().items(position("stranger", "id", TIME)).build();
        });
        assertTrue(new DynamoRecipeRepository(client, "table").list("owner", RecipeView.DRAFT, 20, null).items().isEmpty());
    }

    @Test void malformedOwnedCandidatesFailBeforeAnyCanonicalRead() {
        for (String field : List.of("PK", "SK", "lifecycle", "visibility", "updatedAt")) {
            var candidate = new HashMap<>(position("owner", "id", TIME));
            candidate.put(field, s("malformed"));
            var client = client(request -> {
                assertInstanceOf(QueryRequest.class, request, "Malformed candidates must not reach canonical reads");
                return QueryResponse.builder().items(candidate).build();
            });
            var error = assertThrows(RecipeFailure.class,
                () -> new DynamoRecipeRepository(client, "table").list("owner", RecipeView.DRAFT, 20, null));
            assertEquals(RecipeFailure.Code.STORAGE_UNAVAILABLE, error.code(), field);
        }
    }

    @Test void malformedCurrentSummariesAreRejectedRatherThanReturnedPartially() {
        for (String field : List.of("provenance", "title", "createdAt")) {
            var current = new HashMap<>(canonical("owner", "id", TIME, "title"));
            current.remove(field);
            var client = client(request -> request instanceof QueryRequest
                ? QueryResponse.builder().items(position("owner", "id", TIME)).build()
                : GetItemResponse.builder().item(current).build());
            var error = assertThrows(RecipeFailure.class,
                () -> new DynamoRecipeRepository(client, "table").list("owner", RecipeView.DRAFT, 20, null));
            assertEquals(RecipeFailure.Code.STORAGE_UNAVAILABLE, error.code(), field);
        }
    }

    @Test void rejectsBadCursorWithoutAnySdkCallAndSanitizesStorageFailures() {
        var untouched = client(request -> { throw new AssertionError("Invalid cursor reached storage"); });
        assertEquals(RecipeFailure.Code.VALIDATION_ERROR,
            assertThrows(RecipeFailure.class, () -> new DynamoRecipeRepository(untouched, "table").list("owner", RecipeView.DRAFT, 20, "bad.token")).code());
        var failed = client(request -> { throw DynamoDbException.builder().message("private SDK diagnostic").build(); });
        var error = assertThrows(RecipeFailure.class, () -> new DynamoRecipeRepository(failed, "table").list("owner", RecipeView.DRAFT, 20, null));
        assertEquals(RecipeFailure.Code.STORAGE_UNAVAILABLE, error.code());
        assertFalse(error.getMessage().contains("private"));
    }

    private static Map<String, AttributeValue> canonical(String owner, String id, String time, String title) {
        var fields = new HashMap<>(position(owner, id, time));
        fields.put("entityType", s("RECIPE")); fields.put("title", s(title)); fields.put("createdAt", s(time));
        fields.put("provenance", AttributeValue.builder().m(Map.of("type", s("ORIGINAL"))).build());
        fields.put("rawText", s("Never returned by the summary boundary"));
        return fields;
    }

    private static DynamoDbClient client(Function<Object, Object> respond) {
        return (DynamoDbClient) Proxy.newProxyInstance(DynamoDbClient.class.getClassLoader(), new Class<?>[]{DynamoDbClient.class},
            (proxy, method, args) -> {
                if (method.getName().equals("query") || method.getName().equals("getItem")) return respond.apply(args[0]);
                throw new AssertionError("Unexpected operation: " + method.getName());
            });
    }
}
