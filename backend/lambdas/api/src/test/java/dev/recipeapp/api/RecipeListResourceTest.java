package dev.recipeapp.api;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.common.QuarkusTestResource;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
@QuarkusTestResource(value=LocalDynamoResource.class, restrictToAnnotatedClass=true)
@EnabledIfEnvironmentVariable(named="RECIPE_DYNAMODB_TESTS", matches="true")
class RecipeListResourceTest {
    @Test void listsOnlyOwnSummariesWithDefaultPaginationAndNoTechnicalContent() {
        var ids = new ArrayList<String>();
        for (int i = 0; i < 23; i++) ids.add(given().header("X-Dev-User", "dev-user-a").contentType("application/json")
            .body("{\"text\":\"Draft " + i + "\\nSECRET_TECHNICAL_TEXT\",\"source\":{\"type\":\"EXTERNAL\",\"sourceName\":\"Book\",\"sourceUrl\":\"https://example.com/private-source\"}}")
            .post("/api/v1/me/recipes/from-text").then().statusCode(201).extract().path("recipeId"));
        var first = given().header("X-Dev-User", "dev-user-a").get("/api/v1/me/recipes").then().statusCode(200)
            .header("Cache-Control", "no-store").body("items", hasSize(20), "nextCursor", not(emptyOrNullString()))
            .extract().response();
        assertFalse(first.asString().contains("SECRET_TECHNICAL_TEXT"));
        for (String field : List.of("rawText", "ingredients", "steps", "ownerId", "sourceUrl", "sourceAuthor"))
            assertFalse(first.jsonPath().getMap("items[0]").containsKey(field));
        first.then().body("items[0].sourceName", equalTo("Book"), "items[0].lifecycle", equalTo("DRAFT"), "items[0].visibility", equalTo("PRIVATE"));
        String cursor = first.jsonPath().getString("nextCursor");
        var second = given().header("X-Dev-User", "dev-user-a").queryParam("cursor", cursor)
            .get("/api/v1/me/recipes").then().statusCode(200).body("items", hasSize(3), "nextCursor", nullValue()).extract().response();
        var seen = new ArrayList<>(first.jsonPath().getList("items.recipeId", String.class));
        seen.addAll(second.jsonPath().getList("items.recipeId", String.class));
        assertEquals(23, seen.stream().distinct().count());
        assertTrue(seen.containsAll(ids));
        given().header("X-Dev-User", "dev-user-b").get("/api/v1/me/recipes").then().statusCode(200).body("items", empty(), "nextCursor", nullValue());
        given().header("X-Dev-User", "dev-user-b").queryParam("cursor", cursor).get("/api/v1/me/recipes")
            .then().statusCode(400).body("code", equalTo("VALIDATION_ERROR"));
    }

    @Test void rejectsInvalidViewsLimitsCursorsUnknownAndRepeatedQueryParameters() {
        for (String query : List.of("view=PRIVATE", "view=PUBLIC", "view=", "limit=0", "limit=51", "limit=-1", "limit=1.5",
                "limit=", "limit=9999999999999999999", "cursor=", "cursor=bad.token", "cursor=" + "a".repeat(2049),
                "ownerId=dev-user-b", "view=DRAFT&view=DRAFT", "limit=1&limit=2"))
            given().header("X-Dev-User", "dev-user-a").get("/api/v1/me/recipes?" + query).then()
                .statusCode(400).contentType("application/problem+json").body("code", equalTo("VALIDATION_ERROR"));
    }

    @Test void requiresDevelopmentIdentityForTheCollectionRoute() {
        given().get("/api/v1/me/recipes").then().statusCode(401).body("code", equalTo("UNAUTHENTICATED"));
        given().header("X-Dev-User", "unknown").get("/api/v1/me/recipes").then().statusCode(401);
    }
}
