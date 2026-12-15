package automationGame;

/**
 * The <b>shipping depot</b>: everything belts deliver here is <em>shipped</em>
 * - it leaves the factory, is added to the player's {@link Stockpile} of
 * building materials, and counts towards milestones and contracts.
 * <p>
 * Compare: a {@link Chest} only stores items; a {@link Lab} consumes only the
 * items the active research needs.
 */
public class Depot extends Machine {

    public static final String TYPE_ID = "depot";
    public static final String DESCRIPTION =
            "Ships everything delivered to it: items leave the factory, are added to your Stockpile "
            + "of building materials and count towards milestones and contracts.";

    private long shippedTotal;

    public Depot(Position position, int bufferSize) {
        super(position, Math.max(1, bufferSize), 0, MachineTier.MIN_TIER);
    }

    @Override
    public void tick() {
        if (factory == null || inputInventory.isEmpty()) return;
        // Ship everything that arrived since the last tick.
        for (ItemStack stack : java.util.List.copyOf(inputInventory.getStacks())) {
            int n = stack.getQuantity();
            inputInventory.removeItemExact(stack.getItem().getId(), stack.getState(), n);
            factory.getStockpile().add(stack.getItem(), stack.getState(), n);
            shippedTotal += n;
            events.itemShipped(this, new ItemStack(stack.getItem(), stack.getState(), n));
        }
    }

    public long getShippedTotal() {
        return shippedTotal;
    }

    void setShippedTotal(long total) {
        shippedTotal = total;
    }

    @Override
    public double getProgressPercent() {
        return -1;
    }

    @Override
    public String getName() {
        return "Depot";
    }

    @Override
    public String getTypeId() {
        return TYPE_ID;
    }

    @Override
    public String getStatus() {
        if (factory == null) return "not placed";
        return shippedTotal == 0 ? "waiting for deliveries" : "shipping (" + shippedTotal + " shipped so far)";
    }

    @Override
    public int getInputPriority() {
        return 0; // nothing ever comes back out
    }

    @Override
    public int getOutputPriority() {
        return 60; // belts love to end here
    }
}
