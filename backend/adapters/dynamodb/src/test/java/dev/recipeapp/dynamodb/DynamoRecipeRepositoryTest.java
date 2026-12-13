package dev.recipeapp.dynamodb;

import dev.recipeapp.application.*;
import dev.recipeapp.domain.Recipe;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import software.amazon.awssdk.auth.credentials.*;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;
import static dev.recipeapp.dynamodb.DynamoRecipeRepository.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="RECIPE_DYNAMODB_TESTS", matches="true")
class DynamoRecipeRepositoryTest {
    private static DynamoDbClient client;
    private static String table;
    private DynamoRecipeRepository repository;
    private String owner;

    @BeforeAll static void start() {
        table = "recipe-app-test-" + UUID.randomUUID();
        var endpoint = URI.create(System.getenv().getOrDefault("RECIPE_DYNAMODB_ENDPOINT", "http://127.0.0.1:8000"));
        if (!"http".equals(endpoint.getScheme()) || !List.of("127.0.0.1","localhost","::1","[::1]").contains(endpoint.getHost()))
            throw new IllegalArgumentException("Tests require DynamoDB Local");
        client = DynamoDbClient.builder().endpointOverride(endpoint)
            .region(Region.EU_SOUTH_2).credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("local","local")))
            .httpClientBuilder(UrlConnectionHttpClient.builder()).build();
        client.createTable(CreateTableRequest.builder().tableName(table).billingMode(BillingMode.PAY_PER_REQUEST)
            .attributeDefinitions(DynamoRecipeSchema.attributeDefinitions()).globalSecondaryIndexes(DynamoRecipeSchema.ownedRecipeIndex())
            .keySchema(KeySchemaElement.builder().attributeName("PK").keyType(KeyType.HASH).build(), KeySchemaElement.builder().attributeName("SK").keyType(KeyType.RANGE).build()).build());
        client.waiter().waitUntilTableExists(DescribeTableRequest.builder().tableName(table).build());
    }
    @AfterAll static void stop() {
        try { if (client != null && table != null) client.deleteTable(DeleteTableRequest.builder().tableName(table).build()); }
        finally { if (client != null) client.close(); }
    }
    @BeforeEach void setup() { repository = new DynamoRecipeRepository(client, table); owner = "test-" + UUID.randomUUID(); profile("ACTIVE"); }

    @Test void roundTripStoresTechnicalTextAndOwnershipMarkerAtomically() {
        var recipe = draft(UUID.randomUUID().toString());
        repository.create(recipe);
        assertEquals(recipe, repository.find(recipe.recipeId()).orElseThrow());
        assertFalse(item("USER#" + owner, "OWNED_RECIPE#" + recipe.recipeId()).isEmpty());
        assertEquals("DRAFT",item("RECIPE#" + recipe.recipeId(), "META").get("lifecycle").s());
    }
    @Test void missingAndInactiveAccountsNeverLeavePartialItems() {
        for (var state : List.of("MISSING", "DELETING", "DELETED")) {
            if (state.equals("MISSING")) client.deleteItem(DeleteItemRequest.builder().tableName(table).key(key("USER#" + owner,"PROFILE")).build());
            else profile(state);
            var recipe = draft(UUID.randomUUID().toString());
            var error = assertThrows(RecipeFailure.class, () -> repository.create(recipe));
            assertEquals(switch(state) { case "MISSING" -> RecipeFailure.Code.PROFILE_REQUIRED; case "DELETING" -> RecipeFailure.Code.ACCOUNT_DELETING; default -> RecipeFailure.Code.ACCOUNT_INACTIVE; }, error.code());
            assertNoItems(recipe.recipeId());
        }
    }
    @Test void profileChangeAfterParserIsCheckedInsideTransaction() {
        var id = UUID.randomUUID().toString();
        var service = new RecipeService(repository, text -> {
            profile("DELETING");
            return new RecipeTextParser.ParsedRecipe("title",List.of(),List.of());
        }, Clock.systemUTC(), () -> id);
        assertEquals(RecipeFailure.Code.ACCOUNT_DELETING, assertThrows(RecipeFailure.class, () -> service.createFromText(owner,"text",null)).code());
        assertNoItems(id);
    }
    @Test void duplicateMarkerCancelsRecipePut() {
        var recipe = draft(UUID.randomUUID().toString());
        client.putItem(PutItemRequest.builder().tableName(table).item(key("USER#" + owner,"OWNED_RECIPE#" + recipe.recipeId())).build());
        assertThrows(RecipeFailure.class, () -> repository.create(recipe));
        assertTrue(item("RECIPE#" + recipe.recipeId(),"META").isEmpty());
    }
    @Test void missingTableBecomesSanitizedStorageFailure() {
        var missing = new DynamoRecipeRepository(client, "missing-" + UUID.randomUUID());
        assertEquals(RecipeFailure.Code.STORAGE_UNAVAILABLE, assertThrows(RecipeFailure.class, () -> missing.find("id")).code());
    }
    @Test void realIndexPaginatesOwnedDraftsInDescendingTimeAndIdOrder() {
        var base = Instant.parse("2026-12-06T12:00:00Z");
        int pageSize = 20;
        int remainingRecipes = 3;
        int totalRecipes = pageSize + remainingRecipes;
        var createdIds = new ArrayList<String>();
        for (int i = 0; i < totalRecipes; i++) {
            String id = "list-" + i;
            repository.create(Recipe.draft(id, owner, "private text", "Title " + i,
                List.of(), List.of(), null, base.plusNanos(i)));
            createdIds.add(id);
        }
        var newestFirstIds = createdIds.reversed();
        var first = repository.list(owner, RecipeView.DRAFT, pageSize, null);
        assertEquals(newestFirstIds.subList(0, pageSize), first.items().stream().map(RecipeSummary::recipeId).toList());
        assertNotNull(first.nextCursor());
        var second = repository.list(owner, RecipeView.DRAFT, pageSize, first.nextCursor());
        assertEquals(remainingRecipes, second.items().size());
        assertEquals(newestFirstIds.subList(pageSize, totalRecipes), second.items().stream().map(RecipeSummary::recipeId).toList());
        assertNull(second.nextCursor());
        assertEquals(RecipeFailure.Code.VALIDATION_ERROR,
            assertThrows(RecipeFailure.class, () -> repository.list("another-owner", RecipeView.DRAFT, pageSize, first.nextCursor())).code());
        assertTrue(repository.list("another-owner", RecipeView.DRAFT, pageSize, null).items().isEmpty());
    }
    @Test void realIndexUsesRecipeIdAsTieBreakerAndCorrectlyOrdersZeroFractionInstants() {
        var time = Instant.parse("2026-12-06T12:00:00Z");
        int pageSize = 2;
        for (String id : List.of("a", "z")) repository.create(Recipe.draft(id, owner, "private text", "", List.of(), List.of(), null, time));
        repository.create(Recipe.draft("later", owner, "private text", "Later", List.of(), List.of(), null, time.plusMillis(1)));
        var page = repository.list(owner, RecipeView.DRAFT, pageSize, null);
        assertEquals(List.of("later", "z"), page.items().stream().map(RecipeSummary::recipeId).toList());
        assertEquals("a", repository.list(owner, RecipeView.DRAFT, pageSize, page.nextCursor()).items().getFirst().recipeId());
    }
    @Test void simultaneousEditorsHaveExactlyOneWinnerAndLeaveMarkerUnchanged() throws Exception {
        var initial = draft(UUID.randomUUID().toString()); repository.create(initial);
        var marker = item("USER#" + owner, "OWNED_RECIPE#" + initial.recipeId());
        var start = new java.util.concurrent.CountDownLatch(1);
        var editorTitles = List.of("Editor one", "Editor two");
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(editorTitles.size())) {
            var results = new ArrayList<java.util.concurrent.Future<String>>();
            for (String title : editorTitles) results.add(pool.submit(() -> {
                start.await();
                var changed = initial.edit(new Recipe.Content(title, initial.ingredients(), initial.steps(), initial.provenance()), false, initial.updatedAt().plusSeconds(1));
                try { repository.update(changed, initial.version(), Recipe.Lifecycle.DRAFT); return "OK"; }
                catch (RecipeFailure failure) { return failure.code().name(); }
            }));
            start.countDown();
            var outcomes = new ArrayList<String>();
            for (var result : results) outcomes.add(result.get());
            assertEquals(1, outcomes.stream().filter("OK"::equals).count());
            assertEquals(1, outcomes.stream().filter("VERSION_CONFLICT"::equals).count());
        }
        var stored = repository.find(initial.recipeId()).orElseThrow();
        assertEquals(initial.version() + 1, stored.version());
        assertEquals(initial.contentRevision() + 1, stored.contentRevision());
        assertEquals(initial.rawText(), stored.rawText());
        assertEquals(marker, item("USER#" + owner, "OWNED_RECIPE#" + initial.recipeId()));
    }

    @Test void accountTransitionAfterReadingCancelsUpdateWithoutPartialChanges() {
        var initial = draft(UUID.randomUUID().toString()); repository.create(initial);
        var changed = initial.edit(initial.content(), true, initial.updatedAt().plusSeconds(1));
        profile("DELETING");
        assertEquals(RecipeFailure.Code.ACCOUNT_DELETING,
            assertThrows(RecipeFailure.class, () -> repository.update(changed, initial.version(), Recipe.Lifecycle.DRAFT)).code());
        assertEquals(initial, repository.find(initial.recipeId()).orElseThrow());
    }

    @Test void confirmationMovesBetweenViewsAndSavedCursorCannotCrossViews() {
        int pageSize = 2;
        int remainingRecipes = 1;
        int totalRecipes = pageSize + remainingRecipes;
        for (int i = 0; i < totalRecipes; i++) {
            var initial = draft(UUID.randomUUID().toString()); repository.create(initial);
            repository.update(initial.edit(initial.content(), true, initial.updatedAt().plusSeconds(i + 1)), initial.version(), Recipe.Lifecycle.DRAFT);
        }
        assertTrue(repository.list(owner, RecipeView.DRAFT, pageSize, null).items().isEmpty());
        var first = repository.list(owner, RecipeView.PRIVATE, pageSize, null);
        assertEquals(pageSize, first.items().size()); assertNotNull(first.nextCursor());
        assertTrue(first.items().stream().allMatch(summary -> summary.state() == Recipe.Lifecycle.SAVED));
        assertEquals(remainingRecipes, repository.list(owner, RecipeView.PRIVATE, pageSize, first.nextCursor()).items().size());
        assertEquals(RecipeFailure.Code.VALIDATION_ERROR,
            assertThrows(RecipeFailure.class, () -> repository.list(owner, RecipeView.DRAFT, pageSize, first.nextCursor())).code());
    }

    private Recipe draft(String id) {
        var now = Instant.parse("2026-10-19T12:00:00Z");
        return Recipe.draft(id,owner,"private technical text","Soup",List.of(new Recipe.Ingredient("2 g salt","salt",new BigDecimal("2"),"g",null)),
            List.of(new Recipe.Step(1,"Mix")),new Recipe.Provenance(Recipe.SourceType.EXTERNAL,"https://example.org/recipe",null,"Author"),now);
    }
    private void profile(String status) {
        var fields = new HashMap<>(key("USER#" + owner,"PROFILE")); fields.put("status",s(status));
        client.putItem(PutItemRequest.builder().tableName(table).item(fields).build());
    }
    private Map<String,AttributeValue> item(String pk,String sk) { return client.getItem(GetItemRequest.builder().tableName(table).key(key(pk,sk)).consistentRead(true).build()).item(); }
    private void assertNoItems(String id) { assertTrue(item("RECIPE#" + id,"META").isEmpty()); assertTrue(item("USER#" + owner,"OWNED_RECIPE#" + id).isEmpty()); }
}
