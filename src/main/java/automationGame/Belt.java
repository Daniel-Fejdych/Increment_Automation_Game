package automationGame;

/**
 * A conveyor that moves one item at a time from its <em>input</em> neighbour's
 * output inventory into its <em>output</em> neighbour's input inventory.
 * <p>
 * Transport happens in two phases, each taking {@code baseMoveTime / speed}
 * ticks: first an item is pulled into the belt's one-item buffer, then it is
 * pushed onward. A belt whose buffer is occupied refuses further items, so
 * chains of belts behave like a queue.
 * <p>
 * Endpoints are resolved from the surrounding world by
 * {@link #recalculateConnections(Factory)}: explicitly preferred directions
 * win, otherwise neighbours are chosen by their
 * {@link InventoryAccess#getInputPriority()} / {@link InventoryAccess#getOutputPriority()}.
 */
public class Belt implements WorldEntity, InventoryAccess {
    private final Position position;

    private InventoryAccess input;
    private InventoryAccess output;

    /** Holds at most one unit. */
    private final MachineInventory buffer = new MachineInventory(1) {
        @Override
        public boolean canInsert(ItemStack stack) {
            return isEmpty() && super.canInsert(stack);
        }

        @Override
        public boolean addItem(Item item, ItemState state, int amount) {
            if (!isEmpty() || amount > 1) return false;
            return super.addItem(item, state, amount);
        }
    };

    private Direction preferredInputDir = null;
    private Direction preferredOutputDir = null;

    /** Where this belt reports deliveries; set by the factory that contains it. */
    private FactoryEvents events = FactoryEvents.NONE;
    private Factory factory;

    public static final String TYPE_ID = "belt";

    private final int baseMoveTime;
    private final MachineTier tier;

    private double progress = 0;

    public Belt(Position position, int baseMoveTime, int tier) {
        if (position == null) {
            throw new IllegalArgumentException("Position must not be null");
        }
        if (baseMoveTime < 1) {
            throw new IllegalArgumentException("Belt base move time must be at least 1 tick");
        }
        this.position = position;
        this.baseMoveTime = baseMoveTime;
        this.tier = new MachineTier(tier);
    }

    /** Tier speed times the factory's belt speed bonus. */
    public double getSpeedMultiplier() {
        double bonus = factory == null ? 1.0 : factory.getModifiers().speed(TYPE_ID);
        return tier.getSpeedMultiplier() * bonus;
    }

    public String getTypeId() {
        return TYPE_ID;
    }

    /** Transport progress in ticks of work (for saving). */
    public double getProgress() {
        return progress;
    }

    void setProgress(double progress) {
        this.progress = Math.max(0, progress);
    }

    /** Restores preferred directions without touching the world (for loading). */
    void restorePreferences(Direction in, Direction out) {
        this.preferredInputDir = in;
        this.preferredOutputDir = out;
    }

    // -----------------------------
    // Dynamic endpoint management
    // -----------------------------

    public void setInput(InventoryAccess input) {
        if (this.input != input) {
            this.input = input;
            resetProgress();
        }
    }

    public void setOutput(InventoryAccess output) {
        if (this.output != output) {
            this.output = output;
            resetProgress();
        }
    }

    public void clearInput() {
        setInput(null);
    }

    public void clearOutput() {
        setOutput(null);
    }

    public InventoryAccess getInput() {
        return input;
    }

    public InventoryAccess getOutput() {
        return output;
    }

    public int getTier() {
        return tier.getTier();
    }

    public int getBaseMoveTime() {
        return baseMoveTime;
    }

    private void resetProgress() {
        this.progress = 0;
    }

    // -----------------------------
    // Tick logic
    // -----------------------------

    public void tick() {
        if (input == null || output == null) {
            progress = 0;
            return;
        }

        progress += getSpeedMultiplier();
        if (progress < baseMoveTime) return;

        // -----------------------------
        // Phase 1: Pull into buffer
        // -----------------------------
        if (buffer.isEmpty()) {
            MachineInventory source = input.getOutputInventory();
            if (source == null || !source.canExtract()) {
                progress = baseMoveTime; // wait, ready to grab as soon as something appears
                return;
            }

            ItemStack stack = source.extractOne();
            if (stack == null) {
                progress = baseMoveTime;
                return;
            }

            buffer.insertOne(stack);
            progress -= baseMoveTime;
            return;
        }

        // -----------------------------
        // Phase 2: Push from buffer
        // -----------------------------
        MachineInventory target = output.getInputInventory();
        ItemStack pending = buffer.peek();
        if (target == null || pending == null || !target.canInsert(pending)) {
            progress = baseMoveTime; // blocked: keep the item and retry next tick
            return;
        }

        ItemStack stack = buffer.extractOne();
        target.insertOne(stack);
        events.itemDelivered(this, output, stack);

        progress -= baseMoveTime;
    }

    void attach(Factory factory, FactoryEvents events) {
        this.factory = factory;
        this.events = events == null ? FactoryEvents.NONE : events;
    }

    // -----------------------------
    // Connection resolution
    // -----------------------------

    /**
     * Re-resolves the input and output endpoints from the entities currently
     * surrounding this belt. Preferred directions are honoured when an
     * inventory exists there; any endpoint left open is filled automatically
     * by neighbour priority (see {@link #pickBest}).
     *
     * @return {@code true} if either endpoint changed
     */
    public boolean recalculateConnections(Factory world) {
        InventoryAccess newInput = null;
        InventoryAccess newOutput = null;

        if (preferredInputDir != null) {
            newInput = world.getInventoryAccessAt(preferredInputDir.offset(position));
        }
        if (preferredOutputDir != null) {
            newOutput = world.getInventoryAccessAt(preferredOutputDir.offset(position));
        }
        if (newInput != null && newInput == newOutput) {
            newOutput = null; // never loop an entity onto itself
        }

        if (newInput == null) {
            newInput = pickBest(world, true, newOutput);
        }
        if (newOutput == null) {
            newOutput = pickBest(world, false, newInput);
        }

        boolean changed = newInput != input || newOutput != output;
        setInput(newInput);
        setOutput(newOutput);
        return changed;
    }

    /**
     * Chooses the best neighbour to use as input ({@code asInput == true}) or
     * output, excluding {@code exclude}. Scoring, highest wins:
     * <ul>
     *   <li>base score is the neighbour's input/output priority;</li>
     *   <li>a neighbouring belt that explicitly feeds us (+1000) or whose flow
     *       direction points at us (+50) is preferred as input; one that pulls
     *       from us or flows away from us is never an input;</li>
     *   <li>a neighbouring belt that explicitly pulls from us (+1000) is
     *       preferred as output; one that feeds us or flows towards us is never
     *       an output;</li>
     *   <li>entities with a 0-slot inventory on the relevant side are skipped.</li>
     * </ul>
     */
    private InventoryAccess pickBest(Factory world, boolean asInput, InventoryAccess exclude) {
        InventoryAccess best = null;
        int bestScore = Integer.MIN_VALUE;

        for (Position adj : position.adjacent()) {
            InventoryAccess ia = world.getInventoryAccessAt(adj);
            if (ia == null || ia == this || ia == exclude) continue;

            int score;
            if (asInput) {
                MachineInventory src = ia.getOutputInventory();
                if (src == null || src.getCapacity() == 0) continue;
                score = ia.getInputPriority();
                if (ia instanceof Belt b) {
                    if (b.output == this) score += 1000;
                    else if (b.input == this) continue;        // it pulls from us
                    else if (b.flowsToward(position)) score += 50;
                    else if (b.input != null) continue;        // it flows somewhere else
                }
            } else {
                MachineInventory dst = ia.getInputInventory();
                if (dst == null || dst.getCapacity() == 0) continue;
                score = ia.getOutputPriority();
                if (ia instanceof Belt b) {
                    if (b.input == this) score += 1000;
                    else if (b.output == this) continue;       // it feeds us
                    else if (b.flowsToward(position)) continue; // it is heading into us
                }
            }

            if (score > bestScore) {
                bestScore = score;
                best = ia;
            }
        }
        return best;
    }

    /**
     * True if this belt has an input and continuing in a straight line from
     * that input through this belt leads to {@code target}.
     */
    public boolean flowsToward(Position target) {
        if (!(input instanceof WorldEntity src)) return false;
        Position from = src.getPosition();
        if (!from.isAdjacentTo(position)) return false;
        Direction flow = Direction.between(from, position);
        return flow.offset(position).equals(target);
    }

    @Override
    public Position getPosition() {
        return position;
    }

    /** One line describing what the belt is doing, or why it is stuck. */
    public String getStatus() {
        if (input == null && output == null) return "not linked - nothing to pull from or push to";
        if (input == null) return "no input - nothing to pull from";
        if (output == null) return "no output - nothing to push to";
        ItemStack carried = buffer.peek();
        if (carried != null) {
            MachineInventory target = output.getInputInventory();
            if (target == null || !target.canInsert(carried)) {
                return "blocked - " + output + " does not accept " + carried.getItem().getName().toLowerCase();
            }
            return "moving " + carried.getItem().getName().toLowerCase() + " to " + output;
        }
        MachineInventory source = input.getOutputInventory();
        if (source == null || !source.canExtract()) return "waiting for items from " + input;
        return "pulling from " + input;
    }

    public double getProgressPercent() {
        if (input == null || output == null) return 0;
        return Math.min(100.0, (progress / baseMoveTime) * 100.0);
    }

    public Direction getPreferredInput() {
        return preferredInputDir;
    }

    public Direction getPreferredOutput() {
        return preferredOutputDir;
    }

    public void setPreferredInput(Direction dir, Factory world) {
        this.preferredInputDir = dir;
        world.updateBeltsAround(position);
    }

    public void setPreferredOutput(Direction dir, Factory world) {
        this.preferredOutputDir = dir;
        world.updateBeltsAround(position);
    }

    public void clearPreferredInput(Factory world) {
        setPreferredInput(null, world);
    }

    public void clearPreferredOutput(Factory world) {
        setPreferredOutput(null, world);
    }

    /** The belt's single-item buffer acts as both its input and output inventory. */
    @Override
    public MachineInventory getInputInventory() {
        return buffer;
    }

    @Override
    public MachineInventory getOutputInventory() {
        return buffer;
    }

    @Override
    public String toString() {
        return "Belt@" + position;
    }
}
