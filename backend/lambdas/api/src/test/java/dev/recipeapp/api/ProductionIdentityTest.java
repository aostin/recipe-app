package dev.recipeapp.api;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.quarkus.test.junit.QuarkusTestProfile;
import org.junit.jupiter.api.Test;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@TestProfile(ProductionIdentityTest.Production.class)
class ProductionIdentityTest {
    public static class Production implements QuarkusTestProfile {
        public String getConfigProfile() { return "prod"; }
    }
    @Test void validDevelopmentHeaderCannotAuthenticateInProduction() {
        given().header("X-Dev-User","dev-user-a").get("/api/v1/me/recipes").then()
            .statusCode(401).contentType("application/problem+json").body("code",equalTo("UNAUTHENTICATED"));
        given().header("X-Dev-User","dev-user-a").get("/api/v1/me/recipes/absent").then()
            .statusCode(401).contentType("application/problem+json").body("code",equalTo("UNAUTHENTICATED"));
        given().header("X-Dev-User","dev-user-a").contentType("application/json").body("{\"text\":\"text\"}")
            .post("/api/v1/me/recipes/from-text").then().statusCode(401).body("code",equalTo("UNAUTHENTICATED"));
    }
}
