package automationGame;

/**
 * An {@link Inventory} that belongs to a machine side (input or output).
 * Currently identical to {@link Inventory}; exists so filters and side rules
 * can be added later without touching generic inventory code.
 */
public class MachineInventory extends Inventory {

    public MachineInventory(int capacity) {
        super(capacity);
    }

    public boolean canAccept(Item item) {
        return true; // later: filters, IO rules
    }
}
