package dev.recipeapp.api;

import com.fasterxml.jackson.databind.JsonNode;
import dev.recipeapp.application.RecipeFailure;
import dev.recipeapp.application.RecipeService;
import dev.recipeapp.domain.Recipe;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import static dev.recipeapp.application.RecipeFailure.Code.VALIDATION_ERROR;

@Path("/api/v1/me/recipes")
@Produces(MediaType.APPLICATION_JSON)
public class RecipeResource {
    @Inject RecipeService service;

    @POST @Path("/from-text") @Consumes(MediaType.APPLICATION_JSON)
    public Response create(@HeaderParam("X-Dev-User") String actor, JsonNode input) {
        DevIdentity.require(actor);
        fields(input, Set.of("text", "source"));
        var text = string(input, "text", true);
        Recipe.Provenance source = Recipe.Provenance.original();
        if (input.has("source")) {
            var node = input.get("source");
            fields(node, Set.of("type", "sourceUrl", "sourceName", "sourceAuthor"));
            try {
                source = new Recipe.Provenance(Recipe.SourceType.valueOf(string(node,"type",true)),
                    string(node,"sourceUrl",false), string(node,"sourceName",false), string(node,"sourceAuthor",false));
            } catch (IllegalArgumentException | NullPointerException invalid) { throw new RecipeFailure(VALIDATION_ERROR); }
        }
        var recipe = service.createFromText(actor, text, source);
        return Response.created(URI.create("/api/v1/me/recipes/" + recipe.recipeId()))
            .tag(Long.toString(recipe.version())).entity(detail(recipe)).build();
    }

    @GET @Path("/{recipeId}")
    public Response get(@HeaderParam("X-Dev-User") String actor, @PathParam("recipeId") String id) {
        var recipe = service.get(DevIdentity.require(actor), id);
        return Response.ok(detail(recipe)).tag(Long.toString(recipe.version())).build();
    }

    private static void fields(JsonNode node, Set<String> allowed) {
        if (node == null || !node.isObject()) throw new RecipeFailure(VALIDATION_ERROR);
        var names = node.fieldNames();
        while (names.hasNext()) if (!allowed.contains(names.next())) throw new RecipeFailure(VALIDATION_ERROR);
    }
    private static String string(JsonNode node, String key, boolean required) {
        if (!node.has(key)) { if (required) throw new RecipeFailure(VALIDATION_ERROR); return null; }
        if (!node.get(key).isTextual()) throw new RecipeFailure(VALIDATION_ERROR);
        return node.get(key).textValue();
    }
    private static void optional(Map<String, Object> fields, String key, Object value) { if (value != null) fields.put(key,value); }

    private static Map<String, Object> detail(Recipe recipe) {
        var detail = new LinkedHashMap<String, Object>();
        detail.put("recipeId", recipe.recipeId()); detail.put("ownerId", recipe.ownerId());
        detail.put("lifecycle", recipe.lifecycle()); detail.put("visibility", recipe.visibility()); detail.put("title", recipe.title());
        detail.put("ingredients", recipe.ingredients().stream().map(ingredient -> {
            var fields = new LinkedHashMap<String,Object>(); fields.put("rawText",ingredient.rawText());
            optional(fields,"name",ingredient.name()); optional(fields,"quantity",ingredient.quantity());
            optional(fields,"unit",ingredient.unit()); optional(fields,"notes",ingredient.notes()); return fields;
        }).toList());
        detail.put("steps",recipe.steps());
        var source = new LinkedHashMap<String,Object>(); source.put("type",recipe.provenance().type().name());
        optional(source,"sourceUrl",recipe.provenance().sourceUrl()); optional(source,"sourceName",recipe.provenance().sourceName()); optional(source,"sourceAuthor",recipe.provenance().sourceAuthor());
        detail.put("provenance",source);
        detail.put("createdAt",recipe.createdAt().toString()); detail.put("updatedAt",recipe.updatedAt().toString());
        detail.put("version",recipe.version()); detail.put("contentRevision",recipe.contentRevision());
        return detail;
    }
}
