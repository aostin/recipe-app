package dev.recipeapp.application;

import dev.recipeapp.domain.Recipe.Ingredient;
import dev.recipeapp.domain.Recipe.Step;
import java.util.List;

public interface RecipeTextParser {
    ParsedRecipe parse(String text);
    record ParsedRecipe(String title, List<Ingredient> ingredients, List<Step> steps) {}
}
