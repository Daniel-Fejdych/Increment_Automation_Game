package automationGame;

import java.util.List;

/**
 * A machine <em>type</em> loaded from {@code machines.json}: its inventory
 * sizes and the recipes it can run. Instances are created through
 * {@link MachineRegistry}.
 */
public class MachineDefinition {

    /** What a definition instantiates. */
    public enum Kind {
        /** Recipe-driven {@link CrafterMachine} (the default). */
        CRAFTER,
        /** {@link ProducerMachine}; created with the {@code prod} command. */
        PRODUCER,
        /** {@link Chest}; created with the {@code chest} command. */
        CHEST,
        /** {@link Belt}; created with the {@code belt}/{@code connect} commands. */
        BELT,
        /** {@link Depot}. */
        DEPOT,
        /** {@link Lab}. */
        LAB
    }

    private final String id;
    private final Kind kind;
    private final int inputSize;
    private final int outputSize;
    private final List<Recipe> recipes;
    private final ItemAmounts cost;
    private final String description;
    private final int baseTime;

    public MachineDefinition(String id, int inputSize, int outputSize, List<Recipe> recipes) {
        this(id, Kind.CRAFTER, inputSize, outputSize, recipes, ItemAmounts.NONE, "", 0);
    }

    public MachineDefinition(String id, Kind kind, int inputSize, int outputSize, List<Recipe> recipes,
                             ItemAmounts cost, String description) {
        this(id, kind, inputSize, outputSize, recipes, cost, description, 0);
    }

    public MachineDefinition(String id, Kind kind, int inputSize, int outputSize, List<Recipe> recipes,
                             ItemAmounts cost, String description, int baseTime) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Machine id must not be blank");
        }
        if (inputSize < 0 || outputSize < 0) {
            throw new IllegalArgumentException("Machine '" + id + "' inventory sizes must not be negative");
        }
        this.id = id;
        this.kind = kind == null ? Kind.CRAFTER : kind;
        this.inputSize = inputSize;
        this.outputSize = outputSize;
        this.recipes = recipes == null ? List.of() : List.copyOf(recipes);
        this.cost = cost == null ? ItemAmounts.NONE : cost;
        this.description = description == null ? "" : description;
        this.baseTime = baseTime > 0 ? baseTime : (this.kind == Kind.BELT ? 5 : 10);
    }

    /**
     * Ticks per item for producers / per step for belts, as defined by the
     * content. In a campaign this is fixed; in the sandbox it is only the default.
     */
    public int getBaseTime() {
        return baseTime;
    }

    public String getId() {
        return id;
    }

    public Kind getKind() {
        return kind;
    }

    /** Build cost at tier 1; see {@link #costAt(int)}. */
    public ItemAmounts getCost() {
        return cost;
    }

    /** Build cost at {@code tier}: doubles per tier above 1. */
    public ItemAmounts costAt(int tier) {
        return cost.scaled(Math.pow(2, Math.max(0, tier - 1)));
    }

    public String getDescription() {
        return description;
    }

    public int getInputSize() {
        return inputSize;
    }

    public int getOutputSize() {
        return outputSize;
    }

    public List<Recipe> getRecipes() {
        return recipes;
    }

    /** Creates a crafter, depot or lab of this type, depending on {@link #getKind()}. */
    public Machine createInstance(String name, Position pos, int tier) {
        return switch (kind) {
            case CRAFTER -> new CrafterMachine(name, pos, inputSize, outputSize, recipes, tier);
            case DEPOT -> new Depot(pos, inputSize);
            case LAB -> new Lab(pos, inputSize, tier);
            case PRODUCER -> throw new IllegalArgumentException(
                    "'" + id + "' is a producer - use the prod command to choose what it mines");
            case CHEST -> throw new IllegalArgumentException("'" + id + "' is a chest - use the chest command");
            case BELT -> throw new IllegalArgumentException("'" + id + "' is a belt - use the belt or connect command");
        };
    }

    /** Creates a producer (e.g. a miner) of this type that emits {@code item} in {@code state}. */
    public Machine createInstanceP(String name, Position pos, Item item, ItemState state,
                                   int baseProdTime, int tier) {
        return new ProducerMachine(name, pos, outputSize, item, state, baseProdTime, tier);
    }
}
