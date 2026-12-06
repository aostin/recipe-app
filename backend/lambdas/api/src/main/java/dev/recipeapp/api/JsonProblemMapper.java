package dev.recipeapp.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.annotation.Priority;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider @Priority(1)
public final class JsonProblemMapper implements ExceptionMapper<JsonProcessingException> {
    public Response toResponse(JsonProcessingException failure) { return new ProblemMapper().toResponse(failure); }
}
