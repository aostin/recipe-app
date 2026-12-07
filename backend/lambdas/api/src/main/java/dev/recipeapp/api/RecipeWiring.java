package dev.recipeapp.api;

import dev.recipeapp.application.RecipeView;
import dev.recipeapp.application.RecipeService;
import dev.recipeapp.application.RecipeTextParser;
import dev.recipeapp.application.RecipeRepository;
import dev.recipeapp.application.RecipeFailure;
import dev.recipeapp.domain.Recipe;
import dev.recipeapp.dynamodb.DynamoRecipeRepository;
import io.quarkus.runtime.configuration.ConfigUtils;
import io.quarkus.runtime.LaunchMode;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.annotation.PreDestroy;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.Optional;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

@ApplicationScoped
public class RecipeWiring {
    private static final Duration DYNAMODB_CONNECTION_TIMEOUT = Duration.ofSeconds(2);
    private static final Duration DYNAMODB_SOCKET_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration DYNAMODB_API_CALL_TIMEOUT = Duration.ofSeconds(10);
    @ConfigProperty(name="recipe.dynamodb.endpoint", defaultValue="http://127.0.0.1:8000") String endpoint;
    @ConfigProperty(name="recipe.dynamodb.table", defaultValue="recipe-app-local") String table;
    @ConfigProperty(name="recipe.dynamodb.region", defaultValue="eu-south-2") String region;
    private DynamoDbClient client;

    @Produces @jakarta.inject.Singleton
    public RecipeService service() {
        // This feature is local only: neither a cloud credential chain nor a model is used.
        var profiles = ConfigUtils.getProfiles();
        if (!DevIdentity.developmentRuntime(LaunchMode.current(), profiles)) {
            RecipeRepository unavailable = new RecipeRepository() {
                private RecipeFailure denied() { return new RecipeFailure(RecipeFailure.Code.UNAUTHENTICATED); }
                public AccountState accountState(String owner) { throw denied(); }
                public void create(Recipe recipe) { throw denied(); }
                public void update(Recipe recipe, long expectedVersion, Recipe.Lifecycle state) { throw denied(); }
                public Optional<Recipe> find(String id) { throw denied(); }
                public dev.recipeapp.application.RecipePage list(String owner, RecipeView view, int limit, String cursor) { throw denied(); }
            };
            return new RecipeService(unavailable, text -> { throw new RecipeFailure(RecipeFailure.Code.UNAUTHENTICATED); },
                Clock.systemUTC(), () -> UUID.randomUUID().toString());
        }
        var uri = URI.create(endpoint);
        if (!List.of("127.0.0.1", "localhost", "::1", "[::1]").contains(uri.getHost())
                || !"http".equals(uri.getScheme()))
            throw new IllegalStateException("DynamoDB endpoint must be a local HTTP endpoint");
        client = DynamoDbClient.builder().endpointOverride(uri).region(Region.of(region))
            .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("local", "local")))
            .httpClientBuilder(UrlConnectionHttpClient.builder().connectionTimeout(DYNAMODB_CONNECTION_TIMEOUT).socketTimeout(DYNAMODB_SOCKET_TIMEOUT))
            .overrideConfiguration(config -> config.apiCallTimeout(DYNAMODB_API_CALL_TIMEOUT))
            .build();
        RecipeTextParser fake = text -> new RecipeTextParser.ParsedRecipe(fakeTitle(text), List.of(), List.of());
        return new RecipeService(new DynamoRecipeRepository(client, table), fake, Clock.systemUTC(), () -> UUID.randomUUID().toString());
    }

    @PreDestroy void close() { if (client != null) client.close(); }

    static String fakeTitle(String text) {
        var firstLine = text.lines().findFirst().orElse("");
        int end = firstLine.offsetByCodePoints(0, Math.min(Recipe.MAX_TITLE_CODE_POINTS, firstLine.codePointCount(0, firstLine.length())));
        return firstLine.substring(0, end);
    }
}
