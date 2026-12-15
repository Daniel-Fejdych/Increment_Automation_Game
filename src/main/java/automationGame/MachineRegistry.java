package automationGame;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Global lookup of {@link MachineDefinition}s and factory for machine instances. */
public class MachineRegistry {

    private static final Map<String, MachineDefinition> DEFINITIONS = new LinkedHashMap<>();

    private MachineRegistry() {}

    public static void register(MachineDefinition def) {
        DEFINITIONS.put(def.getId(), def);
    }

    /** The definition with the given id, or {@code null} if unknown. */
    public static MachineDefinition get(String id) {
        return DEFINITIONS.get(id);
    }

    public static boolean exists(String id) {
        return DEFINITIONS.containsKey(id);
    }

    public static Map<String, MachineDefinition> all() {
        return Collections.unmodifiableMap(DEFINITIONS);
    }

    /** Removes every registered definition (used when reloading content and in tests). */
    public static void clear() {
        DEFINITIONS.clear();
    }

    /**
     * Creates a crafter machine of type {@code name}.
     *
     * @throws IllegalArgumentException if the machine type is unknown
     */
    public static Machine create(String name, Position pos, int tier) {
        return require(name).createInstance(name, pos, tier);
    }

    /**
     * Creates a producer machine of type {@code name} that emits {@code item}
     * in {@code state} every {@code baseProdTime} ticks (at tier 1).
     *
     * @throws IllegalArgumentException if the machine type is unknown or the
     *                                  item does not support {@code state}
     */
    public static Machine createP(String name, Position pos, Item item, ItemState state,
                                  int baseProdTime, int tier) {
        return require(name).createInstanceP(name, pos, item, state, baseProdTime, tier);
    }

    /** Definitions of a given kind, in registration order. */
    public static java.util.List<MachineDefinition> ofKind(MachineDefinition.Kind kind) {
        return DEFINITIONS.values().stream().filter(d -> d.getKind() == kind).toList();
    }

    /**
     * Build cost of a building type at a tier; {@link ItemAmounts#NONE} if
     * the type has no definition (e.g. in tests that bypass the content).
     */
    public static ItemAmounts costOf(String typeId, int tier) {
        MachineDefinition def = DEFINITIONS.get(typeId);
        return def == null ? ItemAmounts.NONE : def.costAt(tier);
    }

    private static MachineDefinition require(String name) {
        MachineDefinition def = DEFINITIONS.get(name);
        if (def == null) {
            throw new IllegalArgumentException("Unknown machine: '" + name + "'");
        }
        return def;
    }
}
