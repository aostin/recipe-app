package dev.recipeapp.api;

import dev.recipeapp.application.RecipeFailure;
import io.quarkus.runtime.configuration.ConfigUtils;
import io.quarkus.runtime.LaunchMode;
import java.util.List;
import static dev.recipeapp.application.RecipeFailure.Code.UNAUTHENTICATED;

/** Temporary development identity. Production authentication has not been implemented. */
public final class DevIdentity {
    private DevIdentity() { }
    public static boolean developmentRuntime(LaunchMode mode, List<String> profiles) {
        return mode != LaunchMode.NORMAL && !profiles.contains("prod")
            && (profiles.contains("dev") || profiles.contains("test"));
    }
    public static boolean allowed(LaunchMode mode, List<String> profiles, String actor) {
        return developmentRuntime(mode, profiles)
            && ("dev-user-a".equals(actor) || "dev-user-b".equals(actor));
    }
    public static String require(String actor) {
        if (!allowed(LaunchMode.current(), ConfigUtils.getProfiles(), actor)) throw new RecipeFailure(UNAUTHENTICATED);
        return actor;
    }
}
