package automationGame.tools;

import automationGame.ContentLoader;
import automationGame.ContractRules;
import automationGame.ItemRegistry;
import automationGame.MachineRegistry;
import automationGame.MilestoneRegistry;
import automationGame.ProgressionPack;
import automationGame.ProgressionPacks;
import automationGame.RecipeRegistry;
import automationGame.ResearchRegistry;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSyntaxException;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.stream.Stream;

/**
 * <b>Tool, not part of the game:</b> creates, edits and removes progression
 * packs in the external progressions folder (the one the launcher lists).
 * <pre>
 * java -cp ... automationGame.tools.ProgressionEditor [--progressions &lt;dir&gt;] [-e "cmd; cmd; ..."]
 * </pre>
 * Files are edited as JSON with <em>JSON pointers</em> ({@code /items/0/name},
 * {@code /milestones/1/requires/iron:INGOT}); {@code validate} runs the
 * game's own content loader over the edited files so mistakes are reported
 * before they reach the launcher. Type {@code help} for the commands.
 */
public final class ProgressionEditor {

    public static final String HELP = String.join("\n",
        "Progression editor commands:",
        "  list                                   progressions in the folder (external) and bundled templates",
        "  create <id> [from <template-id>]       new progression from a template (default 'tiny'; any bundled or external id)",
        "  remove <id>                            delete an external progression folder (saves are kept)",
        "  use <id>                               select the (external) progression to edit",
        "  info [name|description|author|version <text>]   show or set metadata",
        "  files                                  content files of the selected progression",
        "  show <file> [<pointer>]                print a file or part of it, e.g. show milestones /milestones/0",
        "  get <file> <pointer>                   print one value",
        "  set <file> <pointer> <json>            set a value; strings may be bare: set items /items/0/name Iron",
        "  add <file> <pointer> <json>            append to an array (pointer to the array) or add a key (pointer to it)",
        "  del <file> <pointer>                   delete a value",
        "  new item|recipe|machine|milestone|research <id>   append a skeleton entry (edit it with set)",
        "  template item|recipe|machine|milestone|research|contracts|start   print a documented example",
        "  validate                               run the game's content loader over the edited files",
        "  save                                   validate and write the files",
        "  help | quit",
        "Files: items, recipes, machines, milestones, research, contracts (the .json is optional).");

    private static final List<String> FILES = ProgressionPack.ALL_FILES;

    private final Path root;
    private final PrintStream out;
    private ProgressionPack pack;
    private JsonObject meta;
    private final Map<String, JsonObject> files = new LinkedHashMap<>();
    private boolean dirty;

    public ProgressionEditor(Path root, PrintStream out) {
        this.root = root;
        this.out = out;
    }

    public static void main(String[] args) {
        Path dir = ProgressionPacks.externalDir();
        String script = null;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--progressions" -> dir = Path.of(args[++i]);
                case "-e" -> script = args[++i];
                case "-h", "--help" -> {
                    System.out.println("Usage: ProgressionEditor [--progressions <dir>] [-e \"cmd; cmd\"]");
                    System.out.println(HELP);
                    return;
                }
                default -> {
                    System.err.println("Unknown option " + args[i]);
                    System.exit(2);
                }
            }
        }
        ProgressionPacks.setExternalDir(dir);
        ProgressionEditor editor = new ProgressionEditor(dir, System.out);
        System.out.println("Progressions folder: " + dir.toAbsolutePath());
        boolean ok;
        if (script != null) {
            ok = editor.runScript(script);
        } else {
            System.out.println("Type 'help' for commands.");
            ok = editor.runInteractive(new Scanner(System.in));
        }
        System.exit(ok ? 0 : 1);
    }

    public boolean runScript(String script) {
        boolean ok = true;
        for (String cmd : script.split(";")) {
            if (cmd.isBlank()) continue;
            out.println("> " + cmd.trim());
            ok &= execute(cmd.trim());
        }
        return ok;
    }

    public boolean runInteractive(Scanner in) {
        boolean ok = true;
        while (true) {
            out.print(pack == null ? "packs> " : pack.id() + "> ");
            out.flush();
            if (!in.hasNextLine()) break;
            String line = in.nextLine().trim();
            if (line.isEmpty()) continue;
            if (line.equalsIgnoreCase("quit") || line.equalsIgnoreCase("exit")) {
                if (dirty) out.println("(unsaved changes discarded)");
                break;
            }
            ok &= execute(line);
        }
        return ok;
    }

    /** Executes one command; returns false on error. */
    public boolean execute(String line) {
        String[] parts = line.trim().split("\\s+");
        String cmd = parts[0].toLowerCase();
        String[] a = Arrays.copyOfRange(parts, 1, parts.length);
        try {
            switch (cmd) {
                case "help" -> out.println(HELP);
                case "list" -> list();
                case "create" -> create(a[0], a.length >= 3 && a[1].equals("from") ? a[2] : "tiny");
                case "remove" -> remove(a[0]);
                case "use" -> use(a[0]);
                case "info" -> info(a, line);
                case "files" -> files();
                case "show" -> show(a.length > 0 ? a[0] : null, a.length > 1 ? a[1] : "");
                case "get" -> out.println(pretty(Pointer.get(file(a[0]), a[1])));
                case "set" -> edit(() -> Pointer.set(file(a[0]), a[1], value(rest(line, 3))));
                case "add" -> edit(() -> Pointer.add(file(a[0]), a[1], value(rest(line, 3))));
                case "del" -> edit(() -> Pointer.delete(file(a[0]), a[1]));
                case "new" -> edit(() -> skeleton(a[0], a[1]));
                case "template" -> out.println(Templates.of(a[0]));
                case "validate" -> validate();
                case "save" -> save();
                case "quit", "exit" -> { /* loop */ }
                default -> throw new IllegalArgumentException("Unknown command '" + cmd + "' (try 'help')");
            }
            return true;
        } catch (ArrayIndexOutOfBoundsException e) {
            out.println("Error: missing argument (see 'help')");
        } catch (RuntimeException | IOException | ContentLoader.ContentException e) {
            out.println("Error: " + e.getMessage());
        }
        return false;
    }

    private interface Edit {
        void run() throws IOException;
    }

    private void edit(Edit e) throws IOException {
        requirePack();
        e.run();
        dirty = true;
        out.println("ok");
    }

    // -----------------------------
    // Packs
    // -----------------------------

    private void list() {
        List<ProgressionPack> external = ProgressionPacks.externalIn(root);
        out.println("External progressions in " + root.toAbsolutePath() + ":");
        if (external.isEmpty()) out.println("  (none - use 'create <id>')");
        for (ProgressionPack p : external) out.println("  " + p.id() + " - " + p.name() + (p.hasCampaign() ? "" : " (no milestones)"));
        out.println("Bundled templates (use 'create <id> from <template>'):");
        for (ProgressionPack p : ProgressionPacks.bundled()) out.println("  " + p.id() + " - " + p.name());
    }

    private ProgressionPack findTemplate(String id) {
        for (ProgressionPack p : ProgressionPacks.externalIn(root)) {
            if (p.id().equals(id)) return p;
        }
        for (ProgressionPack p : ProgressionPacks.bundled()) {
            if (p.id().equals(id)) return p;
        }
        throw new IllegalArgumentException("No progression '" + id + "' to copy from");
    }

    private void create(String id, String templateId) throws IOException {
        if (!ProgressionPack.isValidId(id)) {
            throw new IllegalArgumentException("Ids use lower-case letters, digits, '-' and '_' (got '" + id + "')");
        }
        Path dir = root.resolve(id);
        if (Files.exists(dir)) throw new IllegalArgumentException("'" + id + "' already exists in " + root);
        ProgressionPack template = findTemplate(templateId);
        Files.createDirectories(dir);
        for (String f : FILES) {
            if (template.has(f)) Files.writeString(dir.resolve(f), template.read(f), StandardCharsets.UTF_8);
        }
        JsonObject m = new JsonObject();
        m.addProperty("id", id);
        m.addProperty("name", id.replace('-', ' ').replace('_', ' '));
        m.addProperty("description", "Copy of " + template.name() + ". Edit me.");
        m.addProperty("author", System.getProperty("user.name", ""));
        m.addProperty("version", "0.1");
        Files.writeString(dir.resolve(ProgressionPack.META_FILE), pretty(m) + "\n", StandardCharsets.UTF_8);
        out.println("Created " + dir + " from '" + template.id() + "'. Selected it for editing.");
        use(id);
    }

    private void remove(String id) throws IOException {
        Path dir = root.resolve(id);
        if (ProgressionPacks.readExternal(dir) == null) {
            throw new IllegalArgumentException("'" + id + "' is not an external progression in " + root
                    + (ProgressionPacks.bundled().stream().anyMatch(p -> p.id().equals(id)) ? " (bundled ones cannot be removed)" : ""));
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            for (Path p : walk.sorted((x, y) -> y.compareTo(x)).toList()) Files.delete(p);
        }
        if (pack != null && pack.id().equals(id)) {
            pack = null;
            files.clear();
            dirty = false;
        }
        out.println("Removed " + dir + " (saves in " + ProgressionPacks.savesDir().resolve(id) + " were kept)");
    }

    private void use(String id) throws IOException {
        ProgressionPack p = ProgressionPacks.readExternal(root.resolve(id));
        if (p == null) throw new IllegalArgumentException("'" + id + "' is not an external progression (create it or copy it first)");
        pack = p;
        files.clear();
        meta = parse(Files.readString(p.directory().resolve(ProgressionPack.META_FILE), StandardCharsets.UTF_8));
        for (String f : FILES) {
            if (p.has(f)) files.put(f, parse(p.read(f)));
        }
        dirty = false;
        out.println("Editing '" + p.id() + "' (" + files.size() + " content files).");
    }

    private void requirePack() {
        if (pack == null) throw new IllegalStateException("No progression selected - use <id> or create <id>");
    }

    private void info(String[] a, String line) {
        requirePack();
        if (a.length == 0) {
            out.println(pretty(meta));
            return;
        }
        String field = a[0];
        if (!List.of("name", "description", "author", "version").contains(field)) {
            throw new IllegalArgumentException("info name|description|author|version <text>");
        }
        meta.addProperty(field, rest(line, 2));
        dirty = true;
        out.println("ok");
    }

    private void files() {
        requirePack();
        for (String f : FILES) {
            JsonObject o = files.get(f);
            String summary;
            if (o == null) summary = "(missing" + (ProgressionPack.REQUIRED_FILES.contains(f) ? ", required)" : ", optional)");
            else {
                String key = f.substring(0, f.indexOf('.'));
                summary = o.has(key) && o.get(key).isJsonArray() ? o.getAsJsonArray(key).size() + " entries"
                        : o.keySet().size() + " keys";
            }
            out.println("  " + f + "  " + summary);
        }
    }

    private JsonObject file(String name) {
        requirePack();
        String f = name.endsWith(".json") ? name : name + ".json";
        if (!FILES.contains(f)) throw new IllegalArgumentException("Unknown file '" + name + "'; one of " + FILES);
        JsonObject o = files.get(f);
        if (o == null) {
            o = new JsonObject();
            if (!f.equals("contracts.json")) o.add(f.substring(0, f.indexOf('.')), new JsonArray());
            if (f.equals("milestones.json")) o.add("start", new JsonObject());
            files.put(f, o);
        }
        return o;
    }

    private void show(String name, String pointer) {
        requirePack();
        if (name == null) {
            out.println(pretty(meta));
            for (var e : files.entrySet()) {
                out.println("---- " + e.getKey());
                out.println(pretty(e.getValue()));
            }
            return;
        }
        out.println(pretty(Pointer.get(file(name), pointer)));
    }

    // -----------------------------
    // Skeletons
    // -----------------------------

    private void skeleton(String kind, String id) {
        JsonObject entry = Templates.skeleton(kind, id);
        String fileName = switch (kind) {
            case "item" -> "items";
            case "recipe" -> "recipes";
            case "machine" -> "machines";
            case "milestone" -> "milestones";
            case "research" -> "research";
            default -> throw new IllegalArgumentException("new item|recipe|machine|milestone|research <id>");
        };
        JsonObject f = file(fileName);
        JsonArray arr = f.getAsJsonArray(fileName);
        for (JsonElement e : arr) {
            if (e.isJsonObject() && e.getAsJsonObject().has("id") && e.getAsJsonObject().get("id").getAsString().equals(id)) {
                throw new IllegalArgumentException(kind + " '" + id + "' already exists");
            }
        }
        arr.add(entry);
        out.println("added " + kind + " '" + id + "' as /" + fileName + "/" + (arr.size() - 1) + ":");
        out.println(pretty(entry));
    }

    // -----------------------------
    // Validate / save
    // -----------------------------

    /** Writes the edited files to a temporary folder and loads them with the game's content loader. */
    private void validate() throws IOException, ContentLoader.ContentException {
        requirePack();
        Path tmp = Files.createTempDirectory("progression-check");
        try {
            writeTo(tmp);
            ProgressionPack check = ProgressionPacks.readExternal(tmp);
            ContentLoader.loadPack(check);
            out.println("OK - '" + pack.id() + "' loads: " + ItemRegistry.all().size() + " items, "
                    + RecipeRegistry.all().size() + " recipes, "
                    + MachineRegistry.all().size() + " machines, "
                    + MilestoneRegistry.all().size() + " milestones, "
                    + ResearchRegistry.all().size() + " research"
                    + (ContractRules.current() == null ? ", no contracts" : ", contracts"));
        } finally {
            ContentLoader.clearAll();
            try (Stream<Path> walk = Files.walk(tmp)) {
                for (Path p : walk.sorted((x, y) -> y.compareTo(x)).toList()) Files.deleteIfExists(p);
            }
        }
    }

    private void writeTo(Path dir) throws IOException {
        Files.createDirectories(dir);
        Files.writeString(dir.resolve(ProgressionPack.META_FILE), pretty(meta) + "\n", StandardCharsets.UTF_8);
        for (var e : files.entrySet()) {
            Files.writeString(dir.resolve(e.getKey()), pretty(e.getValue()) + "\n", StandardCharsets.UTF_8);
        }
    }

    private void save() throws IOException, ContentLoader.ContentException {
        validate();
        writeTo(pack.directory());
        dirty = false;
        out.println("Saved '" + pack.id() + "' to " + pack.directory());
    }

    // -----------------------------
    // helpers
    // -----------------------------

    private static String rest(String line, int fromToken) {
        String[] t = line.trim().split("\\s+", fromToken + 1);
        return t.length > fromToken ? t[fromToken].trim() : "";
    }

    /** Parses a JSON value; bare text that is not valid JSON becomes a string. */
    static JsonElement value(String text) {
        if (text.isEmpty()) throw new IllegalArgumentException("missing value");
        try {
            return JsonParser.parseString(text);
        } catch (JsonSyntaxException e) {
            return new JsonPrimitive(text);
        }
    }

    private static JsonObject parse(String json) {
        return JsonParser.parseString(json).getAsJsonObject();
    }

    static String pretty(JsonElement e) {
        return new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(e);
    }

    // =================================================================
    // JSON pointer helpers
    // =================================================================

    /** Minimal JSON pointer ({@code /a/0/b}); "-" appends to arrays. */
    static final class Pointer {
        private Pointer() {}

        static String[] tokens(String pointer) {
            if (pointer == null || pointer.isEmpty() || pointer.equals("/")) return new String[0];
            if (!pointer.startsWith("/")) throw new IllegalArgumentException("A pointer starts with '/': " + pointer);
            return pointer.substring(1).split("/", -1);
        }

        static JsonElement get(JsonElement root, String pointer) {
            JsonElement cur = root;
            for (String t : tokens(pointer)) {
                cur = child(cur, t, pointer);
            }
            return cur;
        }

        private static JsonElement child(JsonElement cur, String token, String pointer) {
            if (cur.isJsonObject()) {
                JsonElement c = cur.getAsJsonObject().get(token);
                if (c == null) throw new IllegalArgumentException("No '" + token + "' in " + pointer);
                return c;
            }
            if (cur.isJsonArray()) {
                JsonArray arr = cur.getAsJsonArray();
                int i = index(token, arr.size(), false);
                return arr.get(i);
            }
            throw new IllegalArgumentException("'" + token + "' of " + pointer + ": parent is a value, not a container");
        }

        private static int index(String token, int size, boolean allowEnd) {
            try {
                int i = Integer.parseInt(token);
                if (i < 0 || i > size || (i == size && !allowEnd)) {
                    throw new IllegalArgumentException("Index " + i + " out of range (size " + size + ")");
                }
                return i;
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("'" + token + "' is not an array index");
            }
        }

        private static JsonElement parent(JsonElement root, String[] tokens, String pointer) {
            if (tokens.length == 0) throw new IllegalArgumentException("Cannot modify the root");
            JsonElement cur = root;
            for (int i = 0; i < tokens.length - 1; i++) cur = child(cur, tokens[i], pointer);
            return cur;
        }

        static void set(JsonElement root, String pointer, JsonElement value) {
            String[] t = tokens(pointer);
            JsonElement p = parent(root, t, pointer);
            String last = t[t.length - 1];
            if (p.isJsonObject()) {
                p.getAsJsonObject().add(last, value);
            } else if (p.isJsonArray()) {
                JsonArray arr = p.getAsJsonArray();
                if (last.equals("-")) arr.add(value);
                else arr.set(index(last, arr.size(), false), value);
            } else {
                throw new IllegalArgumentException("Parent of " + pointer + " is not a container");
            }
        }

        /** Appends to the array at {@code pointer}, or adds the key {@code pointer} to its parent object. */
        static void add(JsonElement root, String pointer, JsonElement value) {
            String[] t = tokens(pointer);
            JsonElement target = null;
            try {
                target = get(root, pointer);
            } catch (IllegalArgumentException ignored) {
                // not existing: add as a new key
            }
            if (target != null && target.isJsonArray()) {
                target.getAsJsonArray().add(value);
                return;
            }
            if (target != null) throw new IllegalArgumentException(pointer + " exists and is not an array (use set)");
            JsonElement p = parent(root, t, pointer);
            if (!p.isJsonObject()) throw new IllegalArgumentException("Parent of " + pointer + " is not an object");
            p.getAsJsonObject().add(t[t.length - 1], value);
        }

        static void delete(JsonElement root, String pointer) {
            String[] t = tokens(pointer);
            JsonElement p = parent(root, t, pointer);
            String last = t[t.length - 1];
            if (p.isJsonObject()) {
                if (p.getAsJsonObject().remove(last) == null) throw new IllegalArgumentException("No '" + last + "' in " + pointer);
            } else if (p.isJsonArray()) {
                JsonArray arr = p.getAsJsonArray();
                arr.remove(index(last, arr.size(), false));
            } else {
                throw new IllegalArgumentException("Parent of " + pointer + " is not a container");
            }
        }
    }

    // =================================================================
    // Templates and skeletons
    // =================================================================

    static final class Templates {
        private Templates() {}

        static JsonObject skeleton(String kind, String id) {
            return switch (kind) {
                case "item" -> parse("{\"id\":\"" + id + "\",\"name\":\"" + cap(id) + "\",\"maxStack\":100,\"tags\":[],\"states\":[\"RAW\"]}");
                case "recipe" -> parse("{\"id\":\"" + id + "\",\"inputs\":[{\"item\":\"iron\",\"state\":\"ORE\",\"amount\":1}],"
                        + "\"stateTransform\":{\"from\":\"ORE\",\"to\":\"INGOT\"},\"craftTime\":30}");
                case "machine" -> parse("{\"id\":\"" + id + "\",\"inputSize\":8,\"outputSize\":8,\"recipes\":[],"
                        + "\"cost\":{\"iron:INGOT\":5},\"description\":\"\"}");
                case "milestone" -> parse("{\"id\":\"" + id + "\",\"name\":\"" + cap(id) + "\",\"text\":\"\","
                        + "\"requires\":{\"iron:INGOT\":10},\"rewards\":{\"plots\":[],\"stockpile\":{},\"message\":\"\"}}");
                case "research" -> parse("{\"id\":\"" + id + "\",\"name\":\"" + cap(id) + "\",\"text\":\"\","
                        + "\"cost\":{\"iron:INGOT\":10},\"requires\":[],\"rewards\":{\"maxTier\":{},\"speed\":{},\"recipes\":[],\"machines\":[]}}");
                default -> throw new IllegalArgumentException("new item|recipe|machine|milestone|research <id>");
            };
        }

        private static String cap(String id) {
            String s = id.replace('_', ' ').replace('-', ' ');
            return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
        }

        static String of(String kind) {
            return switch (kind) {
                case "item" -> String.join("\n",
                    "An item (items.json, array 'items'):",
                    "  { \"id\": \"copper\", \"name\": \"Copper\", \"maxStack\": 100,",
                    "    \"tags\": [\"Smeltable\"],                   free text; tag ingredients match on these",
                    "    \"states\": [\"ORE\", \"INGOT\", \"WIRE\"] }     ORE INGOT NUGGET MOLTEN PLATE WIRE DUST CHUNK GEM PANE ROD RAW",
                    "Only items with the ORE state can be mined.");
                case "recipe" -> String.join("\n",
                    "A recipe (recipes.json, array 'recipes'):",
                    "  { \"id\": \"copper_wire\",",
                    "    \"inputs\": [ { \"item\": \"copper\", \"state\": \"INGOT\", \"amount\": 1 } ],   or { \"tag\": \"Smeltable\", ... }",
                    "    \"outputs\": { \"copper\": { \"state\": \"WIRE\", \"amount\": 2 } },            or \"copper\": 2 (INGOT state)",
                    "    \"craftTime\": 20 }",
                    "Instead of outputs, a state transform re-emits the matched input in a new state:",
                    "    \"stateTransform\": { \"from\": \"ORE\", \"to\": \"INGOT\" }");
                case "machine" -> String.join("\n",
                    "A machine (machines.json, array 'machines'):",
                    "  { \"id\": \"press\", \"inputSize\": 8, \"outputSize\": 8, \"recipes\": [\"ingot_to_plate\"],",
                    "    \"cost\": { \"iron:INGOT\": 10 }, \"description\": \"...\" }",
                    "Kinds: \"kind\": \"producer\" (miner, uses baseTime), \"belt\" (baseTime), \"chest\", \"depot\", \"lab\";",
                    "default is a crafter. A progression needs miner, belt, chest, depot and lab definitions for the tools.");
                case "milestone" -> String.join("\n",
                    "A milestone (milestones.json, array 'milestones'; they complete in order):",
                    "  { \"id\": \"first_ingots\", \"name\": \"First ingots\", \"text\": \"...\",",
                    "    \"requires\": { \"iron:INGOT\": 10 },                         cumulative amounts shipped through depots",
                    "    \"rewards\": { \"plots\": [[0, 1, 0]], \"items\": [\"copper\"],   plots are [y, plotX, plotZ], 8x8 cells",
                    "                 \"stockpile\": { \"iron:INGOT\": 20 }, \"message\": \"...\" } }",
                    "Milestones may NOT grant machines, recipes, maxTier, speed, beltTier or chestSlots (research does).");
                case "research" -> String.join("\n",
                    "A technology (research.json, array 'research'):",
                    "  { \"id\": \"wire_drawing\", \"name\": \"Wire drawing\", \"text\": \"...\",",
                    "    \"cost\": { \"iron:PLATE\": 10 },                   fed into labs while selected",
                    "    \"requires\": [\"basic_metallurgy\"],",
                    "    \"rewards\": { \"recipes\": [\"copper_wire\"], \"machines\": [], \"maxTier\": { \"press\": 2 },",
                    "                 \"speed\": { \"furnace\": 2.0 }, \"beltTier\": 2, \"chestSlots\": 16 } }",
                    "Research may NOT grant plots (milestones do).");
                case "contracts" -> String.join("\n",
                    "contracts.json (whole file):",
                    "  { \"pool\": [\"iron:PLATE\", \"copper:WIRE\"],   products demanded after the last milestone",
                    "    \"minAmount\": 20, \"maxAmount\": 40, \"durationTicks\": 3000,",
                    "    \"rewardPerItem\": { \"iron:INGOT\": 1 }, \"finalMessage\": \"...\" }",
                    "Final victory: every product in the pool fulfilled once.");
                case "start" -> String.join("\n",
                    "The campaign start (milestones.json, object 'start'): a rewards block applied at the beginning,",
                    "exempt from the milestone rule, so it may unlock the starting buildings:",
                    "  \"start\": { \"machines\": [\"miner\", \"furnace\", \"belt\", \"chest\", \"depot\", \"lab\"],",
                    "             \"recipes\": [\"smelting\"], \"items\": [\"iron\"], \"plots\": [[0,0,0]],",
                    "             \"stockpile\": { \"iron:INGOT\": 20 }, \"message\": \"...\" }");
                default -> throw new IllegalArgumentException("template item|recipe|machine|milestone|research|contracts|start");
            };
        }
    }
}
