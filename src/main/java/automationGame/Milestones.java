package automationGame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The campaign's milestone state. Milestones complete in order as soon as
 * the shipped totals (see {@link Statistics#shipped}) reach their
 * requirements; completing the last one is the <b>initial victory</b>, after
 * which {@link Contracts} take over.
 */
public class Milestones {

    private final Progression owner;
    private final Set<String> completed = new LinkedHashSet<>();
    private boolean victory;

    Milestones(Progression owner) {
        this.owner = owner;
    }

    public Set<String> completed() {
        return Collections.unmodifiableSet(completed);
    }

    public boolean isCompleted(String id) {
        return completed.contains(id);
    }

    /** True once every milestone is done (the initial victory). */
    public boolean isVictory() {
        return victory;
    }

    /** The next milestone to complete, or {@code null} after the victory. */
    public Milestone current() {
        for (Milestone m : MilestoneRegistry.all()) {
            if (!completed.contains(m.getId())) return m;
        }
        return null;
    }

    public int index() {
        return completed.size();
    }

    public int total() {
        return MilestoneRegistry.all().size();
    }

    /** Progress of the current milestone per requirement: key -> {shipped, required}. */
    public List<String[]> currentProgress(Factory factory) {
        List<String[]> rows = new ArrayList<>();
        Milestone m = current();
        if (m == null) return rows;
        for (var e : m.getRequires().asMap().entrySet()) {
            long have = factory.getStatistics().shipped(e.getKey());
            rows.add(new String[] {e.getKey(), String.valueOf(Math.min(have, e.getValue())), String.valueOf(e.getValue())});
        }
        return rows;
    }

    public boolean isMet(Factory factory, Milestone m) {
        for (var e : m.getRequires().asMap().entrySet()) {
            if (factory.getStatistics().shipped(e.getKey()) < e.getValue()) return false;
        }
        return true;
    }

    /** Completes every milestone whose requirements are met, in order. */
    public void check(Factory factory) {
        if (victory) return;
        Milestone m;
        while ((m = current()) != null && isMet(factory, m)) {
            complete(factory, m);
        }
        if (current() == null && !victory && !MilestoneRegistry.isEmpty()) {
            victory = true;
            owner.onInitialVictory(factory);
        }
    }

    private void complete(Factory factory, Milestone m) {
        completed.add(m.getId());
        m.getRewards().apply(factory);
        List<String> lines = new ArrayList<>();
        lines.add("MILESTONE " + completed.size() + "/" + total() + " COMPLETE: " + m.getName());
        if (!m.getRewards().message().isEmpty()) lines.add(m.getRewards().message());
        for (String l : m.getRewards().describe()) lines.add("  + " + l);
        Milestone next = current();
        if (next != null) {
            lines.add("  next: " + next.getName() + " - ship " + next.getRequires().describe());
        }
        owner.announce(String.join("\n", lines));
    }

    void restore(Set<String> completedIds, boolean victory) {
        completed.clear();
        completed.addAll(completedIds);
        this.victory = victory;
    }

    /** One line for status panels. */
    public String status(Factory factory) {
        Milestone m = current();
        if (m == null) {
            return victory ? "Milestones: all " + total() + " complete - campaign won" : "Milestones: none defined";
        }
        StringBuilder sb = new StringBuilder("Milestone " + (index() + 1) + "/" + total() + ": " + m.getName());
        for (String[] row : currentProgress(factory)) {
            sb.append("\n  ").append(ItemAmounts.describeKey(row[0])).append(' ').append(row[1]).append('/').append(row[2]);
        }
        return sb.toString();
    }
}
