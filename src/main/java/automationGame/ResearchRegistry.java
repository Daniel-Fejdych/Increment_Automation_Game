package automationGame;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** All technologies loaded from {@code research.json}, in file order. */
public final class ResearchRegistry {
    private static final Map<String, ResearchNode> NODES = new LinkedHashMap<>();

    private ResearchRegistry() {}

    public static void register(ResearchNode node) {
        if (NODES.containsKey(node.getId())) {
            throw new IllegalArgumentException("Duplicate research id '" + node.getId() + "'");
        }
        NODES.put(node.getId(), node);
    }

    public static ResearchNode get(String id) {
        return NODES.get(id);
    }

    public static List<ResearchNode> all() {
        return List.copyOf(NODES.values());
    }

    public static Map<String, ResearchNode> byId() {
        return Collections.unmodifiableMap(NODES);
    }

    public static boolean isEmpty() {
        return NODES.isEmpty();
    }

    public static void clear() {
        NODES.clear();
    }
}
