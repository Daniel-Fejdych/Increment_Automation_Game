package automationGame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The game world: a sparse 3D grid of {@link WorldEntity}s plus the tick loop
 * that drives machines and belts.
 */
public class Factory {

    // Sparse spatial index
    private final Map<Position, WorldEntity> entities = new HashMap<>();

    private final List<Machine> machines = new ArrayList<>();
    private final List<Belt> belts = new ArrayList<>();

    private long tickCount = 0;

    private final FactoryEvents events = new FactoryEvents(this);
    private final Statistics statistics = new Statistics();
    private final Unlocks unlocks = new Unlocks();
    private final Modifiers modifiers = new Modifiers();
    private final Stockpile stockpile = new Stockpile();
    private Progression progression;

    public Factory() {
        events.addListener(statistics);
    }

    // -----------------------------
    // Observers and progression hooks
    // -----------------------------

    /** Registers an observer of everything that happens in this factory. */
    public void addListener(FactoryListener l) {
        events.addListener(l);
    }

    public void removeListener(FactoryListener l) {
        events.removeListener(l);
    }

    /** Running totals of what this factory has mined, crafted and delivered. */
    public Statistics getStatistics() {
        return statistics;
    }

    /** What may currently be built; consulted by the command layer. */
    public Unlocks getUnlocks() {
        return unlocks;
    }

    /** Global speed bonuses granted by progression. */
    public Modifiers getModifiers() {
        return modifiers;
    }

    /** The player's building materials (filled by depots, spent by building). */
    public Stockpile getStockpile() {
        return stockpile;
    }

    /** The campaign state (milestones, research, contracts), or {@code null} in sandbox mode. */
    public Progression getProgression() {
        return progression;
    }

    /** Installs (or with {@code null} removes) the campaign; it observes the factory from now on. */
    public void setProgression(Progression p) {
        if (progression != null) events.removeListener(progression);
        progression = p;
        if (p != null) events.addListener(p);
    }

    /** Whether buildings cost materials and land/tech is gated: true in a campaign. */
    public boolean isCampaign() {
        return progression != null;
    }

    /** Removes every entity and resets the tick counter (used when loading a save). */
    public void clear() {
        for (Machine m : machines) m.attach(null, null);
        for (Belt b : belts) b.attach(null, null);
        entities.clear();
        machines.clear();
        belts.clear();
        tickCount = 0;
    }

    void setTickCount(long ticks) {
        tickCount = ticks;
    }

    // -----------------------------
    // Placement / Removal
    // -----------------------------

    /**
     * Places an entity in the world.
     *
     * @throws IllegalStateException if the cell is already occupied
     */
    public void addEntity(WorldEntity entity) {
        if (entity == null) {
            throw new IllegalArgumentException("Entity must not be null");
        }
        Position pos = entity.getPosition();
        WorldEntity existing = entities.get(pos);
        if (existing != null) {
            throw new IllegalStateException("Position " + pos + " is already occupied by " + existing);
        }
        String locked = unlocks.checkPosition(pos);
        if (locked != null) {
            throw new IllegalStateException("Locked: " + locked);
        }

        entities.put(pos, entity);

        if (entity instanceof Machine m) {
            machines.add(m);
            m.attach(this, events);
        }
        if (entity instanceof Belt b) {
            belts.add(b);
            b.attach(this, events);
        }

        updateBeltsAround(pos);
        events.entityAdded(entity);
    }

    /**
     * Removes whatever is at {@code pos}.
     *
     * @return the removed entity, or {@code null} if the cell was empty
     */
    public WorldEntity removeEntity(Position pos) {
        WorldEntity entity = entities.remove(pos);
        if (entity == null) return null;

        if (entity instanceof Machine m) {
            machines.remove(m);
            m.attach(null, null);
        }
        if (entity instanceof Belt b) {
            belts.remove(b);
            b.clearInput();
            b.clearOutput();
            b.attach(null, null);
        }

        updateBeltsAround(pos);
        events.entityRemoved(entity);
        return entity;
    }

    public WorldEntity getEntityAt(Position pos) {
        return entities.get(pos);
    }

    public boolean isOccupied(Position pos) {
        return entities.containsKey(pos);
    }

    public Map<Position, WorldEntity> getEntities() {
        return Collections.unmodifiableMap(entities);
    }

    public List<Machine> getMachines() {
        return Collections.unmodifiableList(machines);
    }

    public List<Belt> getBelts() {
        return Collections.unmodifiableList(belts);
    }

    public long getTickCount() {
        return tickCount;
    }

    // -----------------------------
    // Connectivity
    // -----------------------------

    /** Upper bound on settle passes, so a pathological layout can never hang the game. */
    private static final int MAX_SETTLE_PASSES = 50;

    /**
     * Re-resolves the belt at {@code pos} (if any) and the belts around it,
     * then keeps re-resolving belts until no connection changes any more.
     * Belt decisions depend on their neighbours' decisions (a belt that now
     * flows towards another one makes it that belt's input), so a single local
     * pass is not enough.
     */
    void updateBeltsAround(Position pos) {
        if (entities.get(pos) instanceof Belt here) {
            here.recalculateConnections(this);
        }
        for (Position adj : pos.adjacent()) {
            if (entities.get(adj) instanceof Belt belt) {
                belt.recalculateConnections(this);
            }
        }
        settleBelts();
    }

    /** Repeats belt connection resolution until stable (bounded). */
    public void settleBelts() {
        for (int pass = 0; pass < MAX_SETTLE_PASSES; pass++) {
            boolean changed = false;
            for (Belt b : belts) {
                changed |= b.recalculateConnections(this);
            }
            if (!changed) return;
        }
    }

    public InventoryAccess getInventoryAccessAt(Position pos) {
        WorldEntity e = entities.get(pos);
        if (e instanceof InventoryAccess ia) {
            return ia;
        }
        return null;
    }

    // -----------------------------
    // Ticking
    // -----------------------------

    private final List<Belt> beltTickOrder = new ArrayList<>();

    /**
     * Advances the whole world by one tick: machines first, then belts. The
     * belts tick in a fresh (seeded) random order every tick so that several
     * belts pulling from the same output (e.g. one to a depot, one to a lab)
     * share it fairly. Neither placement order nor a rotating start is fair:
     * craft times are often multiples of the belt count, and with a rotating
     * start the chance that belt i precedes belt j is (j - i) / n. The order
     * is derived from the tick count, so a loaded game continues exactly as
     * the saved one would have.
     */
    public void tick() {
        tickCount++;
        machines.forEach(Machine::tick);
        if (!belts.isEmpty()) {
            beltTickOrder.clear();
            beltTickOrder.addAll(belts);
            Collections.shuffle(beltTickOrder, new java.util.Random(tickCount * 0x9E3779B97F4A7C15L));
            for (Belt b : beltTickOrder) b.tick();
        }
        events.tick(tickCount);
    }

    public void tick(int ticks) {
        for (int i = 0; i < ticks; i++) {
            tick();
        }
    }

    // -----------------------------
    // Upgrades
    // -----------------------------

    /**
     * Replaces the building at {@code pos} by the same type at another tier,
     * keeping its inventories, belt links and (for crafters) its job.
     *
     * @return the new building
     * @throws IllegalArgumentException if there is no building with a tier there
     */
    public WorldEntity rebuildAtTier(Position pos, int tier) {
        WorldEntity e = getEntityAt(pos);
        if (e instanceof Belt b) {
            Belt nb = new Belt(pos, b.getBaseMoveTime(), tier);
            Direction in = b.getPreferredInput();
            Direction out = b.getPreferredOutput();
            ItemStack carried = b.getOutputInventory().peek();
            removeEntity(pos);
            addEntity(nb);
            if (carried != null) nb.getInputInventory().addItem(carried.getItem(), carried.getState(), carried.getQuantity());
            nb.restorePreferences(in, out);
            settleBelts();
            return nb;
        }
        if (!(e instanceof Machine m) || e instanceof Chest || e instanceof Depot) {
            throw new IllegalArgumentException("No building with a tier at " + pos);
        }
        Machine replacement;
        if (m instanceof ProducerMachine p) {
            replacement = new ProducerMachine(p.getTypeId(), pos, p.getOutputInventory().getCapacity(),
                    p.getProducedItem(), p.getProducedState(), p.getBaseProductionTime(), tier);
        } else if (m instanceof CrafterMachine c) {
            CrafterMachine nc = new CrafterMachine(c.getTypeId(), pos, c.getInputInventory().getCapacity(),
                    c.getOutputInventory().getCapacity(), c.getRecipes(), tier);
            nc.restore(c.getActiveRecipe(), c.getProgress());
            replacement = nc;
        } else if (m instanceof Lab l) {
            replacement = new Lab(pos, l.getInputInventory().getCapacity(), tier);
        } else {
            throw new IllegalArgumentException(m.getName() + " has no tier");
        }
        for (ItemStack s : m.getInputInventory().getStacks()) {
            replacement.getInputInventory().addItem(s.getItem(), s.getState(), s.getQuantity());
        }
        for (ItemStack s : m.getOutputInventory().getStacks()) {
            replacement.getOutputInventory().addItem(s.getItem(), s.getState(), s.getQuantity());
        }
        removeEntity(pos);
        addEntity(replacement);
        return replacement;
    }

    // -----------------------------
    // Belt routing
    // -----------------------------

    /**
     * Lays a straight-then-turn (Manhattan) line of belts from the cell next
     * to {@code from} to the cell next to {@code to}, first along X and then
     * along Z. Belts already on the path are replaced; any other building on
     * the path blocks the connection (nothing is changed in that case). Each
     * belt is told explicitly which neighbour it pulls from and pushes to.
     *
     * @throws IllegalArgumentException if either endpoint has no inventory or
     *                                  the endpoints are on different Y levels
     * @throws IllegalStateException    if the path crosses locked land or a building
     */
    public void connectMachinesWithBelts(Position from, Position to, int baseMoveTime, int tier) {
        List<Position> cells = planBeltPath(from, to);

        // Validate belt parameters, land and obstacles before touching the world.
        new Belt(from, baseMoveTime, tier);
        for (Position pos : cells) {
            String locked = unlocks.checkPosition(pos);
            if (locked != null) throw new IllegalStateException("Locked: " + locked);
            WorldEntity inWay = pathBlocker(pos);
            if (inWay != null) {
                throw new IllegalStateException("Path blocked by " + inWay + " - delete it or route around it");
            }
        }

        Position prev = from;
        for (int i = 0; i < cells.size(); i++) {
            Position pos = cells.get(i);

            // Overwrite anything in the way.
            removeEntity(pos);

            Belt belt = new Belt(pos, baseMoveTime, tier);
            addEntity(belt);

            Position next = i + 1 < cells.size() ? cells.get(i + 1) : to;
            belt.setPreferredInput(Direction.between(pos, prev), this);
            belt.setPreferredOutput(Direction.between(pos, next), this);

            prev = pos;
        }
    }

    /** The building (not a belt) at {@code pos} that would block a belt path, or null. */
    public WorldEntity pathBlocker(Position pos) {
        WorldEntity e = entities.get(pos);
        return e == null || e instanceof Belt ? null : e;
    }

    /**
     * The cells that {@link #connectMachinesWithBelts} would cover with belts:
     * the shortest Manhattan path from {@code from} to {@code to}, first along
     * X and then along Z, excluding both endpoints.
     *
     * @throws IllegalArgumentException if either endpoint has no inventory or
     *                                  the endpoints are on different Y levels
     */
    public List<Position> planBeltPath(Position from, Position to) {
        InventoryAccess start = getInventoryAccessAt(from);
        InventoryAccess end = getInventoryAccessAt(to);

        if (start == null || end == null) {
            throw new IllegalArgumentException("Both endpoints must be machines or chests");
        }
        if (from.equals(to)) {
            throw new IllegalArgumentException("Cannot connect a machine to itself");
        }
        int y = from.y();
        if (to.y() != y) {
            throw new IllegalArgumentException("Both machines must be on the same Y level");
        }

        List<Position> path = new ArrayList<>();
        Position current = from;
        int dx = Integer.compare(to.x(), from.x());
        int dz = Integer.compare(to.z(), from.z());

        while (current.x() != to.x()) {
            current = new Position(current.x() + dx, y, current.z());
            if (!current.equals(to)) path.add(current);
        }
        while (current.z() != to.z()) {
            current = new Position(current.x(), y, current.z() + dz);
            if (!current.equals(to)) path.add(current);
        }
        return path;
    }

    // -----------------------------
    // Rendering (see TextRenderer)
    // -----------------------------

    public void printSliceAtY(int y) {
        System.out.print(renderSliceAtY(y, true));
    }

    /** Renders the x/z grid of layer {@code y} as text; see {@link TextRenderer#render}. */
    public String renderSliceAtY(int y, boolean colored) {
        return TextRenderer.render(this, y, colored);
    }

    /** Short textual representation of an entity for the grid view; see {@link TextRenderer#formatEntity}. */
    public static String formatEntity(WorldEntity entity) {
        return TextRenderer.formatEntity(entity);
    }
}
