package dev.recipeapp.api;

import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import java.net.URI;
import java.util.*;
import software.amazon.awssdk.auth.credentials.*;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

public class LocalDynamoResource implements QuarkusTestResourceLifecycleManager {
    private DynamoDbClient client;
    private String table;
    public Map<String,String> start() {
        table = "recipe-app-http-test-" + UUID.randomUUID();
        String endpoint = System.getenv().getOrDefault("RECIPE_DYNAMODB_ENDPOINT","http://127.0.0.1:8000");
        var uri = URI.create(endpoint);
        if (!"http".equals(uri.getScheme()) || !List.of("127.0.0.1","localhost","::1","[::1]").contains(uri.getHost()))
            throw new IllegalArgumentException("Tests require DynamoDB Local");
        client = DynamoDbClient.builder().endpointOverride(URI.create(endpoint)).region(Region.EU_SOUTH_2)
            .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("local","local")))
            .httpClientBuilder(UrlConnectionHttpClient.builder()).build();
        client.createTable(CreateTableRequest.builder().tableName(table).billingMode(BillingMode.PAY_PER_REQUEST)
            .attributeDefinitions(AttributeDefinition.builder().attributeName("PK").attributeType(ScalarAttributeType.S).build(),AttributeDefinition.builder().attributeName("SK").attributeType(ScalarAttributeType.S).build())
            .keySchema(KeySchemaElement.builder().attributeName("PK").keyType(KeyType.HASH).build(),KeySchemaElement.builder().attributeName("SK").keyType(KeyType.RANGE).build()).build());
        client.waiter().waitUntilTableExists(DescribeTableRequest.builder().tableName(table).build());
        for (String actor : List.of("dev-user-a","dev-user-b"))
            client.putItem(PutItemRequest.builder().tableName(table).item(Map.of("PK",s("USER#" + actor),"SK",s("PROFILE"),"status",s("ACTIVE"))).build());
        return Map.of("recipe.dynamodb.table",table,"recipe.dynamodb.endpoint",endpoint,"recipe.dynamodb.region","eu-south-2");
    }
    public void stop() {
        try { if (client != null && table != null) client.deleteTable(DeleteTableRequest.builder().tableName(table).build()); }
        finally { if (client != null) client.close(); }
    }
    private static AttributeValue s(String value) { return AttributeValue.builder().s(value).build(); }
}
