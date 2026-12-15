package automationGame;

/**
 * A machine that creates items out of nothing (e.g. a miner). It has no input
 * inventory and emits one unit of {@code producedItem} in {@code producedState}
 * every {@code baseProductionTime / speedMultiplier} ticks.
 * <p>
 * If the output inventory is full the producer stalls at 100% and resumes as
 * soon as room is available - items are never lost.
 */
public class ProducerMachine extends Machine {

    private final Item producedItem;
    private final ItemState producedState;
    private final int baseProductionTime;
    private double progress;
    private final String name;

    public ProducerMachine(String name, Position position, int outputSize,
                           Item producedItem,
                           ItemState producedState,
                           int baseProductionTime,
                           int tier) {
        super(position, 0, outputSize, tier);

        if (producedItem == null) {
            throw new IllegalArgumentException("Produced item must not be null");
        }
        if (!producedItem.supportsState(producedState)) {
            throw new IllegalArgumentException(
                    "Item '" + producedItem.getId() + "' cannot be produced in state " + producedState
                    + " (supported: " + producedItem.getValidStates() + ")");
        }
        if (baseProductionTime < 1) {
            throw new IllegalArgumentException("Base production time must be at least 1 tick");
        }

        this.producedItem = producedItem;
        this.producedState = producedState;
        this.baseProductionTime = baseProductionTime;
        this.progress = 0;
        this.name = name;
    }

    @Override
    public void tick() {
        progress += getSpeedMultiplier();

        // High tiers may complete several items per tick.
        while (progress >= baseProductionTime) {
            if (!outputInventory.addItem(producedItem, producedState, 1)) {
                progress = baseProductionTime; // stall: output full
                return;
            }
            progress -= baseProductionTime;
            events.itemProduced(this, producedItem, producedState, 1);
        }
    }

    public Item getProducedItem() {
        return producedItem;
    }

    public ItemState getProducedState() {
        return producedState;
    }

    public int getBaseProductionTime() {
        return baseProductionTime;
    }

    @Override
    public double getProgressPercent() {
        return Math.min(100.0, (progress / baseProductionTime) * 100.0);
    }

    @Override
    public String getName() {
        return producedItem.getName() + " " + name;
    }

    @Override
    public String getTypeId() {
        return name;
    }

    @Override
    public String getStatus() {
        if (progress >= baseProductionTime && !outputInventory.canAdd(producedItem, producedState, 1)) {
            return "output full - nothing takes the " + producedItem.getName().toLowerCase() + " away";
        }
        return "mining " + producedItem.getName().toLowerCase() + " (" + Math.round(getProgressPercent()) + "%)";
    }

    /** Current progress towards the next item, in ticks of work (for saving). */
    public double getProgress() {
        return progress;
    }

    void setProgress(double progress) {
        this.progress = Math.max(0, progress);
    }

    @Override
    public int getInputPriority() {
        return 100; // excellent source for belts
    }

    @Override
    public int getOutputPriority() {
        return 0; // has no input inventory - useless as a belt target
    }
}
