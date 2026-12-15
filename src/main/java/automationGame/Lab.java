package automationGame;

/**
 * The <b>research lab</b>: it accepts only the items the currently selected
 * research needs and consumes them, one every few ticks, as research
 * progress. Anything else is refused, so belts feeding a lab stall until a
 * research that wants their items is selected.
 * <p>
 * Compare: a {@link Depot} ships anything to the stockpile; a {@link Chest}
 * stores anything.
 */
public class Lab extends Machine {

    public static final String TYPE_ID = "lab";
    public static final String DESCRIPTION =
            "Consumes only the items the selected research needs and turns them into research progress. "
            + "Refuses everything else.";

    /** Ticks of work per consumed item at tier 1. */
    public static final int TICKS_PER_ITEM = 5;

    private double progress;
    private long consumedTotal;

    /** Inventory that only accepts what the active research still needs. */
    private static final class LabInventory extends MachineInventory {
        private Lab owner;

        LabInventory(int capacity) {
            super(capacity);
        }

        @Override
        public boolean canInsert(ItemStack stack) {
            return owner != null && owner.accepts(stack) && super.canInsert(stack);
        }

        @Override
        public boolean addItem(Item item, ItemState state, int amount) {
            if (owner != null && owner.factory != null && !owner.accepts(new ItemStack(item, state, 1))) {
                return false;
            }
            return super.addItem(item, state, amount);
        }
    }

    public Lab(Position position, int inputSize, int tier) {
        super(position, new LabInventory(Math.max(1, inputSize)), new MachineInventory(0), tier);
        ((LabInventory) inputInventory).owner = this;
    }

    private Research research() {
        return factory == null || factory.getProgression() == null ? null : factory.getProgression().research();
    }

    /** True if {@code stack} is wanted by the active research. */
    public boolean accepts(ItemStack stack) {
        Research r = research();
        return r != null && r.needs(stack.getItem(), stack.getState()) > 0;
    }

    @Override
    public void tick() {
        Research r = research();
        if (r == null || !r.isActive()) {
            progress = 0;
            return;
        }
        if (inputInventory.isEmpty()) {
            progress = Math.min(progress, TICKS_PER_ITEM);
            return;
        }
        progress += getSpeedMultiplier();
        while (progress >= TICKS_PER_ITEM && !inputInventory.isEmpty()) {
            ItemStack wanted = null;
            for (ItemStack s : inputInventory.getStacks()) {
                if (r.needs(s.getItem(), s.getState()) > 0) {
                    wanted = s;
                    break;
                }
            }
            if (wanted == null) {
                progress = TICKS_PER_ITEM; // holds unusable items: wait for a research that wants them
                return;
            }
            inputInventory.removeItemExact(wanted.getItem().getId(), wanted.getState(), 1);
            consumedTotal++;
            progress -= TICKS_PER_ITEM;
            r.contribute(factory, wanted.getItem(), wanted.getState(), 1);
            if (!r.isActive()) { // research completed
                progress = 0;
                return;
            }
        }
    }

    public long getConsumedTotal() {
        return consumedTotal;
    }

    void setConsumedTotal(long total) {
        consumedTotal = total;
    }

    @Override
    public double getProgressPercent() {
        Research r = research();
        if (r == null || !r.isActive()) return -1;
        return r.progressPercent();
    }

    @Override
    public String getName() {
        return "Lab";
    }

    @Override
    public String getTypeId() {
        return TYPE_ID;
    }

    @Override
    public String getStatus() {
        Research r = research();
        if (r == null) return "no campaign - labs do nothing in the sandbox";
        if (!r.isActive()) return "no research selected - refuses all items ('research <id>')";
        if (inputInventory.isEmpty()) return "waiting for " + r.remaining().describe();
        return "researching " + r.active().getId() + " (" + Math.round(r.progressPercent()) + "%)";
    }

    @Override
    public int getInputPriority() {
        return 0;
    }

    @Override
    public int getOutputPriority() {
        return 55;
    }
}
