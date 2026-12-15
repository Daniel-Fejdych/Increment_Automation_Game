package automationGame;

/**
 * Passive storage with a single inventory that serves as both input and
 * output, so belts can both fill and drain it.
 */
public class Chest extends Machine {

    private final MachineInventory inventory;

    public Chest(Position position, int size) {
        // A chest has no speed; it is always tier 1. Its own single inventory
        // replaces the separate input/output inventories of Machine.
        super(position, 0, 0, MachineTier.MIN_TIER);
        if (size < 1) {
            throw new IllegalArgumentException("Chest size must be at least 1");
        }
        this.inventory = new MachineInventory(size);
    }

    public int getSize() {
        return inventory.getCapacity();
    }

    @Override
    public MachineInventory getInputInventory() {
        return inventory;
    }

    @Override
    public MachineInventory getOutputInventory() {
        return inventory;
    }

    @Override
    public double getProgressPercent() {
        return -1;
    }

    @Override
    public String getName() {
        return "Chest";
    }

    @Override
    public String getTypeId() {
        return "chest";
    }

    @Override
    public String getStatus() {
        if (inventory.isEmpty()) return "empty";
        return inventory.isFull() ? "full" : "storing " + inventory.getTotalItemCount() + " items";
    }

    @Override
    public void tick() {
        // Chests do nothing on their own.
    }

    @Override
    public int getInputPriority() {
        return 10;
    }

    @Override
    public int getOutputPriority() {
        return 10;
    }
}
