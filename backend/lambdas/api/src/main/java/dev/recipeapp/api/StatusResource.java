package dev.recipeapp.api;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/api/v1/status")
public class StatusResource {
    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public Status status() {
        return new Status("UP");
    }

    public record Status(String status) {}
}
