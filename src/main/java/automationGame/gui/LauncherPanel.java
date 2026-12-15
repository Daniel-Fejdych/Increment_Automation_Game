package automationGame.gui;

import automationGame.Launcher;
import automationGame.ProgressionPack;
import automationGame.ProgressionPacks;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;

/**
 * The launcher's content: a list of progressions (bundled and external),
 * the description of the selected one, its save files, and buttons to start
 * a campaign, a sandbox or load a save. Headless-friendly so it can be
 * tested; {@link LauncherDialog} wraps it in a window.
 */
@SuppressWarnings("serial")
public class LauncherPanel extends JPanel {

    private final DefaultListModel<ProgressionPack> packModel = new DefaultListModel<>();
    private final JList<ProgressionPack> packList = new JList<>(packModel);
    private final DefaultListModel<Path> saveModel = new DefaultListModel<>();
    private final JList<Path> saveList = new JList<>(saveModel);
    private final JTextArea description = new JTextArea(6, 40);
    private final JButton campaignButton = new JButton("New campaign");
    private final JButton sandboxButton = new JButton("Sandbox");
    private final JButton loadButton = new JButton("Load save");
    private final JButton quitButton = new JButton("Quit");
    private final JButton refreshButton = new JButton("Refresh");
    private final JLabel hint = new JLabel(" ");
    private final Consumer<Launcher.Launch> onLaunch;
    private final Runnable onQuit;

    public LauncherPanel(GuiStyle style, Consumer<Launcher.Launch> onLaunch, Runnable onQuit) {
        super(new BorderLayout(8, 8));
        this.onLaunch = onLaunch;
        this.onQuit = onQuit;

        packList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        packList.setCellRenderer((list, value, index, selected, focus) -> {
            JLabel l = new JLabel(" " + value.name() + "  [" + value.id() + "]"
                    + (value.isBundled() ? "" : "  (external)") + (value.hasCampaign() ? "" : "  (sandbox only)"));
            l.setOpaque(true);
            Palette p = style.palette();
            l.setBackground(selected ? p.accent : p.field);
            l.setForeground(selected ? p.accentText : p.panelText);
            l.setFont(style.uiFont());
            return l;
        });
        packList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) packSelected();
        });
        saveList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        saveList.setCellRenderer((list, value, index, selected, focus) -> {
            JLabel l = new JLabel(" " + value.getFileName());
            l.setOpaque(true);
            Palette p = style.palette();
            l.setBackground(selected ? p.accent : p.field);
            l.setForeground(selected ? p.accentText : p.panelText);
            l.setFont(style.uiFont());
            return l;
        });
        saveList.addListSelectionListener(e -> updateButtons());
        description.setEditable(false);
        description.setLineWrap(true);
        description.setWrapStyleWord(true);

        campaignButton.addActionListener(e -> launch(Launcher.Mode.CAMPAIGN));
        sandboxButton.addActionListener(e -> launch(Launcher.Mode.SANDBOX));
        loadButton.addActionListener(e -> launch(Launcher.Mode.LOAD));
        quitButton.addActionListener(e -> onQuit.run());
        refreshButton.addActionListener(e -> refresh());

        JPanel left = Ui.titled(new JPanel(new BorderLayout(0, 4)), "Progressions");
        left.add(new JScrollPane(packList), BorderLayout.CENTER);
        JPanel leftButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        leftButtons.setOpaque(false);
        leftButtons.add(refreshButton);
        leftButtons.add(new JLabel("folder: " + ProgressionPacks.externalDir()));
        left.add(leftButtons, BorderLayout.SOUTH);
        left.setPreferredSize(new Dimension(380, 320));

        JPanel right = new JPanel(new GridLayout(2, 1, 0, 8));
        right.setOpaque(false);
        JPanel desc = Ui.titled(new JPanel(new BorderLayout()), "About");
        desc.add(new JScrollPane(description), BorderLayout.CENTER);
        JPanel saves = Ui.titled(new JPanel(new BorderLayout()), "Saves");
        saves.add(new JScrollPane(saveList), BorderLayout.CENTER);
        right.add(desc);
        right.add(saves);
        right.setPreferredSize(new Dimension(420, 320));

        JPanel buttons = Ui.framed(new JPanel(new BorderLayout()));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        actions.setOpaque(false);
        actions.add(campaignButton);
        actions.add(sandboxButton);
        actions.add(loadButton);
        actions.add(quitButton);
        buttons.add(actions, BorderLayout.WEST);
        buttons.add(hint, BorderLayout.SOUTH);

        JPanel title = new JPanel(new BorderLayout());
        title.setOpaque(false);
        JLabel heading = new JLabel(style.caption("Increment Automation Game - choose a progression"));
        heading.setFont(style.titleFont());
        title.add(heading, BorderLayout.WEST);

        add(title, BorderLayout.NORTH);
        add(left, BorderLayout.WEST);
        add(right, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        Ui.applyStyle(this, style);
        packList.setBackground(style.palette().field);
        saveList.setBackground(style.palette().field);
        refresh();
    }

    /** Re-reads the progressions folder and the save folders. */
    public void refresh() {
        ProgressionPack selected = packList.getSelectedValue();
        packModel.clear();
        List<ProgressionPack> packs = ProgressionPacks.all();
        for (ProgressionPack p : packs) packModel.addElement(p);
        if (!packs.isEmpty()) {
            int idx = 0;
            for (int i = 0; i < packs.size(); i++) {
                if (selected != null && packs.get(i).id().equals(selected.id())) idx = i;
            }
            packList.setSelectedIndex(idx);
        }
        packSelected();
    }

    private void packSelected() {
        ProgressionPack p = packList.getSelectedValue();
        saveModel.clear();
        if (p == null) {
            description.setText("No progressions found. Put one into " + ProgressionPacks.externalDir().toAbsolutePath());
        } else {
            StringBuilder sb = new StringBuilder(p.name()).append('\n');
            if (!p.description().isEmpty()) sb.append(p.description()).append('\n');
            if (!p.author().isEmpty()) sb.append("by ").append(p.author());
            if (!p.version().isEmpty()) sb.append("  v").append(p.version());
            sb.append('\n').append(p.isBundled() ? "bundled with the game" : "from " + p.directory());
            if (!p.hasCampaign()) sb.append("\n(no milestones: sandbox only)");
            description.setText(sb.toString());
            description.setCaretPosition(0);
            for (Path s : ProgressionPacks.listSaves(p)) saveModel.addElement(s);
            if (!saveModel.isEmpty()) saveList.setSelectedIndex(0);
        }
        updateButtons();
    }

    private void updateButtons() {
        ProgressionPack p = packList.getSelectedValue();
        campaignButton.setEnabled(p != null && p.hasCampaign());
        sandboxButton.setEnabled(p != null);
        loadButton.setEnabled(p != null && saveList.getSelectedValue() != null);
        hint.setText(p == null ? " " : "Saves of this progression: " + ProgressionPacks.savesDirOf(p));
    }

    private void launch(Launcher.Mode mode) {
        ProgressionPack p = packList.getSelectedValue();
        if (p == null) return;
        Launcher.Launch launch = switch (mode) {
            case CAMPAIGN -> Launcher.Launch.campaign(p);
            case SANDBOX -> Launcher.Launch.sandbox(p);
            case LOAD -> saveList.getSelectedValue() == null ? null : Launcher.Launch.load(p, saveList.getSelectedValue());
        };
        if (launch != null) onLaunch.accept(launch);
    }

    // ---- for tests ----
    JList<ProgressionPack> packList() { return packList; }
    JList<Path> saveList() { return saveList; }
    JButton campaignButton() { return campaignButton; }
    JButton sandboxButton() { return sandboxButton; }
    JButton loadButton() { return loadButton; }
    JButton quitButton() { return quitButton; }
    JTextArea description() { return description; }
}
