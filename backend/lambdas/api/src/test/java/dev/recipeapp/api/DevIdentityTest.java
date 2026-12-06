package dev.recipeapp.api;

import java.util.List;
import io.quarkus.runtime.LaunchMode;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DevIdentityTest {
    @Test void onlyExplicitKnownActorsInDevOrTestAreAllowed() {
        assertTrue(DevIdentity.allowed(LaunchMode.DEVELOPMENT,List.of("dev"),"dev-user-a"));
        assertTrue(DevIdentity.allowed(LaunchMode.TEST,List.of("test"),"dev-user-b"));
        for (var profiles : List.of(List.of("prod"),List.of("prod","dev"),List.of("prod","test"),List.of("staging"),List.<String>of()))
            assertFalse(DevIdentity.allowed(LaunchMode.TEST,profiles,"dev-user-a"));
        assertFalse(DevIdentity.allowed(LaunchMode.TEST,List.of("test"),null));
        assertFalse(DevIdentity.allowed(LaunchMode.TEST,List.of("test"),"arbitrary-owner"));
    }
    @Test void packagedApplicationCannotEnableDevelopmentIdentityByChangingTheProfile() {
        assertFalse(DevIdentity.allowed(LaunchMode.NORMAL,List.of("dev"),"dev-user-a"));
        assertFalse(DevIdentity.allowed(LaunchMode.NORMAL,List.of("test"),"dev-user-a"));
        assertFalse(DevIdentity.developmentRuntime(LaunchMode.NORMAL,List.of("dev")));
    }
}
