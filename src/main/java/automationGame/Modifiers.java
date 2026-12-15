package automationGame;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/**
 * Global multipliers granted by progression (research). Machines and belts
 * multiply their tier speed by {@link #speed(String)} of their type id; the
 * wildcard type {@code "*"} applies to everything.
 */
public class Modifiers {

    public static final String ALL = "*";

    private final Map<String, Double> speed = new TreeMap<>();

    /** Effective speed multiplier for a building type (tier not included). */
    public double speed(String typeId) {
        return speed.getOrDefault(typeId, 1.0) * speed.getOrDefault(ALL, 1.0);
    }

    /** Multiplies the speed bonus of {@code typeId} (or {@link #ALL}) by {@code factor}. */
    public void multiplySpeed(String typeId, double factor) {
        if (factor <= 0) throw new IllegalArgumentException("Speed factor must be positive");
        speed.merge(typeId, factor, (a, b) -> a * b);
    }

    public void setSpeed(String typeId, double factor) {
        if (factor <= 0) throw new IllegalArgumentException("Speed factor must be positive");
        speed.put(typeId, factor);
    }

    public Map<String, Double> speedBonuses() {
        return Collections.unmodifiableMap(speed);
    }

    public void clear() {
        speed.clear();
    }

    public String summary() {
        if (speed.isEmpty()) return "no speed bonuses";
        StringBuilder sb = new StringBuilder();
        for (var e : speed.entrySet()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(e.getKey().equals(ALL) ? "everything" : e.getKey()).append(" x").append(fmt(e.getValue()));
        }
        return sb.toString();
    }

    static String fmt(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.format(java.util.Locale.ROOT, "%.2f", d);
    }
}
