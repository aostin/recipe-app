package dev.recipeapp.api;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
class StatusResourceTest {
    @Test
    void respondsThroughLambdaHttpAdapter() {
        given().when().get("/api/v1/status").then()
            .statusCode(200)
            .contentType("application/json")
            .body("status", equalTo("UP"));
    }
}
