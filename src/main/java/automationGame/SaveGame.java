package automationGame;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
/**
 * Saves and loads a complete game - every building with its inventories and
 * job in progress, belt links, tick count, statistics, unlocks, stockpile,
 * bonuses and the campaign state - as JSON.
 * <p>
 * Saves reference content by id (items, recipes, machine types, research,
 * milestones), so the same content files must be loaded when a save is read.
 * Loading replaces the state of an existing {@link Factory} in place, so the
 * GUI and console keep working on the same object.
 */
public final class SaveGame {
    public static final int VERSION = 1;
    /** Thrown when a save file is malformed or refers to unknown content. */
    public static class SaveException extends Exception {
        private static final long serialVersionUID = 1L;
        public SaveException(String message) {
            super(message);
        }
        public SaveException(String message, Throwable cause) {
            super(message, cause);
        }
    }
    private SaveGame() {}
    // =================================================================
    // Entry points
    // =================================================================
    public static void save(Factory factory, Path file) throws IOException {
        try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            save(factory, w);
        }
    }
    public static void save(Factory factory, Writer writer) throws IOException {
        synchronized (factory) {
            new GsonBuilder().setPrettyPrinting().create().toJson(toJson(factory), writer);
        }
        writer.flush();
    }
    public static void load(Factory factory, Path file) throws IOException, SaveException {
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            load(factory, r);
        }
    }
    /** The progression pack id recorded in a save file, or {@code null} for old files without one. */
    public static String peekPack(Path file) throws IOException, SaveException {
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonElement e = JsonParser.parseReader(r);
            if (e == null || !e.isJsonObject()) throw new SaveException("Save file must contain a JSON object");
            JsonObject o = e.getAsJsonObject();
            return o.has("pack") && !o.get("pack").isJsonNull() ? o.get("pack").getAsString() : null;
        } catch (JsonParseException ex) {
            throw new SaveException("Malformed save file: " + ex.getMessage(), ex);
        }
    }
    public static void load(Factory factory, Reader reader) throws SaveException {
        JsonObject root;
        try {
            JsonElement e = JsonParser.parseReader(reader);
            if (e == null || !e.isJsonObject()) throw new SaveException("Save file must contain a JSON object");
            root = e.getAsJsonObject();
        } catch (JsonParseException ex) {
            throw new SaveException("Malformed save file: " + ex.getMessage(), ex);
        }
        synchronized (factory) {
            fromJson(factory, root);
        }
    }
    // =================================================================
    // Writing
    // =================================================================
    public static JsonObject toJson(Factory factory) {
        JsonObject root = new JsonObject();
        root.addProperty("version", VERSION);
        if (ProgressionPacks.current() != null) root.addProperty("pack", ProgressionPacks.current().id());
        root.addProperty("tick", factory.getTickCount());
        root.addProperty("campaign", factory.isCampaign());
        root.add("unlocks", unlocks(factory.getUnlocks()));
        root.add("modifiers", doubles(factory.getModifiers().speedBonuses()));
        root.add("stockpile", longs(factory.getStockpile().asMap()));
        root.add("statistics", statistics(factory.getStatistics()));
        if (factory.getProgression() != null) root.add("progression", progression(factory.getProgression()));
        JsonArray entities = new JsonArray();
        List<WorldEntity> sorted = new ArrayList<>(factory.getEntities().values());
        sorted.sort((a, b) -> {
            Position p = a.getPosition(), q = b.getPosition();
            if (p.y() != q.y()) return Integer.compare(p.y(), q.y());
            if (p.z() != q.z()) return Integer.compare(p.z(), q.z());
            return Integer.compare(p.x(), q.x());
        });
        for (WorldEntity e : sorted) entities.add(entity(e));
        root.add("entities", entities);
        return root;
    }
    private static JsonObject unlocks(Unlocks u) {
        JsonObject o = new JsonObject();
        o.addProperty("unrestricted", u.unrestricted());
        o.add("machines", strings(u.unlockedMachines()));
        o.add("items", strings(u.unlockedItems()));
        o.add("recipes", strings(u.unlockedRecipes()));
        JsonObject tiers = new JsonObject();
        for (var e : u.maxTiers().entrySet()) tiers.addProperty(e.getKey(), e.getValue());
        o.add("maxTier", tiers);
        JsonArray plots = new JsonArray();
        for (Unlocks.Plot p : u.unlockedPlots()) {
            JsonArray a = new JsonArray();
            a.add(p.y());
            a.add(p.px());
            a.add(p.pz());
            plots.add(a);
        }
        o.add("plots", plots);
        if (u.rawMaxBeltTier() != Integer.MAX_VALUE) o.addProperty("maxBeltTier", u.rawMaxBeltTier());
        if (u.rawMaxChestSlots() != Integer.MAX_VALUE) o.addProperty("maxChestSlots", u.rawMaxChestSlots());
        if (u.maxMachineTierLimit() != Integer.MAX_VALUE) o.addProperty("maxMachineTier", u.maxMachineTierLimit());
        return o;
    }
    private static JsonObject statistics(Statistics s) {
        JsonObject o = new JsonObject();
        o.add("produced", longs(s.producedByKey()));
        o.add("crafted", longs(s.craftedByRecipe()));
        o.add("craftedItems", longs(s.craftedItemsByKey()));
        o.add("delivered", longs(s.deliveredByKey()));
        o.add("shipped", longs(s.shippedByKey()));
        o.addProperty("beltMoves", s.beltMoves());
        o.addProperty("placed", s.entitiesPlaced());
        o.addProperty("removed", s.entitiesRemoved());
        return o;
    }
    private static JsonObject progression(Progression p) {
        JsonObject o = new JsonObject();
        JsonObject ms = new JsonObject();
        ms.add("completed", strings(p.milestones().completed()));
        ms.addProperty("victory", p.milestones().isVictory());
        o.add("milestones", ms);
        JsonObject rs = new JsonObject();
        rs.add("completed", strings(p.research().completed()));
        if (p.research().isActive()) rs.addProperty("active", p.research().active().getId());
        rs.add("progress", ints(p.research().progress()));
        rs.add("queue", strings(p.research().queued()));
        JsonObject stored = new JsonObject();
        for (var e : p.storedResearchProgress().entrySet()) stored.add(e.getKey(), ints(e.getValue()));
        rs.add("stored", stored);
        o.add("research", rs);
        JsonObject cs = new JsonObject();
        Contracts c = p.contracts();
        cs.addProperty("enabled", c.isEnabled());
        if (c.active() != null) {
            JsonObject a = new JsonObject();
            a.addProperty("key", c.active().key);
            a.addProperty("amount", c.active().amount);
            a.addProperty("start", c.active().startTick);
            a.addProperty("deadline", c.active().deadlineTick);
            a.addProperty("shippedAtStart", c.active().shippedAtStart);
            cs.add("active", a);
        }
        cs.add("fulfilled", strings(c.fulfilled()));
        cs.addProperty("completed", c.completedCount());
        cs.addProperty("failed", c.failedCount());
        cs.addProperty("finalVictory", c.isFinalVictory());
        o.add("contracts", cs);
        o.addProperty("initialAnnounced", p.initialVictoryAnnounced());
        o.addProperty("finalAnnounced", p.finalVictoryAnnounced());
        return o;
    }
    private static JsonObject entity(WorldEntity e) {
        JsonObject o = new JsonObject();
        o.add("pos", position(e.getPosition()));
        if (e instanceof Belt b) {
            o.addProperty("type", "belt");
            o.addProperty("baseMoveTime", b.getBaseMoveTime());
            o.addProperty("tier", b.getTier());
            if (b.getPreferredInput() != null) o.addProperty("prefIn", b.getPreferredInput().name());
            if (b.getPreferredOutput() != null) o.addProperty("prefOut", b.getPreferredOutput().name());
            o.add("buffer", stacks(b.getOutputInventory()));
            o.addProperty("progress", b.getProgress());
        } else if (e instanceof Chest c) {
            o.addProperty("type", "chest");
            o.addProperty("slots", c.getSize());
            o.add("items", stacks(c.getInputInventory()));
        } else if (e instanceof Depot d) {
            o.addProperty("type", "depot");
            o.addProperty("bufferSize", d.getInputInventory().getCapacity());
            o.add("buffer", stacks(d.getInputInventory()));
            o.addProperty("shipped", d.getShippedTotal());
        } else if (e instanceof Lab l) {
            o.addProperty("type", "lab");
            o.addProperty("tier", l.getTier());
            o.addProperty("inputSize", l.getInputInventory().getCapacity());
            o.add("input", stacks(l.getInputInventory()));
            o.addProperty("consumed", l.getConsumedTotal());
        } else if (e instanceof ProducerMachine p) {
            o.addProperty("type", "producer");
            o.addProperty("id", p.getTypeId());
            o.addProperty("tier", p.getTier());
            o.addProperty("item", p.getProducedItem().getId());
            o.addProperty("state", p.getProducedState().name());
            o.addProperty("baseTime", p.getBaseProductionTime());
            o.addProperty("outputSize", p.getOutputInventory().getCapacity());
            o.add("output", stacks(p.getOutputInventory()));
            o.addProperty("progress", p.getProgress());
        } else if (e instanceof CrafterMachine m) {
            o.addProperty("type", "crafter");
            o.addProperty("id", m.getTypeId());
            o.addProperty("tier", m.getTier());
            o.add("input", stacks(m.getInputInventory()));
            o.add("output", stacks(m.getOutputInventory()));
            if (m.getActiveRecipe() != null) o.addProperty("activeRecipe", m.getActiveRecipe().getId());
            o.addProperty("progress", m.getProgress());
        } else {
            throw new IllegalArgumentException("Cannot save entity " + e);
        }
        return o;
    }
    private static JsonArray position(Position p) {
        JsonArray a = new JsonArray();
        a.add(p.x());
        a.add(p.y());
        a.add(p.z());
        return a;
    }
    private static JsonArray stacks(Inventory inv) {
        JsonArray a = new JsonArray();
        for (ItemStack s : inv.getStacks()) {
            JsonArray st = new JsonArray();
            st.add(Statistics.key(s.getItem(), s.getState()));
            st.add(s.getQuantity());
            a.add(st);
        }
        return a;
    }
    private static JsonArray strings(Iterable<String> values) {
        JsonArray a = new JsonArray();
        for (String v : values) a.add(v);
        return a;
    }
    private static JsonObject longs(Map<String, Long> m) {
        JsonObject o = new JsonObject();
        for (var e : m.entrySet()) o.addProperty(e.getKey(), e.getValue());
        return o;
    }
    private static JsonObject ints(Map<String, Integer> m) {
        JsonObject o = new JsonObject();
        for (var e : m.entrySet()) o.addProperty(e.getKey(), e.getValue());
        return o;
    }
    private static JsonObject doubles(Map<String, Double> m) {
        JsonObject o = new JsonObject();
        for (var e : m.entrySet()) o.addProperty(e.getKey(), e.getValue());
        return o;
    }
    // =================================================================
    // Reading
    // =================================================================
    static void fromJson(Factory factory, JsonObject root) throws SaveException {
        int version = root.has("version") ? root.get("version").getAsInt() : 0;
        if (version != VERSION) {
            throw new SaveException("Unsupported save version " + version + " (expected " + VERSION + ")");
        }
        if (root.has("pack") && ProgressionPacks.current() != null
                && !root.get("pack").getAsString().equals(ProgressionPacks.current().id())) {
            throw new SaveException("This save belongs to progression '" + root.get("pack").getAsString()
                    + "' but '" + ProgressionPacks.current().id() + "' is loaded - pick it in the launcher or use --load");
        }
        try {
            // ---- global state first, so that land checks pass while placing ----
            factory.setProgression(null);
            factory.clear();
            factory.getStockpile().clear();
            factory.getModifiers().clear();
            restoreUnlocks(factory.getUnlocks(), root.getAsJsonObject("unlocks"));
            for (var e : root.getAsJsonObject("modifiers").entrySet()) {
                factory.getModifiers().setSpeed(e.getKey(), e.getValue().getAsDouble());
            }
            for (var e : root.getAsJsonObject("stockpile").entrySet()) {
                factory.getStockpile().add(e.getKey(), e.getValue().getAsLong());
            }
            // ---- entities (the save is the truth: place them even on land that is locked now) ----
            boolean restricted = !factory.getUnlocks().unrestricted();
            factory.getUnlocks().allowEverything();
            List<Belt> belts = new ArrayList<>();
            List<Direction[]> prefs = new ArrayList<>();
            for (JsonElement el : root.getAsJsonArray("entities")) {
                JsonObject o = el.getAsJsonObject();
                WorldEntity e = entity(o);
                factory.addEntity(e);
                if (e instanceof Belt b) {
                    belts.add(b);
                    prefs.add(new Direction[] {
                            o.has("prefIn") ? Direction.valueOf(o.get("prefIn").getAsString()) : null,
                            o.has("prefOut") ? Direction.valueOf(o.get("prefOut").getAsString()) : null});
                }
            }
            for (int i = 0; i < belts.size(); i++) {
                belts.get(i).restorePreferences(prefs.get(i)[0], prefs.get(i)[1]);
            }
            factory.settleBelts();
            if (restricted) factory.getUnlocks().restrict();
            // belt progress was reset by settling; restore it now
            int i = 0;
            for (JsonElement el : root.getAsJsonArray("entities")) {
                JsonObject o = el.getAsJsonObject();
                if ("belt".equals(o.get("type").getAsString())) {
                    belts.get(i++).setProgress(o.has("progress") ? o.get("progress").getAsDouble() : 0);
                }
            }
            // ---- counters (after placing, which bumps the statistics) ----
            long tick = root.get("tick").getAsLong();
            factory.setTickCount(tick);
            JsonObject st = root.getAsJsonObject("statistics");
            factory.getStatistics().restore(longMap(st, "produced"), longMap(st, "crafted"),
                    longMap(st, "craftedItems"), longMap(st, "delivered"), longMap(st, "shipped"),
                    st.get("beltMoves").getAsLong(), st.get("placed").getAsLong(), st.get("removed").getAsLong(), tick);
            // ---- campaign ----
            if (root.has("campaign") && root.get("campaign").getAsBoolean() && root.has("progression")) {
                Progression p = new Progression();
                restoreProgression(p, root.getAsJsonObject("progression"));
                factory.setProgression(p);
            }
        } catch (SaveException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new SaveException("Invalid save file: " + e.getMessage(), e);
        }
    }
    private static void restoreUnlocks(Unlocks u, JsonObject o) {
        u.reset();
        for (JsonElement e : o.getAsJsonArray("machines")) u.unlockMachine(e.getAsString());
        for (JsonElement e : o.getAsJsonArray("items")) u.unlockItem(e.getAsString());
        for (JsonElement e : o.getAsJsonArray("recipes")) u.unlockRecipe(e.getAsString());
        for (var e : o.getAsJsonObject("maxTier").entrySet()) u.setMaxTier(e.getKey(), e.getValue().getAsInt());
        for (JsonElement e : o.getAsJsonArray("plots")) {
            JsonArray a = e.getAsJsonArray();
            u.unlockPlot(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
        }
        if (o.has("maxBeltTier")) u.setMaxBeltTier(o.get("maxBeltTier").getAsInt());
        if (o.has("maxChestSlots")) u.setMaxChestSlots(o.get("maxChestSlots").getAsInt());
        if (o.has("maxMachineTier")) u.setMaxMachineTier(o.get("maxMachineTier").getAsInt());
        if (!o.get("unrestricted").getAsBoolean()) u.restrict();
    }
    private static void restoreProgression(Progression p, JsonObject o) throws SaveException {
        JsonObject ms = o.getAsJsonObject("milestones");
        Set<String> done = new LinkedHashSet<>();
        for (JsonElement e : ms.getAsJsonArray("completed")) {
            if (MilestoneRegistry.get(e.getAsString()) == null) {
                throw new SaveException("Save refers to unknown milestone '" + e.getAsString() + "'");
            }
            done.add(e.getAsString());
        }
        p.milestones().restore(done, ms.get("victory").getAsBoolean());
        JsonObject rs = o.getAsJsonObject("research");
        Set<String> researched = new LinkedHashSet<>();
        for (JsonElement e : rs.getAsJsonArray("completed")) {
            if (ResearchRegistry.get(e.getAsString()) == null) {
                throw new SaveException("Save refers to unknown research '" + e.getAsString() + "'");
            }
            researched.add(e.getAsString());
        }
        List<String> queued = new ArrayList<>();
        if (rs.has("queue")) {
            for (JsonElement e : rs.getAsJsonArray("queue")) queued.add(e.getAsString());
        }
        p.research().restore(researched, rs.has("active") ? rs.get("active").getAsString() : null,
                intMap(rs, "progress"), queued);
        for (var e : rs.getAsJsonObject("stored").entrySet()) {
            p.storeProgress(e.getKey(), intMap(rs.getAsJsonObject("stored"), e.getKey()));
        }
        JsonObject cs = o.getAsJsonObject("contracts");
        Contracts.Contract active = null;
        if (cs.has("active")) {
            JsonObject a = cs.getAsJsonObject("active");
            active = Contracts.restoredContract(a.get("key").getAsString(), a.get("amount").getAsInt(),
                    a.get("start").getAsLong(), a.get("deadline").getAsLong(), a.get("shippedAtStart").getAsLong());
        }
        Set<String> fulfilled = new LinkedHashSet<>();
        for (JsonElement e : cs.getAsJsonArray("fulfilled")) fulfilled.add(e.getAsString());
        p.contracts().restore(cs.get("enabled").getAsBoolean(), active, fulfilled,
                cs.get("completed").getAsInt(), cs.get("failed").getAsInt(), cs.get("finalVictory").getAsBoolean());
        p.restoreFlags(o.get("initialAnnounced").getAsBoolean(), o.get("finalAnnounced").getAsBoolean());
    }
    private static WorldEntity entity(JsonObject o) throws SaveException {
        JsonArray pa = o.getAsJsonArray("pos");
        Position pos = new Position(pa.get(0).getAsInt(), pa.get(1).getAsInt(), pa.get(2).getAsInt());
        String type = o.get("type").getAsString();
        switch (type) {
            case "belt": {
                Belt b = new Belt(pos, o.get("baseMoveTime").getAsInt(), o.get("tier").getAsInt());
                fill(b.getOutputInventory(), o.getAsJsonArray("buffer"));
                return b;
            }
            case "chest": {
                Chest c = new Chest(pos, o.get("slots").getAsInt());
                fill(c.getInputInventory(), o.getAsJsonArray("items"));
                return c;
            }
            case "depot": {
                Depot d = new Depot(pos, o.get("bufferSize").getAsInt());
                fill(d.getInputInventory(), o.getAsJsonArray("buffer"));
                d.setShippedTotal(o.get("shipped").getAsLong());
                return d;
            }
            case "lab": {
                Lab l = new Lab(pos, o.get("inputSize").getAsInt(), o.get("tier").getAsInt());
                fill(l.getInputInventory(), o.getAsJsonArray("input")); // accepted: not attached yet
                l.setConsumedTotal(o.get("consumed").getAsLong());
                return l;
            }
            case "producer": {
                Item item = ItemRegistry.get(o.get("item").getAsString());
                if (item == null) throw new SaveException("Save refers to unknown item '" + o.get("item").getAsString() + "'");
                ProducerMachine p = new ProducerMachine(o.get("id").getAsString(), pos, o.get("outputSize").getAsInt(),
                        item, ItemState.valueOf(o.get("state").getAsString()), o.get("baseTime").getAsInt(),
                        o.get("tier").getAsInt());
                fill(p.getOutputInventory(), o.getAsJsonArray("output"));
                p.setProgress(o.get("progress").getAsDouble());
                return p;
            }
            case "crafter": {
                String id = o.get("id").getAsString();
                MachineDefinition def = MachineRegistry.get(id);
                if (def == null) throw new SaveException("Save refers to unknown machine type '" + id + "'");
                Machine m = def.createInstance(id, pos, o.get("tier").getAsInt());
                if (!(m instanceof CrafterMachine c)) throw new SaveException("'" + id + "' is not a crafter");
                fill(c.getInputInventory(), o.getAsJsonArray("input"));
                fill(c.getOutputInventory(), o.getAsJsonArray("output"));
                Recipe active = null;
                if (o.has("activeRecipe")) {
                    active = RecipeRegistry.get(o.get("activeRecipe").getAsString());
                    if (active == null) throw new SaveException("Save refers to unknown recipe '" + o.get("activeRecipe").getAsString() + "'");
                }
                c.restore(active, o.get("progress").getAsDouble());
                return c;
            }
            default:
                throw new SaveException("Unknown entity type '" + type + "'");
        }
    }
    private static void fill(Inventory inv, JsonArray stacks) throws SaveException {
        for (JsonElement el : stacks) {
            JsonArray st = el.getAsJsonArray();
            String key = st.get(0).getAsString();
            Item item = ItemRegistry.get(ItemAmounts.itemId(key));
            if (item == null) throw new SaveException("Save refers to unknown item '" + key + "'");
            if (!inv.addItem(item, ItemAmounts.state(key), st.get(1).getAsInt())) {
                throw new SaveException("Inventory cannot hold " + st.get(1).getAsInt() + " " + key);
            }
        }
    }
    private static Map<String, Long> longMap(JsonObject parent, String name) {
        Map<String, Long> m = new TreeMap<>();
        if (parent.has(name)) {
            for (var e : parent.getAsJsonObject(name).entrySet()) m.put(e.getKey(), e.getValue().getAsLong());
        }
        return m;
    }
    private static Map<String, Integer> intMap(JsonObject parent, String name) {
        Map<String, Integer> m = new TreeMap<>();
        if (parent.has(name)) {
            for (var e : parent.getAsJsonObject(name).entrySet()) m.put(e.getKey(), e.getValue().getAsInt());
        }
        return m;
    }
}