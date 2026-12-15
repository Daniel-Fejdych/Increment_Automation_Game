package automationGame;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Global lookup of all known {@link Recipe}s by id. Populated by {@link ContentLoader}. */
public class RecipeRegistry {
    private static final Map<String, Recipe> RECIPES = new LinkedHashMap<>();

    private RecipeRegistry() {}

    public static void register(String id, Recipe recipe) {
        RECIPES.put(id, recipe);
    }

    /** The recipe with the given id, or {@code null} if unknown. */
    public static Recipe get(String id) {
        return RECIPES.get(id);
    }

    /** The recipe with the given id; throws if unknown. */
    public static Recipe require(String id) {
        Recipe recipe = RECIPES.get(id);
        if (recipe == null) {
            throw new IllegalArgumentException("Unknown recipe: '" + id + "'");
        }
        return recipe;
    }

    public static boolean exists(String id) {
        return RECIPES.containsKey(id);
    }

    public static Map<String, Recipe> all() {
        return Collections.unmodifiableMap(RECIPES);
    }

    /** Removes every registered recipe (used when reloading content and in tests). */
    public static void clear() {
        RECIPES.clear();
    }
}
