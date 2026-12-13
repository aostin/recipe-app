package dev.recipeapp.api;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.common.QuarkusTestResource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.util.List;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
@QuarkusTestResource(value=LocalDynamoResource.class, restrictToAnnotatedClass=true)
@EnabledIfEnvironmentVariable(named="RECIPE_DYNAMODB_TESTS", matches="true")
class RecipeEditResourceTest {
    private static final String COMPLETE = """
        {"title":"Soup","ingredients":[{"rawText":"salt","quantity":1.000,"name":null}],
         "steps":[{"order":1,"instruction":"Mix"}],"provenance":{"type":"ORIGINAL"}}
        """;
    private static final String PARTIAL = """
        {"title":"","ingredients":[{"rawText":""}],"steps":[{"order":1,"instruction":""}],"provenance":{"type":"ORIGINAL"}}
        """;
    private String create() {
        return given().header("X-Dev-User","dev-user-a").contentType("application/json").body("{\"text\":\"Soup\\nprivate raw text\"}")
            .post("/api/v1/me/recipes/from-text").then().statusCode(201).extract().header("Location");
    }
    @Test void partialSaveAtomicConfirmationSavedEditAndNoOpHaveCorrectRevisions() {
        String location = create();
        given().header("X-Dev-User","dev-user-a").header("If-Match","\"1\"").contentType("application/json").body(PARTIAL)
            .put(location).then().statusCode(200).header("ETag","\"2\"").header("Cache-Control","no-store")
            .body("lifecycle",equalTo("DRAFT"),"version",equalTo(2),"contentRevision",equalTo(2));
        given().header("X-Dev-User","dev-user-a").header("If-Match","\"2\"").contentType("application/json").body(COMPLETE)
            .post(location + "/confirm").then().statusCode(200).header("ETag","\"3\"")
            .body("lifecycle",equalTo("SAVED"),"contentRevision",equalTo(3),"rawText",nullValue());
        given().header("X-Dev-User","dev-user-a").header("If-Match","\"3\"").contentType("application/json").body(COMPLETE.replace("1.000", "1.0"))
            .put(location).then().statusCode(200).header("ETag","\"4\"").body("contentRevision",equalTo(3),"lifecycle",equalTo("SAVED"));
        given().header("X-Dev-User","dev-user-a").header("If-Match","\"4\"").contentType("application/json").body(COMPLETE)
            .post(location + "/confirm").then().statusCode(400).body("code",equalTo("VALIDATION_ERROR"));
        given().header("X-Dev-User","dev-user-a").header("If-Match","\"4\"").contentType("application/json").body(PARTIAL)
            .put(location).then().statusCode(400).body("code",equalTo("VALIDATION_ERROR"));
    }
    @Test void confirmedRecipeAppearsOnlyInSavedPrivateViewWithItsLifecycle() {
        String location = create();
        String id = location.substring(location.lastIndexOf('/') + 1);
        given().header("X-Dev-User","dev-user-a").header("If-Match","\"1\"").contentType("application/json").body(COMPLETE)
            .post(location + "/confirm").then().statusCode(200);
        given().header("X-Dev-User","dev-user-a").queryParam("view","PRIVATE").get("/api/v1/me/recipes").then()
            .statusCode(200).body("items.recipeId",hasItem(id),"items.lifecycle",everyItem(equalTo("SAVED")));
        given().header("X-Dev-User","dev-user-a").queryParam("view","DRAFT").get("/api/v1/me/recipes").then()
            .statusCode(200).body("items.recipeId",not(hasItem(id)),"items.lifecycle",everyItem(equalTo("DRAFT")));
    }

    @Test void onlyOneStrongQuotedPositiveLongHeaderIsAccepted() {
        String location = create();
        for (String header : List.of("1", "W/\"1\"", "*", "\"0\"", "\"-1\"", "\"01\"", "\"1\",\"2\"", "\"9223372036854775808\""))
            given().header("X-Dev-User","dev-user-a").header("If-Match",header).contentType("application/json").body(COMPLETE)
                .put(location).then().statusCode(400).body("code",equalTo("VALIDATION_ERROR"));
        given().header("X-Dev-User","dev-user-a").contentType("application/json").body(COMPLETE)
            .put(location).then().statusCode(400);
        given().header("X-Dev-User","dev-user-a").headers("If-Match", "\"1\"", "If-Match", "\"1\"").contentType("application/json").body(COMPLETE)
            .put(location).then().statusCode(400);
    }
    @Test void staleOwnedVersionsConflictButForeignAndMissingRecipesStayIndistinguishable() {
        String location = create();
        given().header("X-Dev-User","dev-user-a").header("If-Match","\"2\"").contentType("application/json").body(COMPLETE)
            .put(location).then().statusCode(409).body("code",equalTo("VERSION_CONFLICT"));
        for (String path : List.of(location, "/api/v1/me/recipes/absent"))
            given().header("X-Dev-User","dev-user-b").header("If-Match","\"999\"").contentType("application/json").body(COMPLETE)
                .post(path + "/confirm").then().statusCode(404).body("code",equalTo("NOT_FOUND"));
    }
    @Test void strictReplacementShapeRowOrderQuantityAndMinimumSavedContentAreValidated() {
        String location = create();
        for (String body : List.of("{}", "null", COMPLETE.replace("\"title\":\"Soup\",", ""),
                COMPLETE.replace("\"title\":\"Soup\"", "\"title\":null"), COMPLETE.replace("\"title\":\"Soup\"", "\"title\":\"Soup\",\"ownerId\":\"other\""),
                COMPLETE.replace("\"rawText\":\"salt\"", "\"rawText\":\"salt\",\"unknown\":1"), COMPLETE.replace("\"order\":1", "\"order\":2"),
                COMPLETE.replace("1.000", "0.0001"), COMPLETE.replace("1.000", "1.00000000000000000001"), COMPLETE.replace("1.000", "\"1\"")))
            given().header("X-Dev-User","dev-user-a").header("If-Match","\"1\"").contentType("application/json").body(body)
                .put(location).then().statusCode(400).body("code",equalTo("VALIDATION_ERROR"));
        given().header("X-Dev-User","dev-user-a").header("If-Match","\"1\"").contentType("application/json").body(PARTIAL)
            .post(location + "/confirm").then().statusCode(400);
    }
    @Test void provenanceOnlyAndLifecycleOnlyLeaveCulinaryRevisionUnchangedAndNullClearsMetadata() {
        String location = create();
        String source = COMPLETE.replace("\"type\":\"ORIGINAL\"", "\"type\":\"EXTERNAL\",\"sourceName\":\"Author\"");
        given().header("X-Dev-User","dev-user-a").header("If-Match","\"1\"").contentType("application/json").body(source)
            .put(location).then().statusCode(200).body("contentRevision",equalTo(2));
        given().header("X-Dev-User","dev-user-a").header("If-Match","\"2\"").contentType("application/json").body(source.replace("\"Author\"","null"))
            .put(location).then().statusCode(200).body("contentRevision",equalTo(2),"provenance.sourceName",nullValue());
        given().header("X-Dev-User","dev-user-a").header("If-Match","\"3\"").contentType("application/json").body(source)
            .post(location + "/confirm").then().statusCode(200).body("contentRevision",equalTo(2),"lifecycle",equalTo("SAVED"));
    }
}
