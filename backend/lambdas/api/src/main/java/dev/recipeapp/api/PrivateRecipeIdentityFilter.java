package dev.recipeapp.api;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.PreMatching;
import jakarta.ws.rs.ext.Provider;
import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;

@Provider
@PreMatching
@Priority(Priorities.AUTHENTICATION)
public final class PrivateRecipeIdentityFilter implements ContainerRequestFilter {
    public void filter(ContainerRequestContext context) {
        var path = context.getUriInfo().getPath();
        if (path.startsWith("/")) path = path.substring(1);
        if (path.equals("api/v1/me/recipes") || path.startsWith("api/v1/me/recipes/"))
            DevIdentity.require(context.getHeaderString("X-Dev-User"));
    }
}
