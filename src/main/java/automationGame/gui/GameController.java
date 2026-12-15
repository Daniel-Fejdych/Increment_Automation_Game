package automationGame.gui;

import automationGame.Belt;
import automationGame.CommandProcessor;
import automationGame.Depot;
import automationGame.Factory;
import automationGame.InventoryAccess;
import automationGame.Lab;
import automationGame.Machine;
import automationGame.Position;
import automationGame.Progression;
import automationGame.ResearchNode;
import automationGame.WorldEntity;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.swing.Timer;

/**
 * State and actions of the GUI, independent of any Swing component so it can
 * be unit tested headless. Swing panels observe it through {@link Listener}
 * and call its methods in response to clicks.
 * <p>
 * All world mutations go through {@link CommandProcessor} so the GUI, the
 * console and the log all speak the same command language; the output of
 * every command is appended to {@link #log()}.
 */
public class GameController {

    /** What changed, so listeners can repaint only what they need. */
    public enum Change { WORLD, SELECTION, LAYER, LOG, STYLE, TOOL, VIEW, RUNNING, PROGRESSION }

    public interface Listener {
        void changed(Change change);
    }

    /** Simulation speeds offered by the Run control, in ticks per second. */
    public static final int[] SPEEDS = {1, 5, 20, 60, 240};

    private static final int MAX_LOG_LINES = 400;

    private final Factory factory;
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private final List<String> log = new ArrayList<>();
    private final List<Tool> tools;

    private int layer = 0;
    private Position selected;
    private Position connectSource;
    private GuiStyle style = Styles.DEFAULT;
    private Tool tool;
    private boolean ghostLayers = true;

    private Timer timer;
    private int ticksPerSecond = SPEEDS[3];
    private boolean running;

    public GameController(Factory factory) {
        this(factory, Tools.standard());
    }

    public GameController(Factory factory, List<Tool> tools) {
        if (factory == null) throw new IllegalArgumentException("factory must not be null");
        if (tools == null || tools.isEmpty()) throw new IllegalArgumentException("at least one tool is required");
        this.factory = factory;
        this.tools = List.copyOf(tools);
        this.tool = this.tools.get(0);
        log("Welcome. Pick a tool on the palette and click the grid. Right-click a cell for actions.");
    }

    // -----------------------------
    // Listeners
    // -----------------------------

    public void addListener(Listener l) {
        listeners.add(l);
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    private void fire(Change change) {
        for (Listener l : listeners) l.changed(change);
    }

    // -----------------------------
    // Commands and simulation
    // -----------------------------

    public Factory factory() {
        return factory;
    }

    /**
     * Executes a command line through {@link CommandProcessor}, logs the
     * command and its output and returns the output.
     */
    public String run(String commandLine) {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        boolean keepRunning;
        try (PrintStream ps = new PrintStream(buf, true, StandardCharsets.UTF_8)) {
            keepRunning = CommandProcessor.processUserInput(factory, commandLine, ps);
        }
        String out = buf.toString(StandardCharsets.UTF_8).replaceAll("\u001B\\[[0-9;]*m", "").stripTrailing();
        log("> " + commandLine);
        if (!out.isEmpty()) {
            for (String line : out.split("\\R")) log(line);
        }
        fire(Change.WORLD);
        announce();
        if (!keepRunning) {
            setRunning(false);
            fire(Change.RUNNING);
        }
        return out;
    }

    /** Advances the simulation by {@code n} ticks. */
    public void tick(int n) {
        synchronized (factory) {
            factory.tick(n);
        }
        fire(Change.WORLD);
        announce();
    }

    /** Moves queued progression messages (milestones, research, contracts) into the log. */
    private void announce() {
        Progression p = factory.getProgression();
        if (p == null) return;
        List<String> msgs;
        synchronized (factory) {
            msgs = p.drainMessages();
        }
        for (String m : msgs) {
            for (String line : m.split("\\R")) log("* " + line);
            fire(Change.PROGRESSION);
        }
    }

    // -----------------------------
    // Campaign
    // -----------------------------

    public boolean isCampaign() {
        return factory.isCampaign();
    }

    /** Multi-line campaign overview, or a sandbox note. */
    public String campaignStatus() {
        synchronized (factory) {
            Progression p = factory.getProgression();
            if (p == null) return "Sandbox - everything is unlocked and free.\nStart without --sandbox for the campaign.";
            return p.status(factory);
        }
    }

    /** Research that can be started now, excluding the active one (empty in the sandbox). */
    public List<ResearchNode> availableResearch() {
        synchronized (factory) {
            Progression p = factory.getProgression();
            if (p == null) return List.of();
            ResearchNode active = p.research().active();
            return p.research().available().stream().filter(n -> n != active).toList();
        }
    }

    /** Starts the research, or queues it if another one is active. */
    public void startResearch(String id) {
        run("research " + id);
    }

    /** Rebuilds the building at {@code pos} one tier higher (the upgrade command). */
    public void upgrade(Position pos) {
        WorldEntity e = entityAt(pos);
        int tier = e instanceof Belt b ? b.getTier() : e instanceof Machine m ? m.getTier() : 0;
        if (tier > 0) run("upgrade " + (tier + 1) + " - - " + pos.x() + " " + pos.y() + " " + pos.z());
    }

    /** Research that can be started now, including the active one (empty in the sandbox). */
    public List<ResearchNode> availableOrQueueableResearch() {
        synchronized (factory) {
            Progression p = factory.getProgression();
            if (p == null) return List.of();
            ResearchNode active = p.research().active();
            List<String> queued = p.research().queued();
            return p.research().available().stream()
                    .filter(n -> n != active && !queued.contains(n.getId())).toList();
        }
    }

    /** True while a research is running (the panel's button then queues). */
    public boolean isResearching() {
        synchronized (factory) {
            Progression p = factory.getProgression();
            return p != null && p.research().isActive();
        }
    }

    public void saveTo(java.nio.file.Path file) {
        run("save " + file);
    }

    public void loadFrom(java.nio.file.Path file) {
        run("load " + file);
        fire(Change.LAYER);
        fire(Change.SELECTION);
    }

    public long tickCount() {
        return factory.getTickCount();
    }

    public boolean isRunning() {
        return running;
    }

    public int ticksPerSecond() {
        return ticksPerSecond;
    }

    public void setTicksPerSecond(int tps) {
        if (tps < 1) throw new IllegalArgumentException("ticks per second must be positive");
        this.ticksPerSecond = tps;
        if (running) {
            stopTimer();
            startTimer();
        }
        fire(Change.RUNNING);
    }

    /** Starts or stops continuous simulation at {@link #ticksPerSecond()}. */
    public void setRunning(boolean run) {
        if (run == running) return;
        running = run;
        if (run) startTimer();
        else stopTimer();
        fire(Change.RUNNING);
    }

    public void toggleRunning() {
        setRunning(!running);
    }

    /** Timer period in milliseconds and ticks per period for a speed. */
    static int[] timerPlan(int tps) {
        int delay = Math.max(16, 1000 / tps);
        int ticks = Math.max(1, (int) Math.round(tps * delay / 1000.0));
        return new int[] {delay, ticks};
    }

    private void startTimer() {
        int[] plan = timerPlan(ticksPerSecond);
        timer = new Timer(plan[0], e -> tick(plan[1]));
        timer.setCoalesce(true);
        timer.start();
    }

    private void stopTimer() {
        if (timer != null) {
            timer.stop();
            timer = null;
        }
    }

    // -----------------------------
    // Layer, selection, tools
    // -----------------------------

    public int layer() {
        return layer;
    }

    public void setLayer(int y) {
        if (y == layer) return;
        layer = y;
        fire(Change.LAYER);
    }

    public void layerUp() {
        setLayer(layer + 1);
    }

    public void layerDown() {
        setLayer(layer - 1);
    }

    public Position selected() {
        return selected;
    }

    public void select(Position pos) {
        selected = pos;
        fire(Change.SELECTION);
    }

    public Position connectSource() {
        return connectSource;
    }

    public void setConnectSource(Position pos) {
        connectSource = pos;
        fire(Change.SELECTION);
    }

    public List<Tool> tools() {
        return tools;
    }

    public Tool tool() {
        return tool;
    }

    public void setTool(Tool t) {
        if (t == null || !tools.contains(t)) throw new IllegalArgumentException("unknown tool");
        if (t == tool) return;
        tool = t;
        if (connectSource != null) setConnectSource(null);
        fire(Change.TOOL);
    }

    /** Selects the tool with the given keyboard shortcut, if any. */
    public boolean selectToolByKey(char key) {
        for (Tool t : tools) {
            if (t.key() == key) {
                setTool(t);
                return true;
            }
        }
        return false;
    }

    public boolean ghostLayers() {
        return ghostLayers;
    }

    public void setGhostLayers(boolean on) {
        ghostLayers = on;
        fire(Change.VIEW);
    }

    // -----------------------------
    // Style
    // -----------------------------

    public GuiStyle style() {
        return style;
    }

    public void setStyle(GuiStyle s) {
        if (s == null) throw new IllegalArgumentException("style must not be null");
        style = s;
        log("Style: " + s.name() + " - " + s.description());
        fire(Change.STYLE);
    }

    public void nextStyle(int step) {
        setStyle(Styles.next(style, step));
    }

    // -----------------------------
    // Queries for the view
    // -----------------------------

    public WorldEntity entityAt(Position pos) {
        synchronized (factory) {
            return factory.getEntityAt(pos);
        }
    }

    public CellInfo cellInfo(Position pos) {
        synchronized (factory) {
            return CellInfo.of(factory.getEntityAt(pos), pos);
        }
    }

    /** Multi-line description of the entity at {@code pos} for the inspector. */
    public String describe(Position pos) {
        if (pos == null) {
            synchronized (factory) {
                return "Nothing selected - click a cell to inspect it.\n\n" + factory.getStatistics().summary();
            }
        }
        synchronized (factory) {
            WorldEntity e = factory.getEntityAt(pos);
            if (e == null) return "Empty cell " + pos + ".";
            StringBuilder sb = new StringBuilder();
            sb.append(Factory.formatEntity(e)).append(" at ").append(pos).append('\n');
            if (e instanceof Machine m) sb.append("Status: ").append(m.getStatus()).append('\n');
            if (e instanceof Belt b) sb.append("Status: ").append(b.getStatus()).append('\n');
            if (e instanceof InventoryAccess ia) {
                if (ia.getInputInventory() == ia.getOutputInventory()) {
                    sb.append(ia.getInputInventory()).append('\n');
                } else {
                    if (ia.getInputInventory().getCapacity() > 0) {
                        sb.append("Input ").append(ia.getInputInventory()).append('\n');
                    }
                    sb.append("Output ").append(ia.getOutputInventory()).append('\n');
                }
            }
            if (e instanceof Belt b) {
                sb.append("Pulls from: ").append(b.getInput() == null ? "-" : b.getInput()).append('\n');
                sb.append("Pushes to:  ").append(b.getOutput() == null ? "-" : b.getOutput()).append('\n');
            }
            if (e instanceof Depot d) {
                sb.append("DEPOT: ").append(Depot.DESCRIPTION).append('\n');
                sb.append("Shipped so far: ").append(d.getShippedTotal()).append('\n');
            }
            if (e instanceof Lab) {
                sb.append("LAB: ").append(Lab.DESCRIPTION).append('\n');
                Progression p = factory.getProgression();
                if (p != null) sb.append(p.research().status()).append('\n');
            }
            return sb.toString().stripTrailing();
        }
    }

    /** Bounding box of all entities on {@code y}, or {@code null} if the layer is empty. */
    public int[] layerBounds(int y) {
        synchronized (factory) {
            int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
            for (Position p : factory.getEntities().keySet()) {
                if (p.y() != y) continue;
                minX = Math.min(minX, p.x());
                maxX = Math.max(maxX, p.x());
                minZ = Math.min(minZ, p.z());
                maxZ = Math.max(maxZ, p.z());
            }
            return minX == Integer.MAX_VALUE ? null : new int[] {minX, maxX, minZ, maxZ};
        }
    }

    // -----------------------------
    // Log
    // -----------------------------

    public List<String> log() {
        return Collections.unmodifiableList(log);
    }

    public void log(String line) {
        log.add(line);
        while (log.size() > MAX_LOG_LINES) log.remove(0);
        fire(Change.LOG);
    }
}
