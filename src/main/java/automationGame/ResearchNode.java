package automationGame;

import java.util.List;

/**
 * One technology: pay the cost by feeding the listed items into labs, and
 * the rewards are granted. Research is the <em>only</em> source of better
 * machines: higher tiers, speed bonuses, new recipes and new building
 * types. It never grants land.
 */
public final class ResearchNode {
    private final String id;
    private final String name;
    private final String text;
    private final ItemAmounts cost;
    private final List<String> requires;
    private final Rewards rewards;

    public ResearchNode(String id, String name, String text, ItemAmounts cost, List<String> requires, Rewards rewards) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Research id must not be blank");
        if (cost == null || cost.isEmpty()) throw new IllegalArgumentException("Research '" + id + "' must have a cost");
        if (rewards != null && rewards.expandsSpace()) {
            throw new IllegalArgumentException("Research '" + id + "' may not grant plots: only milestones expand space");
        }
        this.id = id;
        this.name = name == null ? id : name;
        this.text = text == null ? "" : text;
        this.cost = cost;
        this.requires = requires == null ? List.of() : List.copyOf(requires);
        this.rewards = rewards == null ? Rewards.none() : rewards;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getText() {
        return text;
    }

    /** Items that labs must consume to complete this research. */
    public ItemAmounts getCost() {
        return cost;
    }

    /** Ids of research that must be completed first. */
    public List<String> getRequires() {
        return requires;
    }

    public Rewards getRewards() {
        return rewards;
    }

    @Override
    public String toString() {
        return "Research[" + id + "]";
    }
}
