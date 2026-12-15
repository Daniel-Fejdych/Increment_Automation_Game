package automationGame;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Loads game content (items, recipes, machine types) from JSON into the static
 * registries. See {@code docs/CONTENT_FORMAT.md} for the file formats.
 * <p>
 * Content must be loaded in order - items, then recipes, then machines -
 * because recipes reference items and machines reference recipes. All
 * references are validated and a descriptive {@link ContentException} is
 * thrown for problems.
 */
public class ContentLoader {

    /** Thrown when a content file is malformed or references unknown content. */
    public static class ContentException extends Exception {
        private static final long serialVersionUID = 1L;

        public ContentException(String message) {
            super(message);
        }

        public ContentException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /** Default state used for recipe outputs written in the short {@code "item": amount} form. */
    public static final ItemState DEFAULT_OUTPUT_STATE = ItemState.INGOT;

    private static final String DEFAULT_BASE = ProgressionPacks.RESOURCE_BASE + "/" + ProgressionPacks.DEFAULT_PACK;
    public static final String DEFAULT_ITEMS_RESOURCE = DEFAULT_BASE + "/items.json";
    public static final String DEFAULT_RECIPES_RESOURCE = DEFAULT_BASE + "/recipes.json";
    public static final String DEFAULT_MACHINES_RESOURCE = DEFAULT_BASE + "/machines.json";
    public static final String DEFAULT_MILESTONES_RESOURCE = DEFAULT_BASE + "/milestones.json";
    public static final String DEFAULT_RESEARCH_RESOURCE = DEFAULT_BASE + "/research.json";
    public static final String DEFAULT_CONTRACTS_RESOURCE = DEFAULT_BASE + "/contracts.json";

    private ContentLoader() {}

    // =========================================================
    // Entry points
    // =========================================================

    /** Loads the standard bundled progression ({@link ProgressionPacks#DEFAULT_PACK}), including its campaign. */
    public static void loadDefaults() throws ContentException {
        ProgressionPack pack = null;
        for (ProgressionPack p : ProgressionPacks.bundled()) {
            if (p.id().equals(ProgressionPacks.DEFAULT_PACK)) pack = p;
        }
        if (pack == null) throw new ContentException("Bundled progression '" + ProgressionPacks.DEFAULT_PACK + "' is missing");
        ProgressionPacks.load(pack);
    }

    /**
     * Loads every content file of a pack into the (cleared) registries:
     * items, recipes and machines are required; milestones, research and
     * contracts are optional (without milestones only the sandbox works).
     */
    public static void loadPack(ProgressionPack pack) throws ContentException {
        clearAll();
        for (String f : ProgressionPack.REQUIRED_FILES) {
            if (!pack.has(f)) throw new ContentException("Progression '" + pack.id() + "' is missing " + f);
        }
        try (Reader items = pack.open("items.json");
             Reader recipes = pack.open("recipes.json");
             Reader machines = pack.open("machines.json")) {
            loadAll(items, recipes, machines);
        } catch (IOException e) {
            throw new ContentException("Failed to read progression '" + pack.id() + "': " + e.getMessage(), e);
        }
        if (!pack.has("milestones.json")) return;
        try (Reader m = pack.open("milestones.json");
             Reader r = pack.has("research.json") ? pack.open("research.json") : new java.io.StringReader("{\"research\":[]}");
             Reader c = pack.has("contracts.json") ? pack.open("contracts.json") : null) {
            loadCampaign(m, r, c);
        } catch (IOException e) {
            throw new ContentException("Failed to read progression '" + pack.id() + "': " + e.getMessage(), e);
        }
    }

    /**
     * Loads every content file from a directory: items, recipes and machines
     * are required; milestones, research and contracts are optional (without
     * them the game can only run as a sandbox).
     */
    public static void loadDirectory(java.nio.file.Path dir) throws ContentException {
        ProgressionPack pack = ProgressionPacks.readExternal(dir);
        if (pack == null) {
            pack = ProgressionPack.external(dir.getFileName() == null ? "custom" : dir.getFileName().toString()
                    .toLowerCase().replaceAll("[^a-z0-9_-]", "-"), null, null, null, null, dir);
        }
        ProgressionPacks.load(pack);
    }

    /** Loads the campaign content (after items/recipes/machines). {@code contracts} may be null. */
    public static void loadCampaign(Reader milestones, Reader research, Reader contracts) throws ContentException {
        loadMilestones(milestones);
        loadResearch(research);
        if (contracts != null) loadContracts(contracts);
    }

    /** Loads content from classpath resources (absolute names, e.g. {@code /automationGame/items.json}). */
    public static void loadResources(String itemsResource, String recipesResource, String machinesResource)
            throws ContentException {
        try (Reader items = openResource(itemsResource);
             Reader recipes = openResource(recipesResource);
             Reader machines = openResource(machinesResource)) {
            loadAll(items, recipes, machines);
        } catch (IOException e) {
            throw new ContentException("Failed to read content resources: " + e.getMessage(), e);
        }
    }

    /** Loads content from files on disk. */
    public static void loadAll(String itemsPath, String recipesPath, String machinesPath)
            throws ContentException {
        try (Reader items = new FileReader(itemsPath, StandardCharsets.UTF_8);
             Reader recipes = new FileReader(recipesPath, StandardCharsets.UTF_8);
             Reader machines = new FileReader(machinesPath, StandardCharsets.UTF_8)) {
            loadAll(items, recipes, machines);
        } catch (IOException e) {
            throw new ContentException("Failed to read content files: " + e.getMessage(), e);
        }
    }

    /** Loads content from already-open readers. The readers are not closed. */
    public static void loadAll(Reader items, Reader recipes, Reader machines) throws ContentException {
        loadItems(items);
        loadRecipes(recipes);
        loadMachines(machines);
    }

    /** Empties all registries so content can be loaded afresh. */
    public static void clearAll() {
        ProgressionPacks.setCurrent(null);
        ContractRules.clear();
        ResearchRegistry.clear();
        MilestoneRegistry.clear();
        MachineRegistry.clear();
        RecipeRegistry.clear();
        ItemRegistry.clear();
    }

    private static Reader openResource(String name) throws IOException {
        InputStream in = ContentLoader.class.getResourceAsStream(name);
        if (in == null) {
            throw new IOException("Resource not found on classpath: " + name);
        }
        return new InputStreamReader(in, StandardCharsets.UTF_8);
    }

    // =========================================================
    // ITEMS
    // =========================================================

    public static void loadItems(Reader reader) throws ContentException {
        JsonArray items = parseRoot(reader, "items");

        for (JsonElement e : items) {
            JsonObject obj = asObject(e, "item");
            String id = requireString(obj, "id", "item");
            try {
                String name = obj.has("name") ? obj.get("name").getAsString() : id;
                int maxStack = obj.has("maxStack") ? obj.get("maxStack").getAsInt() : 64;

                Set<String> tags = new HashSet<>();
                if (obj.has("tags")) {
                    for (JsonElement t : obj.getAsJsonArray("tags")) {
                        tags.add(t.getAsString());
                    }
                }

                Set<ItemState> states = new HashSet<>();
                for (JsonElement s : requireArray(obj, "states", "item '" + id + "'")) {
                    states.add(parseState(s.getAsString(), "item '" + id + "'"));
                }

                ItemRegistry.register(new Item(id, name, maxStack, tags, states));
            } catch (IllegalArgumentException | IllegalStateException | UnsupportedOperationException ex) {
                throw new ContentException("Invalid item '" + id + "': " + ex.getMessage(), ex);
            }
        }
    }

    // =========================================================
    // RECIPES
    // =========================================================

    public static void loadRecipes(Reader reader) throws ContentException {
        JsonArray recipes = parseRoot(reader, "recipes");

        for (JsonElement e : recipes) {
            JsonObject obj = asObject(e, "recipe");
            String id = requireString(obj, "id", "recipe");
            String where = "recipe '" + id + "'";

            try {
                // ---------- Inputs ----------
                List<Ingredient> inputs = new ArrayList<>();
                for (JsonElement ing : requireArray(obj, "inputs", where)) {
                    JsonObject i = asObject(ing, where + " input");
                    int amount = i.has("amount") ? i.get("amount").getAsInt() : 1;
                    ItemState state = parseState(requireString(i, "state", where + " input"), where);

                    if (i.has("item")) {
                        String itemId = i.get("item").getAsString();
                        Item item = ItemRegistry.get(itemId);
                        if (item == null) {
                            throw new ContentException(where + " references unknown item '" + itemId + "'");
                        }
                        if (!item.supportsState(state)) {
                            throw new ContentException(where + " requires item '" + itemId
                                    + "' in state " + state + ", which it does not support");
                        }
                        inputs.add(new ItemStateIngredient(item, state, amount));
                    } else if (i.has("tag")) {
                        inputs.add(new TagStateIngredient(i.get("tag").getAsString(), state, amount));
                    } else {
                        throw new ContentException(where + " has an input with neither 'item' nor 'tag'");
                    }
                }

                // ---------- Outputs ----------
                List<RecipeOutput> outputs = new ArrayList<>();
                if (obj.has("outputs")) {
                    JsonObject outs = obj.getAsJsonObject("outputs");
                    for (String key : outs.keySet()) {
                        Item item = ItemRegistry.get(key);
                        if (item == null) {
                            throw new ContentException(where + " outputs unknown item '" + key + "'");
                        }
                        JsonElement val = outs.get(key);
                        int amount;
                        ItemState state;
                        if (val.isJsonObject()) {
                            JsonObject o = val.getAsJsonObject();
                            amount = o.has("amount") ? o.get("amount").getAsInt() : 1;
                            state = o.has("state")
                                    ? parseState(o.get("state").getAsString(), where)
                                    : DEFAULT_OUTPUT_STATE;
                        } else {
                            amount = val.getAsInt();
                            state = DEFAULT_OUTPUT_STATE;
                        }
                        if (!item.supportsState(state)) {
                            throw new ContentException(where + " outputs item '" + key + "' in state "
                                    + state + ", which it does not support");
                        }
                        outputs.add(new RecipeOutput(item, state, amount));
                    }
                }

                // ---------- State Transform ----------
                StateTransform transform = null;
                if (obj.has("stateTransform")) {
                    JsonObject t = obj.getAsJsonObject("stateTransform");
                    transform = new StateTransform(
                            parseState(requireString(t, "from", where + " stateTransform"), where),
                            parseState(requireString(t, "to", where + " stateTransform"), where));
                }

                if (!obj.has("craftTime")) {
                    throw new ContentException(where + " is missing 'craftTime'");
                }
                int craftTime = obj.get("craftTime").getAsInt();

                RecipeRegistry.register(id, new Recipe(id, inputs, outputs, transform, craftTime));
            } catch (IllegalArgumentException | IllegalStateException | UnsupportedOperationException ex) {
                throw new ContentException("Invalid " + where + ": " + ex.getMessage(), ex);
            }
        }
    }

    // =========================================================
    // MACHINES
    // =========================================================

    public static void loadMachines(Reader reader) throws ContentException {
        JsonArray machines = parseRoot(reader, "machines");

        for (JsonElement e : machines) {
            JsonObject obj = asObject(e, "machine");
            String id = requireString(obj, "id", "machine");
            String where = "machine '" + id + "'";

            try {
                int inputSize = obj.has("inputSize") ? obj.get("inputSize").getAsInt() : 0;
                int outputSize = obj.has("outputSize") ? obj.get("outputSize").getAsInt() : 0;

                List<Recipe> recipes = new ArrayList<>();
                if (obj.has("recipes")) {
                    for (JsonElement r : obj.getAsJsonArray("recipes")) {
                        String recipeId = r.getAsString();
                        Recipe recipe = RecipeRegistry.get(recipeId);
                        if (recipe == null) {
                            throw new ContentException(where + " references unknown recipe '" + recipeId + "'");
                        }
                        recipes.add(recipe);
                    }
                }

                MachineDefinition.Kind kind = MachineDefinition.Kind.CRAFTER;
                if (obj.has("kind")) {
                    try {
                        kind = MachineDefinition.Kind.valueOf(obj.get("kind").getAsString().toUpperCase());
                    } catch (IllegalArgumentException ex) {
                        throw new ContentException(where + " has unknown kind '" + obj.get("kind").getAsString() + "'");
                    }
                }
                ItemAmounts cost = obj.has("cost") ? amounts(obj.getAsJsonObject("cost"), where + " cost") : ItemAmounts.NONE;
                String description = obj.has("description") ? obj.get("description").getAsString() : "";
                int baseTime = obj.has("baseTime") ? obj.get("baseTime").getAsInt() : 0;
                MachineRegistry.register(new MachineDefinition(id, kind, inputSize, outputSize, recipes, cost, description, baseTime));
            } catch (IllegalArgumentException | IllegalStateException | UnsupportedOperationException ex) {
                throw new ContentException("Invalid " + where + ": " + ex.getMessage(), ex);
            }
        }
    }

    // =========================================================
    // CAMPAIGN: milestones, research, contracts
    // =========================================================

    public static void loadMilestones(Reader reader) throws ContentException {
        JsonObject rootObj = parseObject(reader, "milestones");
        if (rootObj.has("start")) {
            MilestoneRegistry.setStart(rewards(rootObj.getAsJsonObject("start"), "campaign start"));
        }
        JsonElement arr = rootObj.get("milestones");
        if (arr == null || !arr.isJsonArray()) throw new ContentException("'milestones' must be an array");
        for (JsonElement e : arr.getAsJsonArray()) {
            JsonObject obj = asObject(e, "milestone");
            String id = requireString(obj, "id", "milestone");
            String where = "milestone '" + id + "'";
            try {
                ItemAmounts requires = obj.has("requires") ? amounts(obj.getAsJsonObject("requires"), where) : ItemAmounts.NONE;
                Rewards rewards = obj.has("rewards") ? rewards(obj.getAsJsonObject("rewards"), where) : Rewards.none();
                MilestoneRegistry.register(new Milestone(id,
                        obj.has("name") ? obj.get("name").getAsString() : id,
                        obj.has("text") ? obj.get("text").getAsString() : "",
                        requires, rewards));
            } catch (IllegalArgumentException | IllegalStateException | UnsupportedOperationException ex) {
                throw new ContentException("Invalid " + where + ": " + ex.getMessage(), ex);
            }
        }
    }

    public static void loadResearch(Reader reader) throws ContentException {
        JsonArray nodes = parseRoot(reader, "research");
        for (JsonElement e : nodes) {
            JsonObject obj = asObject(e, "research");
            String id = requireString(obj, "id", "research");
            String where = "research '" + id + "'";
            try {
                if (!obj.has("cost")) throw new ContentException(where + " is missing 'cost'");
                ItemAmounts cost = amounts(obj.getAsJsonObject("cost"), where + " cost");
                List<String> requires = new ArrayList<>();
                if (obj.has("requires")) {
                    for (JsonElement r : obj.getAsJsonArray("requires")) requires.add(r.getAsString());
                }
                Rewards rewards = obj.has("rewards") ? rewards(obj.getAsJsonObject("rewards"), where) : Rewards.none();
                ResearchRegistry.register(new ResearchNode(id,
                        obj.has("name") ? obj.get("name").getAsString() : id,
                        obj.has("text") ? obj.get("text").getAsString() : "",
                        cost, requires, rewards));
            } catch (IllegalArgumentException | IllegalStateException | UnsupportedOperationException ex) {
                throw new ContentException("Invalid " + where + ": " + ex.getMessage(), ex);
            }
        }
        // prerequisites must exist
        for (ResearchNode n : ResearchRegistry.all()) {
            for (String req : n.getRequires()) {
                if (ResearchRegistry.get(req) == null) {
                    throw new ContentException("research '" + n.getId() + "' requires unknown research '" + req + "'");
                }
            }
        }
    }

    public static void loadContracts(Reader reader) throws ContentException {
        JsonObject obj = parseObject(reader, "contracts");
        try {
            List<String> pool = new ArrayList<>();
            for (JsonElement e : requireArray(obj, "pool", "contracts")) {
                String key = e.getAsString();
                ItemAmounts.validateKey(key);
                if (ItemRegistry.get(ItemAmounts.itemId(key)) == null) {
                    throw new ContentException("contracts pool references unknown item '" + key + "'");
                }
                pool.add(key);
            }
            ItemAmounts reward = obj.has("rewardPerItem") ? amounts(obj.getAsJsonObject("rewardPerItem"), "contracts reward") : ItemAmounts.NONE;
            ContractRules.set(new ContractRules(pool,
                    obj.has("minAmount") ? obj.get("minAmount").getAsInt() : 10,
                    obj.has("maxAmount") ? obj.get("maxAmount").getAsInt() : 30,
                    obj.has("durationTicks") ? obj.get("durationTicks").getAsInt() : 3000,
                    reward,
                    obj.has("finalMessage") ? obj.get("finalMessage").getAsString() : null));
        } catch (IllegalArgumentException | IllegalStateException | UnsupportedOperationException ex) {
            throw new ContentException("Invalid contracts: " + ex.getMessage(), ex);
        }
    }

    /** Parses {@code { "iron:PLATE": 10, ... }}, checking that the items exist. */
    static ItemAmounts amounts(JsonObject obj, String where) throws ContentException {
        Map<String, Integer> m = new HashMap<>();
        for (String key : obj.keySet()) {
            try {
                ItemAmounts.validateKey(key);
            } catch (IllegalArgumentException ex) {
                throw new ContentException(where + ": " + ex.getMessage());
            }
            Item item = ItemRegistry.get(ItemAmounts.itemId(key));
            if (item == null) throw new ContentException(where + " references unknown item '" + key + "'");
            if (!item.supportsState(ItemAmounts.state(key))) {
                throw new ContentException(where + ": item '" + item.getId() + "' has no state " + ItemAmounts.state(key));
            }
            m.put(key, obj.get(key).getAsInt());
        }
        return new ItemAmounts(m);
    }

    /** Parses a rewards block (see {@link Rewards}), checking every reference. */
    static Rewards rewards(JsonObject obj, String where) throws ContentException {
        Rewards r = Rewards.none();
        if (obj.has("machines")) {
            for (JsonElement e : obj.getAsJsonArray("machines")) {
                String id = e.getAsString();
                if (MachineRegistry.get(id) == null) throw new ContentException(where + " rewards unknown machine '" + id + "'");
                r.machine(id);
            }
        }
        if (obj.has("items")) {
            for (JsonElement e : obj.getAsJsonArray("items")) {
                String id = e.getAsString();
                if (ItemRegistry.get(id) == null) throw new ContentException(where + " rewards unknown item '" + id + "'");
                r.item(id);
            }
        }
        if (obj.has("recipes")) {
            for (JsonElement e : obj.getAsJsonArray("recipes")) {
                String id = e.getAsString();
                if (RecipeRegistry.get(id) == null) throw new ContentException(where + " rewards unknown recipe '" + id + "'");
                r.recipe(id);
            }
        }
        if (obj.has("maxTier")) {
            JsonObject t = obj.getAsJsonObject("maxTier");
            for (String id : t.keySet()) {
                if (MachineRegistry.get(id) == null) throw new ContentException(where + " raises tier of unknown machine '" + id + "'");
                r.maxTier(id, t.get(id).getAsInt());
            }
        }
        if (obj.has("speed")) {
            JsonObject sp = obj.getAsJsonObject("speed");
            for (String id : sp.keySet()) {
                if (!id.equals(Modifiers.ALL) && MachineRegistry.get(id) == null) {
                    throw new ContentException(where + " speeds up unknown building '" + id + "'");
                }
                r.speed(id, sp.get(id).getAsDouble());
            }
        }
        if (obj.has("plots")) {
            for (JsonElement e : obj.getAsJsonArray("plots")) {
                JsonArray a = e.getAsJsonArray();
                if (a.size() != 3) throw new ContentException(where + ": a plot is [y, plotX, plotZ]");
                r.plot(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
            }
        }
        if (obj.has("beltTier")) r.beltTier(obj.get("beltTier").getAsInt());
        if (obj.has("chestSlots")) r.chestSlots(obj.get("chestSlots").getAsInt());
        if (obj.has("stockpile")) r.stockpile(amounts(obj.getAsJsonObject("stockpile"), where + " stockpile"));
        if (obj.has("message")) r.message(obj.get("message").getAsString());
        return r;
    }

    private static JsonObject parseObject(Reader reader, String what) throws ContentException {
        JsonElement root;
        try {
            root = JsonParser.parseReader(reader);
        } catch (JsonParseException ex) {
            throw new ContentException("Malformed JSON for '" + what + "': " + ex.getMessage(), ex);
        }
        if (root == null || !root.isJsonObject()) {
            throw new ContentException("Content file for '" + what + "' must be a JSON object");
        }
        return root.getAsJsonObject();
    }

    // =========================================================
    // JSON helpers
    // =========================================================

    private static JsonArray parseRoot(Reader reader, String arrayName) throws ContentException {
        JsonElement root;
        try {
            root = JsonParser.parseReader(reader);
        } catch (JsonParseException ex) {
            throw new ContentException("Malformed JSON for '" + arrayName + "': " + ex.getMessage(), ex);
        }
        if (root == null || !root.isJsonObject() || !root.getAsJsonObject().has(arrayName)) {
            throw new ContentException("Content file must be an object with a '" + arrayName + "' array");
        }
        JsonElement arr = root.getAsJsonObject().get(arrayName);
        if (!arr.isJsonArray()) {
            throw new ContentException("'" + arrayName + "' must be an array");
        }
        return arr.getAsJsonArray();
    }

    private static JsonObject asObject(JsonElement e, String what) throws ContentException {
        if (e == null || !e.isJsonObject()) {
            throw new ContentException("Expected a JSON object for " + what + " but got: " + e);
        }
        return e.getAsJsonObject();
    }

    private static String requireString(JsonObject obj, String field, String what) throws ContentException {
        if (!obj.has(field) || obj.get(field).isJsonNull()) {
            throw new ContentException(what + " is missing required field '" + field + "'");
        }
        return obj.get(field).getAsString();
    }

    private static JsonArray requireArray(JsonObject obj, String field, String what) throws ContentException {
        if (!obj.has(field) || !obj.get(field).isJsonArray()) {
            throw new ContentException(what + " is missing required array '" + field + "'");
        }
        return obj.getAsJsonArray(field);
    }

    private static ItemState parseState(String name, String where) throws ContentException {
        try {
            return ItemState.valueOf(name);
        } catch (IllegalArgumentException ex) {
            throw new ContentException(where + " uses unknown item state '" + name + "'");
        }
    }
}
