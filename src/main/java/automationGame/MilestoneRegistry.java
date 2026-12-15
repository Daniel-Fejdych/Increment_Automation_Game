package automationGame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The ordered campaign milestones loaded from {@code milestones.json}. */
public final class MilestoneRegistry {
    private static final List<Milestone> ORDER = new ArrayList<>();
    private static Rewards start = Rewards.none();

    private MilestoneRegistry() {}

    /** What a new campaign starts with (land, kit, basic buildings); applied before the first milestone. */
    public static Rewards start() {
        return start;
    }

    public static void setStart(Rewards rewards) {
        start = rewards == null ? Rewards.none() : rewards;
    }

    public static void register(Milestone m) {
        for (Milestone existing : ORDER) {
            if (existing.getId().equals(m.getId())) {
                throw new IllegalArgumentException("Duplicate milestone id '" + m.getId() + "'");
            }
        }
        ORDER.add(m);
    }

    public static List<Milestone> all() {
        return Collections.unmodifiableList(ORDER);
    }

    public static Milestone get(String id) {
        for (Milestone m : ORDER) {
            if (m.getId().equals(id)) return m;
        }
        return null;
    }

    public static boolean isEmpty() {
        return ORDER.isEmpty();
    }

    public static void clear() {
        ORDER.clear();
        start = Rewards.none();
    }
}
