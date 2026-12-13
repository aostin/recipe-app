package dev.recipeapp.api;

import com.fasterxml.jackson.databind.JsonNode;
import dev.recipeapp.application.RecipeFailure;
import dev.recipeapp.application.RecipeService;
import dev.recipeapp.domain.Recipe;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.core.HttpHeaders;
import java.util.ArrayList;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import dev.recipeapp.application.RecipeSummary;
import static dev.recipeapp.application.RecipeFailure.Code.VALIDATION_ERROR;

@Path("/api/v1/me/recipes")
@Produces(MediaType.APPLICATION_JSON)
public class RecipeResource {
    @Inject RecipeService service;

    @GET
    public Response list(@HeaderParam("X-Dev-User") String actor, @Context UriInfo uri) {
        String owner = DevIdentity.require(actor);
        var parameters = uri.getQueryParameters();
        if (!Set.of("view", "limit", "cursor").containsAll(parameters.keySet())
                || parameters.values().stream().anyMatch(values -> values.size() != 1))
            throw new RecipeFailure(VALIDATION_ERROR);
        // Read the decoded map directly: @QueryParam converts an explicit empty value to null.
        String view = parameters.getFirst("view");
        String limit = parameters.getFirst("limit");
        String cursor = parameters.getFirst("cursor");
        Integer pageSize = null;
        if (limit != null) {
            try {
                if (!limit.matches("[0-9]+")) throw new NumberFormatException();
                pageSize = Integer.valueOf(limit);
            } catch (NumberFormatException invalid) { throw new RecipeFailure(VALIDATION_ERROR); }
        }
        var page = service.listRecipes(owner, view, pageSize, cursor);
        var body = new LinkedHashMap<String, Object>();
        body.put("items", page.items().stream().map(RecipeResource::summary).toList());
        body.put("nextCursor", page.nextCursor());
        return Response.ok(body).header("Cache-Control", "no-store").build();
    }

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
            .tag(Long.toString(recipe.version())).header("Cache-Control", "no-store").entity(detail(recipe)).build();
    }

    @GET @Path("/{recipeId}")
    public Response get(@HeaderParam("X-Dev-User") String actor, @PathParam("recipeId") String id) {
        var recipe = service.get(DevIdentity.require(actor), id);
        return Response.ok(detail(recipe)).tag(Long.toString(recipe.version())).header("Cache-Control", "no-store").build();
    }

    @PUT @Path("/{recipeId}") @Consumes(MediaType.APPLICATION_JSON)
    public Response update(@HeaderParam("X-Dev-User") String actor, @PathParam("recipeId") String id,
            @Context HttpHeaders headers, JsonNode input) {
        return mutate(actor, id, headers, input, false);
    }

    @POST @Path("/{recipeId}/confirm") @Consumes(MediaType.APPLICATION_JSON)
    public Response confirm(@HeaderParam("X-Dev-User") String actor, @PathParam("recipeId") String id,
            @Context HttpHeaders headers, JsonNode input) {
        return mutate(actor, id, headers, input, true);
    }

    /** Map HTTP input to one application command; the repository enforces the version at write time. */
    private Response mutate(String actor, String id, HttpHeaders headers, JsonNode input, boolean confirm) {
        String owner = DevIdentity.require(actor);
        long version = expectedVersion(headers);
        Recipe.Content content;
        try { content = editable(input); }
        catch (IllegalArgumentException | NullPointerException invalid) { throw new RecipeFailure(VALIDATION_ERROR); }
        var recipe = service.update(owner, id, version, content, confirm);
        return Response.ok(detail(recipe)).tag(Long.toString(recipe.version())).header("Cache-Control", "no-store").build();
    }

    /** Accept exactly the strong version tag returned by this API, such as If-Match: "2". */
    private static long expectedVersion(HttpHeaders headers) {
        var matches = headers.getRequestHeader("If-Match");
        try {
            if (matches == null || matches.size() != 1 || !matches.getFirst().matches("\"[1-9][0-9]*\""))
                throw new IllegalArgumentException();
            String value = matches.getFirst();
            return Long.parseLong(value.substring(1, value.length() - 1));
        } catch (IllegalArgumentException invalid) { throw new RecipeFailure(VALIDATION_ERROR); }
    }

    private static Recipe.Content editable(JsonNode input) {
        fields(input, Set.of("title", "ingredients", "steps", "provenance"));
        var ingredients = new ArrayList<Recipe.Ingredient>();
        var ingredientNodes = input.get("ingredients");
        var stepNodes = input.get("steps");
        if (ingredientNodes == null || !ingredientNodes.isArray() || ingredientNodes.size() > Recipe.MAX_INGREDIENTS
                || stepNodes == null || !stepNodes.isArray() || stepNodes.size() > Recipe.MAX_STEPS)
            throw new RecipeFailure(VALIDATION_ERROR);
        for (var node : ingredientNodes) {
            fields(node, Set.of("rawText", "name", "quantity", "unit", "notes"));
            var quantity = node.get("quantity");
            if (quantity != null && !quantity.isNull() && !quantity.isNumber()) throw new RecipeFailure(VALIDATION_ERROR);
            ingredients.add(new Recipe.Ingredient(string(node, "rawText", true), string(node, "name", false),
                quantity == null || quantity.isNull() ? null : quantity.decimalValue(), string(node, "unit", false), string(node, "notes", false)));
        }
        var steps = new ArrayList<Recipe.Step>();
        for (var node : stepNodes) {
            fields(node, Set.of("order", "instruction"));
            var order = node.get("order");
            if (order == null || !order.isIntegralNumber() || !order.canConvertToInt()) throw new RecipeFailure(VALIDATION_ERROR);
            steps.add(new Recipe.Step(order.intValue(), string(node, "instruction", true)));
        }
        var source = input.get("provenance");
        fields(source, Set.of("type", "sourceUrl", "sourceName", "sourceAuthor"));
        return new Recipe.Content(string(input, "title", true), ingredients, steps,
            new Recipe.Provenance(Recipe.SourceType.valueOf(string(source, "type", true)), string(source, "sourceUrl", false),
                string(source, "sourceName", false), string(source, "sourceAuthor", false)));
    }

    private static void fields(JsonNode node, Set<String> allowed) {
        if (node == null || !node.isObject()) throw new RecipeFailure(VALIDATION_ERROR);
        var names = node.fieldNames();
        while (names.hasNext()) if (!allowed.contains(names.next())) throw new RecipeFailure(VALIDATION_ERROR);
    }
    private static String string(JsonNode node, String key, boolean required) {
        if (!node.has(key)) { if (required) throw new RecipeFailure(VALIDATION_ERROR); return null; }
        if (!required && node.get(key).isNull()) return null;
        if (!node.get(key).isTextual()) throw new RecipeFailure(VALIDATION_ERROR);
        return node.get(key).textValue();
    }
    private static void optional(Map<String, Object> fields, String key, Object value) { if (value != null) fields.put(key,value); }

    private static Map<String, Object> summary(RecipeSummary recipe) {
        var fields = new LinkedHashMap<String, Object>();
        fields.put("recipeId", recipe.recipeId());
        fields.put("title", recipe.title());
        fields.put("lifecycle", recipe.state().name());
        fields.put("visibility", "PRIVATE");
        fields.put("sourceType", recipe.sourceType().name());
        optional(fields, "sourceName", recipe.sourceName());
        fields.put("createdAt", recipe.createdAt().toString());
        fields.put("updatedAt", recipe.updatedAt().toString());
        return fields;
    }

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
