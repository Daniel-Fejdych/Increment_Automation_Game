package automationGame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * The player's research state: which technologies are done, which one is
 * being researched and how much of its cost labs have consumed so far.
 * Labs call {@link #contribute}; the GUI and console call {@link #start}.
 */
public class Research {

    private final Progression owner;
    private final Set<String> completed = new LinkedHashSet<>();
    private String activeId;
    private final Map<String, Integer> progress = new TreeMap<>();
    private final List<String> queue = new ArrayList<>();

    Research(Progression owner) {
        this.owner = owner;
    }

    // -----------------------------
    // Queries
    // -----------------------------

    public boolean isCompleted(String id) {
        return completed.contains(id);
    }

    public Set<String> completed() {
        return Collections.unmodifiableSet(completed);
    }

    public boolean isActive() {
        return activeId != null;
    }

    public ResearchNode active() {
        return activeId == null ? null : ResearchRegistry.get(activeId);
    }

    /** Whether all prerequisites of {@code node} are done and it is not done itself. */
    public boolean isAvailable(ResearchNode node) {
        if (completed.contains(node.getId())) return false;
        for (String req : node.getRequires()) {
            if (!completed.contains(req)) return false;
        }
        return true;
    }

    /** Technologies that can be started now, in content order. */
    public List<ResearchNode> available() {
        List<ResearchNode> list = new ArrayList<>();
        for (ResearchNode n : ResearchRegistry.all()) {
            if (isAvailable(n)) list.add(n);
        }
        return list;
    }

    /** How many more units of {@code item}/{@code state} the active research needs. */
    public int needs(Item item, ItemState state) {
        ResearchNode a = active();
        if (a == null) return 0;
        String key = Statistics.key(item, state);
        return Math.max(0, a.getCost().get(key) - progress.getOrDefault(key, 0));
    }

    /** What the active research still needs in total. */
    public ItemAmounts remaining() {
        ResearchNode a = active();
        if (a == null) return ItemAmounts.NONE;
        Map<String, Integer> m = new TreeMap<>();
        for (var e : a.getCost().asMap().entrySet()) {
            int left = e.getValue() - progress.getOrDefault(e.getKey(), 0);
            if (left > 0) m.put(e.getKey(), left);
        }
        return new ItemAmounts(m);
    }

    public Map<String, Integer> progress() {
        return Collections.unmodifiableMap(progress);
    }

    /** 0-100 for the active research. */
    public double progressPercent() {
        ResearchNode a = active();
        if (a == null) return 0;
        int total = a.getCost().total();
        int done = progress.values().stream().mapToInt(Integer::intValue).sum();
        return total == 0 ? 100 : Math.min(100.0, 100.0 * done / total);
    }

    // -----------------------------
    // Actions
    // -----------------------------

    /**
     * Starts researching {@code id}. Switching away from a partially done
     * research keeps its progress for when it is resumed.
     *
     * @return a message for the player
     * @throws IllegalArgumentException if unknown or not available
     */
    public String start(String id) {
        ResearchNode node = ResearchRegistry.get(id);
        if (node == null) throw new IllegalArgumentException("Unknown research '" + id + "'");
        if (completed.contains(id)) throw new IllegalArgumentException("'" + node.getName() + "' is already researched");
        if (!isAvailable(node)) {
            throw new IllegalArgumentException("'" + node.getName() + "' requires " + String.join(", ", node.getRequires()));
        }
        if (id.equals(activeId)) return "Already researching " + node.getName();
        activeId = id;
        progress.clear();
        progress.putAll(owner.storedProgress(id));
        return "Researching " + node.getName() + " - labs now accept " + remaining().describe();
    }

    /** Stops the active research (its progress is kept) and starts the next queued one, if any. */
    public void cancel() {
        if (activeId != null) owner.storeProgress(activeId, progress);
        activeId = null;
        progress.clear();
        startNextQueued();
    }

    // -----------------------------
    // Queue
    // -----------------------------

    /** Ids waiting to be researched after the active one, in order. */
    public List<String> queued() {
        return Collections.unmodifiableList(queue);
    }

    /**
     * Adds {@code id} to the queue; it starts automatically when the active
     * research completes and its prerequisites are done.
     *
     * @return a message for the player
     */
    public String queue(String id) {
        ResearchNode node = ResearchRegistry.get(id);
        if (node == null) throw new IllegalArgumentException("Unknown research '" + id + "'");
        if (completed.contains(id)) throw new IllegalArgumentException("'" + node.getName() + "' is already researched");
        if (id.equals(activeId)) return "Already researching " + node.getName();
        if (queue.contains(id)) return "'" + node.getName() + "' is already queued";
        if (!isActive()) return start(id);
        queue.add(id);
        return "Queued " + node.getName() + " (position " + queue.size() + ")";
    }

    public void clearQueue() {
        queue.clear();
    }

    /** Starts the first queued research whose prerequisites are done. */
    private void startNextQueued() {
        while (!queue.isEmpty() && !isActive()) {
            String next = queue.remove(0);
            ResearchNode node = ResearchRegistry.get(next);
            if (node != null && isAvailable(node)) {
                start(next);
                owner.announce("Research queue: started " + node.getName());
            }
        }
    }

    /** Labs report consumed items here. Completes the research when the cost is met. */
    public void contribute(Factory factory, Item item, ItemState state, int amount) {
        ResearchNode a = active();
        if (a == null) return;
        String key = Statistics.key(item, state);
        int need = a.getCost().get(key) - progress.getOrDefault(key, 0);
        if (need <= 0) return;
        progress.merge(key, Math.min(need, amount), Integer::sum);
        if (remaining().isEmpty()) {
            complete(factory, a);
        }
    }

    private void complete(Factory factory, ResearchNode node) {
        completed.add(node.getId());
        activeId = null;
        progress.clear();
        owner.clearStoredProgress(node.getId());
        node.getRewards().apply(factory);
        List<String> lines = new ArrayList<>();
        lines.add("RESEARCH COMPLETE: " + node.getName());
        if (!node.getRewards().message().isEmpty()) lines.add(node.getRewards().message());
        for (String l : node.getRewards().describe()) lines.add("  + " + l);
        List<ResearchNode> next = available();
        if (!next.isEmpty()) {
            lines.add("  now available: " + String.join(", ", next.stream().map(ResearchNode::getId).toList()));
        }
        owner.announce(String.join("\n", lines));
        startNextQueued();
    }

    /** Restores state from a save. */
    void restore(Set<String> completedIds, String active, Map<String, Integer> activeProgress) {
        restore(completedIds, active, activeProgress, List.of());
    }

    void restore(Set<String> completedIds, String active, Map<String, Integer> activeProgress, List<String> queued) {
        completed.clear();
        completed.addAll(completedIds);
        activeId = active != null && ResearchRegistry.get(active) != null ? active : null;
        progress.clear();
        if (activeId != null) progress.putAll(activeProgress);
        queue.clear();
        for (String q : queued) {
            if (ResearchRegistry.get(q) != null && !completed.contains(q)) queue.add(q);
        }
    }

    // -----------------------------
    // Text views
    // -----------------------------

    /** The whole tree as text: {@code [x]} done, {@code [>]} active, {@code [ ]} available, {@code  - } locked. */
    public String tree() {
        StringBuilder sb = new StringBuilder();
        for (ResearchNode n : ResearchRegistry.all()) {
            String mark;
            if (completed.contains(n.getId())) mark = "[x]";
            else if (n.getId().equals(activeId)) mark = "[>]";
            else if (isAvailable(n)) mark = "[ ]";
            else mark = " - ";
            sb.append(mark).append(' ').append(n.getId()).append(": ").append(n.getName());
            if (n.getId().equals(activeId)) {
                sb.append(" (").append(Math.round(progressPercent())).append("%, needs ")
                  .append(remaining().describe()).append(')');
            } else if (!completed.contains(n.getId())) {
                sb.append(" - cost ").append(n.getCost().describe());
                if (!n.getRequires().isEmpty() && !isAvailable(n)) {
                    sb.append(" - requires ").append(String.join(", ", n.getRequires()));
                }
            }
            sb.append('\n');
        }
        return sb.toString().stripTrailing();
    }

    public String describe(String id) {
        ResearchNode n = ResearchRegistry.get(id);
        if (n == null) return "Unknown research '" + id + "'";
        StringBuilder sb = new StringBuilder(n.getName()).append(" (").append(n.getId()).append(")\n");
        if (!n.getText().isEmpty()) sb.append(n.getText()).append('\n');
        sb.append("cost: ").append(n.getCost().describe()).append('\n');
        if (!n.getRequires().isEmpty()) sb.append("requires: ").append(String.join(", ", n.getRequires())).append('\n');
        for (String l : n.getRewards().describe()) sb.append("  + ").append(l).append('\n');
        sb.append(completed.contains(id) ? "status: researched" : isAvailable(n) ? "status: available" : "status: locked");
        return sb.toString();
    }

    /** One line for status panels. */
    public String status() {
        ResearchNode a = active();
        if (a == null) {
            List<ResearchNode> av = available();
            return av.isEmpty() ? "Research: nothing left to research"
                    : "Research: none selected (" + av.size() + " available - 'research list')";
        }
        return "Research: " + a.getName() + " " + Math.round(progressPercent()) + "% - labs need " + remaining().describe()
                + (queue.isEmpty() ? "" : " (queued: " + String.join(", ", queue) + ")");
    }
}
