package dev.recipeapp.api;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.common.QuarkusTestResource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.util.List;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
@QuarkusTestResource(value=LocalDynamoResource.class, restrictToAnnotatedClass=true)
@EnabledIfEnvironmentVariable(named="RECIPE_DYNAMODB_TESTS", matches="true")
class RecipeResourceTest {
    @Test void omittedSourceDefaultsToOriginal() {
        given().header("X-Dev-User","dev-user-a").contentType("application/json")
            .body("{\"text\":\"Plain draft\"}").post("/api/v1/me/recipes/from-text").then()
            .statusCode(201).body("provenance.type",equalTo("ORIGINAL"));
    }
    @Test void createAndReadPrivateDraftWithoutTechnicalTextLeak() {
        var created = given().header("X-Dev-User","dev-user-a").contentType("application/json")
            .body("{\"text\":\"Soup\\nPRIVATE_TECHNICAL_TEXT\",\"source\":{\"type\":\"EXTERNAL\",\"sourceAuthor\":\"Author\"}}")
            .post("/api/v1/me/recipes/from-text").then().statusCode(201).header("ETag","\"1\"")
            .body("ownerId",equalTo("dev-user-a"),"title",equalTo("Soup"),"lifecycle",equalTo("DRAFT"),"visibility",equalTo("PRIVATE"),"version",equalTo(1),"contentRevision",equalTo(1),"ingredients",empty(),"steps",empty(),"provenance.type",equalTo("EXTERNAL"),"provenance.sourceAuthor",equalTo("Author"))
            .extract().response();
        assertFalse(created.asString().contains("PRIVATE_TECHNICAL_TEXT"));
        assertFalse(created.jsonPath().getMap("$").containsKey("rawText"));
        assertFalse(created.jsonPath().getMap("provenance").containsKey("sourceUrl"));
        var location = created.header("Location");
        assertTrue(location.endsWith("/api/v1/me/recipes/" + created.jsonPath().getString("recipeId")));
        var found = given().header("X-Dev-User","dev-user-a").get(location).then().statusCode(200).header("ETag","\"1\"").extract().response();
        assertEquals(created.jsonPath().getMap("$"),found.jsonPath().getMap("$"));
        given().header("X-Dev-User","dev-user-b").get(location).then().statusCode(404).contentType("application/problem+json").body("code",equalTo("NOT_FOUND"));
        given().header("X-Dev-User","dev-user-b").get("/api/v1/me/recipes/absent").then().statusCode(404).body("code",equalTo("NOT_FOUND"));
    }
    @Test void noActorOrUnknownActorIsUnauthorized() {
        given().get("/api/v1/me/recipes/absent").then().statusCode(401).contentType("application/problem+json").body("code",equalTo("UNAUTHENTICATED"));
        given().header("X-Dev-User","someone").contentType("application/json").body("{\"text\":\"text\"}").post("/api/v1/me/recipes/from-text").then().statusCode(401);
    }
    @Test void rejectsInvalidAndUnknownFieldsWithSafeProblemDetails() {
        for (String body : List.of("","null","{}","{","{\"text\":null}","{\"text\":42}","{\"text\":\" \"}",
            "{\"text\":\"text\",\"ownerId\":\"dev-user-b\"}","{\"text\":\"text\",\"visibility\":\"PUBLIC\"}",
            "{\"text\":\"text\",\"source\":null}","{\"text\":\"text\",\"source\":{}}",
            "{\"text\":\"text\",\"source\":{\"type\":null}}","{\"text\":\"text\",\"source\":{\"type\":\"INTERNAL_COPY\"}}",
            "{\"text\":\"text\",\"source\":{\"type\":\"ORIGINAL\",\"ownerId\":\"bad\"}}",
            "{\"text\":\"text\",\"source\":{\"type\":\"EXTERNAL\",\"sourceUrl\":\"file:///tmp/private\"}}",
            "{\"text\":\"" + "a".repeat(20_001) + "\"}")) {
            given().header("X-Dev-User","dev-user-a").contentType("application/json").body(body)
                .post("/api/v1/me/recipes/from-text").then().statusCode(400).contentType("application/problem+json")
                .body("type",equalTo("about:blank"),"status",equalTo(400),"code",equalTo("VALIDATION_ERROR"),"traceId",not(emptyOrNullString()));
        }
    }
}
