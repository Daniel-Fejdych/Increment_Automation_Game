package automationGame;

/**
 * One step of the campaign: ship the required items through depots and the
 * rewards are granted. Milestones are the <em>only</em> source of new land
 * (plots); they may also unlock new ores and gift materials, but never
 * better machines - that is what research is for.
 */
public final class Milestone {
    private final String id;
    private final String name;
    private final String text;
    private final ItemAmounts requires;
    private final Rewards rewards;

    public Milestone(String id, String name, String text, ItemAmounts requires, Rewards rewards) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Milestone id must not be blank");
        if (rewards != null && rewards.improvesMachines()) {
            throw new IllegalArgumentException("Milestone '" + id
                    + "' may not improve machines (maxTier/speed/recipes/machines/belts/chests): only research does");
        }
        this.id = id;
        this.name = name == null ? id : name;
        this.text = text == null ? "" : text;
        this.requires = requires == null ? ItemAmounts.NONE : requires;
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

    /** Items that must have been shipped (cumulative, through depots). */
    public ItemAmounts getRequires() {
        return requires;
    }

    public Rewards getRewards() {
        return rewards;
    }

    @Override
    public String toString() {
        return "Milestone[" + id + "]";
    }
}
