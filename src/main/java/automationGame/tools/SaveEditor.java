package automationGame.tools;

import automationGame.ContentLoader;
import automationGame.Factory;
import automationGame.InventoryAccess;
import automationGame.Item;
import automationGame.ItemAmounts;
import automationGame.ItemRegistry;
import automationGame.Launcher;
import automationGame.MachineInventory;
import automationGame.Milestone;
import automationGame.MilestoneRegistry;
import automationGame.Position;
import automationGame.Progression;
import automationGame.ProgressionPack;
import automationGame.ProgressionPacks;
import automationGame.SaveEdits;
import automationGame.SaveGame;
import automationGame.Unlocks;
import automationGame.WorldEntity;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

/**
 * <b>Debug tool, not part of the game:</b> edits a save file. The save is
 * loaded into a real {@link Factory} (with its progression pack), edited
 * through the game's own model, verified by a write/read round trip, and
 * written back - so the game can always load the result.
 * <pre>
 * java -cp ... automationGame.tools.SaveEditor &lt;save.json&gt; [-o out.json] [-e "cmd; cmd; ..."]
 *     [--progressions &lt;dir&gt;] [--saves &lt;dir&gt;]
 * </pre>
 * Without {@code -e} the editor reads commands from standard input. Type
 * {@code help} for the command list.
 */
public final class SaveEditor {

    public static final String HELP = String.join("\n",
        "Save editor commands:",
        "  show                                  overview: pack, tick, stockpile, unlocks, campaign state",
        "  entities | inspect <x> <y> <z>        list buildings / show one with its inventories",
        "  tick <n>                              set the tick counter",
        "  stockpile add|set|remove <item:STATE> <n> | stockpile clear",
        "  unlock machine|item|recipe <id> | unlock tier <machine> <n> | unlock belt <n> | unlock chest <n>",
        "  unlock plot <y> <px> <pz> | unlock all        (all = sandbox rules: everything allowed)",
        "  lock machine|item|recipe <id> | lock plot <y> <px> <pz> | lock restrict   (restrict = campaign rules)",
        "  milestone list | complete <id>|all | reset",
        "  research list | complete <id>|all | start <id> | cancel | reset",
        "  contracts enable | finish | reset",
        "  modifier set <type|*> <factor> | modifier clear",
        "  inventory <x> <y> <z> input|output add|set|clear <item:STATE> <n>",
        "  entity remove <x> <y> <z> | entity tier <x> <y> <z> <n>",
        "  sandbox | campaign                    convert the save to a sandbox / restart the campaign state",
        "  cmd <game command>                    run a normal game command (costs and unlocks apply)",
        "  free <game command>                   run a game command ignoring costs and unlocks",
        "  verify                                check that the save still loads",
        "  save [file]                           verify and write (default: the file given on the command line)",
        "  help | quit");

    private final Factory factory;
    private final ProgressionPack pack;
    private final Path source;
    private Path output;
    private final PrintStream out;
    private boolean dirty;

    public SaveEditor(Path source, Path output, PrintStream out) throws IOException, SaveGame.SaveException,
            ContentLoader.ContentException {
        this.source = source;
        this.output = output == null ? source : output;
        this.out = out;
        Launcher.Launch launch = Launcher.forSave(source);
        this.pack = launch.pack();
        this.factory = Launcher.apply(launch);
    }

    public Factory factory() {
        return factory;
    }

    public static void main(String[] args) {
        Path file = null;
        Path output = null;
        String script = null;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "-o" -> output = Path.of(args[++i]);
                case "-e" -> script = args[++i];
                case "--progressions" -> ProgressionPacks.setExternalDir(Path.of(args[++i]));
                case "--saves" -> ProgressionPacks.setSavesDir(Path.of(args[++i]));
                case "-h", "--help" -> {
                    System.out.println("Usage: SaveEditor <save.json> [-o out.json] [-e \"cmd; cmd\"] [--progressions <dir>] [--saves <dir>]");
                    System.out.println(HELP);
                    return;
                }
                default -> file = Path.of(args[i]);
            }
        }
        if (file == null) {
            System.err.println("Usage: SaveEditor <save.json> [-o out.json] [-e \"cmd; cmd\"]");
            System.exit(2);
        }
        try {
            SaveEditor editor = new SaveEditor(file, output, System.out);
            System.out.println("Loaded " + file + " (" + editor.pack.name() + ", tick " + editor.factory.getTickCount()
                    + ", " + editor.factory.getEntities().size() + " buildings)");
            boolean ok;
            if (script != null) {
                ok = editor.runScript(script);
            } else {
                System.out.println("Type 'help' for commands, 'save' to write, 'quit' to leave.");
                ok = editor.runInteractive(new Scanner(System.in));
            }
            System.exit(ok ? 0 : 1);
        } catch (IOException | SaveGame.SaveException | ContentLoader.ContentException e) {
            System.err.println("Cannot open " + file + ": " + e.getMessage());
            System.exit(1);
        }
    }

    /** Runs semicolon-separated commands; returns false if any failed. */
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
            out.print("edit> ");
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

    /** Executes one editor command; prints the result; returns false on error. */
    public boolean execute(String line) {
        String[] parts = line.trim().split("\\s+");
        String cmd = parts[0].toLowerCase();
        String[] a = Arrays.copyOfRange(parts, 1, parts.length);
        try {
            switch (cmd) {
                case "help" -> out.println(HELP);
                case "show" -> show();
                case "entities" -> entities();
                case "inspect" -> out.println(SaveEdits.run(factory, "inspect - - - " + a[0] + " " + a[1] + " " + a[2]));
                case "tick" -> change(() -> SaveEdits.setTick(factory, Long.parseLong(a[0])), "tick = " + a[0]);
                case "stockpile" -> stockpile(a);
                case "unlock" -> unlock(a, true);
                case "lock" -> unlock(a, false);
                case "milestone" -> milestone(a);
                case "research" -> research(a);
                case "contracts" -> contracts(a);
                case "modifier" -> modifier(a);
                case "inventory" -> inventory(a);
                case "entity" -> entity(a);
                case "sandbox" -> change(() -> SaveEdits.makeSandbox(factory), "save is now a sandbox");
                case "campaign" -> change(() -> SaveEdits.makeCampaign(factory), "campaign state restarted (buildings kept)");
                case "cmd" -> change(() -> out.println(SaveEdits.run(factory, line.substring(3).trim())), null);
                case "free" -> change(() -> out.println(SaveEdits.runFree(factory, line.substring(4).trim())), null);
                case "verify" -> {
                    SaveEdits.verify(factory);
                    out.println("OK - the save loads.");
                }
                case "save" -> save(a.length > 0 ? Path.of(a[0]) : output);
                case "quit", "exit" -> { /* handled by the loop */ }
                default -> throw new IllegalArgumentException("Unknown command '" + cmd + "' (try 'help')");
            }
            return true;
        } catch (ArrayIndexOutOfBoundsException e) {
            out.println("Error: missing argument (see 'help')");
        } catch (RuntimeException | SaveGame.SaveException | IOException e) {
            out.println("Error: " + e.getMessage());
        }
        return false;
    }

    private void change(Runnable r, String message) {
        r.run();
        dirty = true;
        if (message != null) out.println(message);
    }

    // -----------------------------
    // Commands
    // -----------------------------

    private void show() {
        out.println("Progression: " + pack + "   file: " + source);
        out.println("Tick: " + factory.getTickCount() + "   buildings: " + factory.getEntities().size()
                + "   mode: " + (factory.isCampaign() ? "campaign" : "sandbox"));
        out.println(factory.getStockpile().summary());
        out.println(factory.getUnlocks().toString());
        out.println("Bonuses: " + factory.getModifiers().summary());
        if (factory.isCampaign()) {
            Progression p = factory.getProgression();
            out.println(p.milestones().status(factory));
            out.println(p.research().status());
            out.println(p.contracts().status(factory));
        }
    }

    private void entities() {
        List<Position> positions = new ArrayList<>(factory.getEntities().keySet());
        positions.sort((p, q) -> p.y() != q.y() ? Integer.compare(p.y(), q.y())
                : p.z() != q.z() ? Integer.compare(p.z(), q.z()) : Integer.compare(p.x(), q.x()));
        for (Position pos : positions) {
            out.println(pos + "  " + Factory.formatEntity(factory.getEntityAt(pos)));
        }
        if (positions.isEmpty()) out.println("(no buildings)");
    }

    private void stockpile(String[] a) {
        switch (a[0]) {
            case "clear" -> change(() -> factory.getStockpile().clear(), "stockpile cleared");
            case "add" -> change(() -> factory.getStockpile().add(key(a[1]), Long.parseLong(a[2])), null);
            case "remove" -> change(() -> {
                long n = Math.min(Long.parseLong(a[2]), factory.getStockpile().count(key(a[1])));
                factory.getStockpile().take(ItemAmounts.of(key(a[1]), (int) n));
            }, null);
            case "set" -> change(() -> {
                long have = factory.getStockpile().count(key(a[1]));
                long want = Long.parseLong(a[2]);
                if (want > have) factory.getStockpile().add(key(a[1]), want - have);
                else factory.getStockpile().take(ItemAmounts.of(key(a[1]), (int) (have - want)));
            }, null);
            default -> throw new IllegalArgumentException("stockpile add|set|remove <item:STATE> <n> | clear");
        }
        out.println(factory.getStockpile().summary());
    }

    private String key(String key) {
        ItemAmounts.validateKey(key);
        Item item = ItemRegistry.get(ItemAmounts.itemId(key));
        if (item == null) throw new IllegalArgumentException("Unknown item in '" + key + "'");
        if (!item.supportsState(ItemAmounts.state(key))) {
            throw new IllegalArgumentException(item.getId() + " has no state " + ItemAmounts.state(key));
        }
        return key;
    }

    private void unlock(String[] a, boolean grant) {
        Unlocks u = factory.getUnlocks();
        String what = a[0];
        Runnable r = switch (what) {
            case "machine" -> grant ? () -> u.unlockMachine(a[1]) : () -> u.lockMachine(a[1]);
            case "item" -> grant ? () -> u.unlockItem(a[1]) : () -> u.lockItem(a[1]);
            case "recipe" -> grant ? () -> u.unlockRecipe(a[1]) : () -> u.lockRecipe(a[1]);
            case "plot" -> grant ? () -> u.unlockPlot(i(a[1]), i(a[2]), i(a[3])) : () -> u.lockPlot(i(a[1]), i(a[2]), i(a[3]));
            case "tier" -> () -> u.setMaxTier(a[1], i(a[2]));
            case "belt" -> () -> u.setMaxBeltTier(i(a[1]));
            case "chest" -> () -> u.setMaxChestSlots(i(a[1]));
            case "all" -> u::allowEverything;
            case "restrict" -> u::restrict;
            default -> throw new IllegalArgumentException("unlock machine|item|recipe|plot|tier|belt|chest|all, lock ...|restrict");
        };
        change(r, u.toString());
    }

    private void milestone(String[] a) {
        Progression p = campaign();
        switch (a[0]) {
            case "list" -> {
                for (Milestone m : MilestoneRegistry.all()) {
                    out.println((p.milestones().isCompleted(m.getId()) ? "[x] " : "[ ] ") + m.getId() + " - ship "
                            + m.getRequires().describe());
                }
            }
            case "complete" -> change(() -> out.println("completed: " + (a[1].equals("all")
                    ? SaveEdits.completeAllMilestones(factory) : SaveEdits.completeMilestone(factory, a[1]))), null);
            case "reset" -> change(() -> SaveEdits.resetMilestones(factory), "milestones reset");
            default -> throw new IllegalArgumentException("milestone list | complete <id>|all | reset");
        }
    }

    private void research(String[] a) {
        Progression p = campaign();
        switch (a[0]) {
            case "list" -> out.println(p.research().tree());
            case "complete" -> change(() -> out.println("completed: " + (a[1].equals("all")
                    ? SaveEdits.completeAllResearch(factory) : SaveEdits.completeResearch(factory, a[1]))), null);
            case "start" -> change(() -> out.println(p.research().start(a[1])), null);
            case "cancel" -> change(p.research()::cancel, "research cancelled");
            case "reset" -> change(() -> SaveEdits.resetResearch(factory), "research reset");
            default -> throw new IllegalArgumentException("research list | complete <id>|all | start <id> | cancel | reset");
        }
    }

    private void contracts(String[] a) {
        Progression p = campaign();
        switch (a[0]) {
            case "enable" -> change(() -> SaveEdits.enableContracts(factory), p.contracts().status(factory));
            case "finish" -> change(() -> SaveEdits.finishContracts(factory), "final victory set");
            case "reset" -> change(() -> SaveEdits.resetContracts(factory), "contracts reset");
            default -> throw new IllegalArgumentException("contracts enable | finish | reset");
        }
    }

    private void modifier(String[] a) {
        switch (a[0]) {
            case "set" -> change(() -> factory.getModifiers().setSpeed(a[1], Double.parseDouble(a[2])), null);
            case "clear" -> change(() -> factory.getModifiers().clear(), null);
            default -> throw new IllegalArgumentException("modifier set <type|*> <factor> | clear");
        }
        out.println("Bonuses: " + factory.getModifiers().summary());
    }

    private void inventory(String[] a) {
        Position pos = new Position(i(a[0]), i(a[1]), i(a[2]));
        WorldEntity e = factory.getEntityAt(pos);
        if (!(e instanceof InventoryAccess ia)) throw new IllegalArgumentException("No inventory at " + pos);
        MachineInventory inv = a[3].equals("input") ? ia.getInputInventory() : a[3].equals("output") ? ia.getOutputInventory()
                : null;
        if (inv == null) throw new IllegalArgumentException("inventory <x> <y> <z> input|output add|set|clear ...");
        switch (a[4]) {
            case "clear" -> change(() -> {
                for (var s : List.copyOf(inv.getStacks())) inv.removeStack(s);
            }, null);
            case "add" -> change(() -> {
                Item item = ItemRegistry.require(ItemAmounts.itemId(key(a[5])));
                if (!inv.addItem(item, ItemAmounts.state(a[5]), i(a[6]))) {
                    throw new IllegalArgumentException("does not fit (capacity " + inv.getCapacity() + " slots)");
                }
            }, null);
            case "set" -> change(() -> {
                Item item = ItemRegistry.require(ItemAmounts.itemId(key(a[5])));
                for (var s : List.copyOf(inv.getStacks())) {
                    if (s.getItem() == item && s.getState() == ItemAmounts.state(a[5])) inv.removeStack(s);
                }
                if (i(a[6]) > 0 && !inv.addItem(item, ItemAmounts.state(a[5]), i(a[6]))) {
                    throw new IllegalArgumentException("does not fit (capacity " + inv.getCapacity() + " slots)");
                }
            }, null);
            default -> throw new IllegalArgumentException("inventory <x> <y> <z> input|output add|set|clear <item:STATE> <n>");
        }
        out.println(inv.toString());
    }

    private void entity(String[] a) {
        Position pos = new Position(i(a[1]), i(a[2]), i(a[3]));
        switch (a[0]) {
            case "remove" -> change(() -> {
                WorldEntity removed = factory.removeEntity(pos);
                out.println(removed == null ? "nothing at " + pos : "removed " + removed);
            }, null);
            case "tier" -> change(() -> out.println("now " + Factory.formatEntity(SaveEdits.setTier(factory, pos, i(a[4])))), null);
            default -> throw new IllegalArgumentException("entity remove <x> <y> <z> | entity tier <x> <y> <z> <n>");
        }
    }

    private void save(Path file) throws IOException, SaveGame.SaveException {
        SaveEdits.verify(factory);
        if (file.getParent() != null) Files.createDirectories(file.getParent());
        SaveGame.save(factory, file);
        dirty = false;
        output = file;
        out.println("Saved " + file + " (verified: it loads)");
    }

    private Progression campaign() {
        if (!factory.isCampaign()) throw new IllegalStateException("This save is a sandbox; use 'campaign' to add a campaign state");
        return factory.getProgression();
    }

    private static int i(String s) {
        return Integer.parseInt(s);
    }
}
