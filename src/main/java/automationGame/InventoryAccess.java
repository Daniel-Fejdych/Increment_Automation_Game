package automationGame;

/**
 * Anything in the world that belts can move items into or out of.
 * <p>
 * Belts pull from {@link #getOutputInventory()} of their input neighbour and
 * push into {@link #getInputInventory()} of their output neighbour.
 * <p>
 * The priorities steer automatic belt connection (see
 * {@link Belt#recalculateConnections(Factory)}): a high <em>input</em> priority
 * means "I am a good source to pull from", a high <em>output</em> priority
 * means "I am a good target to push into".
 */
public interface InventoryAccess {
    MachineInventory getInputInventory();

    MachineInventory getOutputInventory();

    /** How attractive this entity is as the source (input) of an adjacent belt. */
    default int getInputPriority() {
        return 0;
    }

    /** How attractive this entity is as the target (output) of an adjacent belt. */
    default int getOutputPriority() {
        return 0;
    }
}
