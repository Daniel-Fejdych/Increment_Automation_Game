package automationGame.gui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JToggleButton;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.text.JTextComponent;

/** Font and component styling helpers shared by the GUI classes. */
public final class Ui {
    private Ui() {}

    private static Set<String> installedFamilies;

    /** Picks the first installed family from {@code preferred}, else the logical Monospaced font. */
    public static synchronized Font pickFont(List<String> preferred, int style, int size) {
        if (installedFamilies == null) {
            installedFamilies = new HashSet<>();
            try {
                for (String f : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()) {
                    installedFamilies.add(f.toLowerCase());
                }
            } catch (Throwable ignored) {
                // no font subsystem: fall through to the logical font
            }
        }
        for (String family : preferred) {
            if (installedFamilies.contains(family.toLowerCase())) {
                return new Font(family, style, size);
            }
        }
        return new Font(Font.MONOSPACED, style, size);
    }

    /** Installs the cross-platform look and feel so custom colours render the same everywhere. */
    public static void installLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {
            // keep whatever is installed
        }
    }

    /** A border in the style's {@link BorderKind}, optionally with a title. */
    public static Border border(GuiStyle style, String title) {
        Palette p = style.palette();
        Border outer = switch (style.border()) {
            case LINE -> BorderFactory.createLineBorder(p.border, 1);
            case THICK -> BorderFactory.createLineBorder(p.border, 3);
            case DOUBLE -> BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(p.border, 1),
                    BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(p.panel, 2),
                            BorderFactory.createLineBorder(p.border, 1)));
            case BEVEL -> BorderFactory.createBevelBorder(0,
                    Palette.mix(p.panel, Color.WHITE, 0.5), Palette.mix(p.panel, Color.BLACK, 0.5));
            case NONE -> BorderFactory.createEmptyBorder(1, 1, 1, 1);
        };
        Border padded = BorderFactory.createCompoundBorder(outer, BorderFactory.createEmptyBorder(4, 6, 4, 6));
        if (title == null) return padded;
        var titled = BorderFactory.createTitledBorder(padded, style.caption(title));
        titled.setTitleColor(p.panelText);
        titled.setTitleFont(style.titleFont());
        return titled;
    }

    /** Button border: same frame style, tighter padding. */
    public static Border buttonBorder(GuiStyle style) {
        Palette p = style.palette();
        Border outer = switch (style.border()) {
            case LINE, DOUBLE -> BorderFactory.createLineBorder(p.border, 1);
            case THICK -> BorderFactory.createLineBorder(p.border, 2);
            case BEVEL -> BorderFactory.createBevelBorder(0,
                    Palette.mix(p.button, Color.WHITE, 0.5), Palette.mix(p.button, Color.BLACK, 0.5));
            case NONE -> BorderFactory.createEmptyBorder(1, 1, 1, 1);
        };
        return BorderFactory.createCompoundBorder(outer, BorderFactory.createEmptyBorder(3, 8, 3, 8));
    }

    /**
     * Recursively applies colours, fonts and borders to a component tree.
     * {@link FactoryView} and other self-painting components are skipped;
     * they receive the style through their own API.
     */
    public static void applyStyle(Component c, GuiStyle style) {
        Palette p = style.palette();
        Font font = style.uiFont();

        if (c instanceof FactoryView) {
            return;
        }
        if (c instanceof AbstractButton b) {
            b.setFont(font);
            b.setFocusPainted(false);
            b.setContentAreaFilled(false);
            b.setOpaque(true);
            b.setBorder(buttonBorder(style));
            restyleButton(b, style);
            b.putClientProperty("automationGame.style", style);
        } else if (c instanceof JComboBox<?> combo) {
            combo.setFont(font);
            combo.setBackground(p.button);
            combo.setForeground(p.buttonText);
            combo.setOpaque(true);
            combo.setBorder(buttonBorder(style));
        } else if (c instanceof JTextComponent t) {
            t.setFont(style.textFont());
            t.setBackground(p.field);
            t.setForeground(p.panelText);
            t.setCaretColor(p.panelText);
            t.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        } else if (c instanceof JLabel l) {
            l.setFont(font);
            l.setForeground(p.panelText);
        } else if (c instanceof JScrollPane sp) {
            sp.setBorder(BorderFactory.createLineBorder(p.border, 1));
            sp.getViewport().setBackground(p.field);
            sp.setBackground(p.panel);
        } else if (c instanceof JSplitPane split) {
            split.setBackground(p.panel);
            split.setBorder(BorderFactory.createEmptyBorder());
        } else if (c instanceof JPanel panel) {
            panel.setBackground(p.panel);
            panel.setForeground(p.panelText);
            Object title = panel.getClientProperty("automationGame.title");
            if (title != null) {
                panel.setBorder(border(style, title.toString()));
            } else if (Boolean.TRUE.equals(panel.getClientProperty("automationGame.framed"))) {
                panel.setBorder(border(style, null));
            }
        } else if (c instanceof JComponent jc) {
            jc.setBackground(p.panel);
            jc.setForeground(p.panelText);
            jc.setFont(font);
        }

        if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                applyStyle(child, style);
            }
        }
    }

    /** Colours a button for its current selected/enabled state. */
    public static void restyleButton(AbstractButton b, GuiStyle style) {
        Palette p = style.palette();
        boolean selected = b instanceof JToggleButton && b.isSelected();
        b.setBackground(selected ? p.accent : p.button);
        b.setForeground(selected ? p.accentText : (b.isEnabled() ? p.buttonText : Palette.mix(p.buttonText, p.button, 0.5)));
    }

    /** Marks a panel so {@link #applyStyle} gives it a titled frame. */
    public static JPanel titled(JPanel panel, String title) {
        panel.putClientProperty("automationGame.title", title);
        return panel;
    }

    /** Marks a panel so {@link #applyStyle} gives it an untitled frame. */
    public static JPanel framed(JPanel panel) {
        panel.putClientProperty("automationGame.framed", Boolean.TRUE);
        return panel;
    }
}
