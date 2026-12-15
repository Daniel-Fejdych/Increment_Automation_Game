package automationGame;

/**
 * Base class for every placeable, ticking entity with an input and an output
 * inventory. Subclasses implement {@link #tick()} to do work each game tick.
 */
public abstract class Machine implements WorldEntity, InventoryAccess {

    protected final Position position;

    protected final MachineInventory inputInventory;
    protected final MachineInventory outputInventory;

    protected final MachineTier tier;

    /** The factory this machine is placed in, or {@code null}. */
    protected Factory factory;
    /** Where this machine reports what it does; set by the factory that contains it. */
    protected FactoryEvents events = FactoryEvents.NONE;

    public Machine(Position position, int inputSize, int outputSize, int tier) {
        this(position, new MachineInventory(inputSize), new MachineInventory(outputSize), tier);
    }

    /** For subclasses that need special inventories (e.g. a lab that refuses unwanted items). */
    protected Machine(Position position, MachineInventory input, MachineInventory output, int tier) {
        if (position == null) {
            throw new IllegalArgumentException("Position must not be null");
        }
        this.position = position;
        this.inputInventory = input;
        this.outputInventory = output;
        this.tier = new MachineTier(tier);
    }

    public int getTier() {
        return tier.getTier();
    }

    /**
     * Progress gained per tick: the tier speed times any global bonus the
     * factory's {@link Modifiers} grant this building type.
     */
    public double getSpeedMultiplier() {
        double bonus = factory == null ? 1.0 : factory.getModifiers().speed(getTypeId());
        return tier.getSpeedMultiplier() * bonus;
    }

    /**
     * The building type id as used in content and costs: the machine
     * definition id for crafters, {@code "miner"}, {@code "chest"}, ...
     */
    public abstract String getTypeId();

    public Factory getFactory() {
        return factory;
    }

    @Override
    public MachineInventory getInputInventory() {
        return inputInventory;
    }

    @Override
    public MachineInventory getOutputInventory() {
        return outputInventory;
    }

    /** Advances the machine by one game tick. */
    public abstract void tick();

    /** Called by the factory when the machine is placed in ({@code null}: removed from) it. */
    void attach(Factory factory, FactoryEvents events) {
        this.factory = factory;
        this.events = events == null ? FactoryEvents.NONE : events;
    }

    @Override
    public Position getPosition() {
        return position;
    }

    /** Progress of the current job in percent (0-100); negative if not applicable. */
    public abstract double getProgressPercent();

    public abstract String getName();

    /**
     * One line describing what the machine is doing right now and, if it is
     * not working, why ("waiting for input", "output full", ...).
     */
    public abstract String getStatus();

    @Override
    public String toString() {
        return getName() + "@" + position;
    }
}
