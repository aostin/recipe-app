package dev.recipeapp.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import dev.recipeapp.application.RecipeFailure;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import java.util.UUID;
import static dev.recipeapp.application.RecipeFailure.Code.*;

@Provider
public class ProblemMapper implements ExceptionMapper<Throwable> {
    public Response toResponse(Throwable failure) {
        int frameworkStatus = failure instanceof WebApplicationException web ? web.getResponse().getStatus() : 0;
        var code = failure instanceof RecipeFailure problem ? problem.code()
            : frameworkStatus == 404 ? NOT_FOUND : frameworkStatus == 401 ? UNAUTHENTICATED
            : frameworkStatus >= 400 && frameworkStatus < 500 || failure instanceof JsonProcessingException ? VALIDATION_ERROR : INTERNAL_ERROR;
        int status = switch (code) {
            case VALIDATION_ERROR -> 400;
            case UNAUTHENTICATED -> 401;
            case NOT_FOUND -> 404;
            case PROFILE_REQUIRED, ACCOUNT_DELETING, ACCOUNT_INACTIVE, VERSION_CONFLICT -> 409;
            case STORAGE_UNAVAILABLE -> 503;
            case INTERNAL_ERROR -> 500;
        };
        if (frameworkStatus >= 400 && frameworkStatus < 500) status = frameworkStatus;
        String title = switch (status) {
            case 400 -> "Invalid request"; case 401 -> "Authentication required"; case 404 -> "Recipe not found";
            case 405 -> "Method not allowed"; case 415 -> "Unsupported media type";
            case 409 -> code == VERSION_CONFLICT ? "Recipe version conflict" : "Account unavailable"; case 503 -> "Storage unavailable"; default -> status < 500 ? "Invalid request" : "Internal error";
        };
        var response = Response.status(status).type("application/problem+json")
            .entity(new Problem("about:blank", title, status, code.name(), title, UUID.randomUUID().toString()));
        if (failure instanceof WebApplicationException web && web.getResponse().getHeaderString("Allow") != null)
            response.header("Allow", web.getResponse().getHeaderString("Allow"));
        return response.build();
    }
    public record Problem(String type, String title, int status, String code, String detail, String traceId) { }
}
