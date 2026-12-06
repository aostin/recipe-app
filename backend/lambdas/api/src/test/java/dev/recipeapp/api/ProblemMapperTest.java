package dev.recipeapp.api;

import jakarta.ws.rs.NotAllowedException;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.NotSupportedException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProblemMapperTest {
    @Test void frameworkFailuresKeepTheirHttpStatus() {
        var mapper = new ProblemMapper();
        assertEquals(404, mapper.toResponse(new NotFoundException()).getStatus());
        assertEquals(405, mapper.toResponse(new NotAllowedException("GET")).getStatus());
        assertEquals(415, mapper.toResponse(new NotSupportedException()).getStatus());
    }
    @Test void unexpectedFailureNeverExposesItsMessage() {
        var response = new ProblemMapper().toResponse(new IllegalStateException("SECRET_RECIPE_TEXT"));
        assertEquals(500,response.getStatus());
        assertEquals("INTERNAL_ERROR",((ProblemMapper.Problem)response.getEntity()).code());
        assertFalse(response.getEntity().toString().contains("SECRET_RECIPE_TEXT"));
    }
}
