package automationGame.gui;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * A small form of labelled drop-downs used for tool parameters, so tools
 * never need free-text fields. Choices can be static or supplied lazily
 * (e.g. the item list, which depends on the loaded content).
 */
@SuppressWarnings("serial") // Swing components are never serialised by this application
public class OptionsPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private final Map<String, JComboBox<String>> combos = new LinkedHashMap<>();
    private final Map<String, Supplier<List<String>>> suppliers = new LinkedHashMap<>();
    private int row = 0;

    public OptionsPanel() {
        super(new GridBagLayout());
        setOpaque(true);
    }

    /** Adds a drop-down with fixed choices; {@code preferred} is pre-selected if present. */
    public OptionsPanel choice(String label, List<String> choices, String preferred) {
        return choice(label, () -> choices, preferred);
    }

    /** Adds a drop-down whose choices are recomputed by {@link #refresh()}. */
    public OptionsPanel choice(String label, Supplier<List<String>> choices, String preferred) {
        JComboBox<String> combo = new JComboBox<>();
        combo.setName(label);
        combo.setPrototypeDisplayValue("xxxxxxxxxxxx");
        combos.put(label, combo);
        suppliers.put(label, choices);
        fill(combo, choices.get(), preferred);

        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(2, 2, 2, 2);
        gc.anchor = GridBagConstraints.WEST;
        gc.gridy = row;
        gc.gridx = 0;
        add(new JLabel(label + ":"), gc);
        gc.gridx = 1;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.weightx = 1;
        add(combo, gc);
        row++;
        return this;
    }

    private static void fill(JComboBox<String> combo, List<String> choices, String preferred) {
        Object current = combo.getSelectedItem();
        combo.removeAllItems();
        for (String c : choices) combo.addItem(c);
        if (current != null && choices.contains(current.toString())) {
            combo.setSelectedItem(current);
        } else if (preferred != null && choices.contains(preferred)) {
            combo.setSelectedItem(preferred);
        }
    }

    /** Re-reads every lazily supplied choice list (call after content was loaded). */
    public void refresh() {
        for (var e : suppliers.entrySet()) {
            fill(combos.get(e.getKey()), e.getValue().get(), null);
        }
    }

    /** The selected value of the drop-down with {@code label}, or {@code "-"} if nothing is selected. */
    public String value(String label) {
        JComboBox<String> combo = combos.get(label);
        if (combo == null) throw new IllegalArgumentException("No option " + label);
        Object v = combo.getSelectedItem();
        return v == null ? "-" : v.toString();
    }

    public void select(String label, String value) {
        JComboBox<String> combo = combos.get(label);
        if (combo == null) throw new IllegalArgumentException("No option " + label);
        combo.setSelectedItem(value);
    }

    public Map<String, JComboBox<String>> combos() {
        return combos;
    }
}
