package automationGame.gui;

import automationGame.Belt;
import automationGame.Chest;
import automationGame.Depot;
import automationGame.Machine;
import automationGame.Position;
import automationGame.Progression;
import automationGame.ProgressionPack;
import automationGame.ProgressionPacks;
import automationGame.ResearchNode;
import automationGame.WorldEntity;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.event.MouseEvent;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;

/**
 * The complete game UI: toolbar (layer / simulation / view / style controls),
 * tool palette, the {@link FactoryView} map, an inspector with the command
 * log and a status bar. The arrangement of these parts comes from the
 * current style's {@link PanelLayout}; switching style rebuilds the layout
 * and restyles every component.
 */
@SuppressWarnings("serial") // Swing components are never serialised by this application
public class GamePanel extends JPanel implements GameController.Listener, FactoryView.CellListener {
    private static final long serialVersionUID = 1L;

    public static final String HELP = String.join("\n",
            "Keys on the map: arrows pan, PageUp/PageDown change layer, +/- zoom, Home fits the view,",
            "Space runs/pauses, Delete removes the selected building, Esc returns to Select,",
            "digits pick tools. Left-click uses the tool, right-click opens a menu, drag lays belts.");

    private final GameController controller;
    private final FactoryView view;

    // persistent widgets (their content survives a layout rebuild)
    private final JLabel layerLabel = new JLabel();
    private final JLabel statusLabel = new JLabel(" ");
    private final JToggleButton runButton = new JToggleButton();
    private final JComboBox<String> speedCombo = new JComboBox<>();
    private final JToggleButton ghostButton = new JToggleButton();
    private final JButton styleButton = new JButton();
    private final JTextArea inspectorText = new JTextArea(8, 28);
    private final JTextArea campaignText = new JTextArea(7, 28);
    private final JComboBox<String> researchCombo = new JComboBox<>();
    private final JButton researchButton = new JButton();
    private final JButton guideButton = new JButton();
    private final JButton saveButton = new JButton();
    private final JButton loadButton = new JButton();
    private java.util.List<ResearchNode> researchChoices = java.util.List.of();
    private final JTextArea logText = new JTextArea(8, 40);
    private final JTextField commandField = new JTextField();
    private final Map<Tool, JToggleButton> toolButtons = new LinkedHashMap<>();
    private final Map<Tool, JComponent> toolOptions = new LinkedHashMap<>();
    private final JPanel optionsCards = new JPanel(new CardLayout());
    private final JLabel toolHint = new JLabel();
    private JPanel toolbar;
    private JPanel palette;
    private JPanel inspector;
    private boolean updatingWidgets;

    public GamePanel(GameController controller) {
        this.controller = controller;
        this.view = new FactoryView(controller);
        view.addCellListener(this);

        buildPersistentWidgets();
        rebuild();

        controller.addListener(this);
        updateAll();
        view.fitLayer();

        // Commands typed on the console thread do not fire controller events,
        // so refresh the map and status a few times per second regardless.
        refreshTimer = new javax.swing.Timer(250, e -> {
            view.repaint();
            updateStatus();
        });
        refreshTimer.setRepeats(true);
        refreshTimer.start();
    }

    private final javax.swing.Timer refreshTimer;

    /** Stops background timers; call when the panel is discarded. */
    public void dispose() {
        refreshTimer.stop();
        controller.removeListener(this);
        controller.setRunning(false);
    }

    public GameController controller() {
        return controller;
    }

    public FactoryView view() {
        return view;
    }

    // =================================================================
    // Widgets
    // =================================================================

    private void buildPersistentWidgets() {
        runButton.addActionListener(e -> {
            if (!updatingWidgets) controller.setRunning(runButton.isSelected());
        });
        for (int s : GameController.SPEEDS) speedCombo.addItem(s + "/s");
        speedCombo.addActionListener(e -> {
            if (updatingWidgets || speedCombo.getSelectedIndex() < 0) return;
            controller.setTicksPerSecond(GameController.SPEEDS[speedCombo.getSelectedIndex()]);
        });
        ghostButton.addActionListener(e -> {
            if (!updatingWidgets) controller.setGhostLayers(ghostButton.isSelected());
        });
        styleButton.addActionListener(e -> {
            boolean back = (e.getModifiers() & java.awt.event.ActionEvent.SHIFT_MASK) != 0;
            controller.nextStyle(back ? -1 : 1);
        });
        styleButton.setToolTipText("Next style (Shift+click: previous)");

        inspectorText.setEditable(false);
        inspectorText.setLineWrap(true);
        inspectorText.setWrapStyleWord(true);
        campaignText.setEditable(false);
        campaignText.setLineWrap(true);
        campaignText.setWrapStyleWord(true);
        researchCombo.setPrototypeDisplayValue("xxxxxxxxxxxxxxxxxxxx");
        researchButton.addActionListener(e -> {
            int i = researchCombo.getSelectedIndex();
            if (i >= 0 && i < researchChoices.size()) controller.startResearch(researchChoices.get(i).getId());
        });
        researchButton.setToolTipText("Start the selected research (or queue it behind the running one); labs then accept the items it needs");
        guideButton.addActionListener(e -> {
            for (String line : Progression.GUIDE.split("\\R")) controller.log(line);
        });
        guideButton.setToolTipText("Explain depots, the stockpile, labs and the campaign");
        saveButton.addActionListener(e -> chooseFile(true));
        loadButton.addActionListener(e -> chooseFile(false));
        logText.setEditable(false);
        logText.setLineWrap(true);
        logText.setWrapStyleWord(true);
        commandField.setToolTipText("Type a console command and press Enter (type 'help' for the list)");
        commandField.addActionListener(e -> {
            String line = commandField.getText().trim();
            if (!line.isEmpty()) {
                controller.run(line);
                commandField.setText("");
            }
        });

        ButtonGroup group = new ButtonGroup();
        for (Tool t : controller.tools()) {
            JToggleButton b = new JToggleButton();
            b.addActionListener(e -> controller.setTool(t));
            b.addItemListener(e -> Ui.restyleButton(b, controller.style()));
            group.add(b);
            toolButtons.put(t, b);
            JComponent options = t.createOptions();
            if (options == null) {
                options = new JPanel();
            }
            toolOptions.put(t, options);
            optionsCards.add(options, t.name());
        }
    }

    private void chooseFile(boolean save) {
        if (GraphicsEnvironment.isHeadless()) return;
        ProgressionPack pack = ProgressionPacks.current();
        java.io.File dir = pack == null ? new java.io.File(".")
                : ProgressionPacks.savesDirOf(pack).toAbsolutePath().toFile();
        dir.mkdirs();
        javax.swing.JFileChooser chooser = new javax.swing.JFileChooser(dir);
        chooser.setSelectedFile(new java.io.File(dir, "factory-save.json"));
        chooser.setDialogTitle(save ? "Save game" : "Load game");
        int result = save ? chooser.showSaveDialog(this) : chooser.showOpenDialog(this);
        if (result != javax.swing.JFileChooser.APPROVE_OPTION) return;
        java.nio.file.Path file = chooser.getSelectedFile().toPath();
        if (save) controller.saveTo(file);
        else controller.loadFrom(file);
    }

    private JButton button(String caption, String tooltip, Runnable action) {
        JButton b = new JButton(caption);
        b.setToolTipText(tooltip);
        b.addActionListener(e -> action.run());
        return b;
    }

    // =================================================================
    // Layout
    // =================================================================

    /** Tears down and re-creates the panel arrangement for the current style. */
    public void rebuild() {
        GuiStyle style = controller.style();
        PanelLayout layout = style.layout();
        removeAll();
        setLayout(new BorderLayout(4, 4));
        setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

        toolbar = buildToolbar(style, layout.compact());
        palette = buildPalette(style, layout.palette() == PanelLayout.Side.SOUTH);
        inspector = buildInspector(style, layout.inspector() == PanelLayout.Side.SOUTH);

        JPanel bottom = new JPanel(new BorderLayout(0, 2));
        bottom.setOpaque(false);
        JPanel status = Ui.framed(new JPanel(new BorderLayout()));
        status.add(statusLabel, BorderLayout.CENTER);
        if (layout.toolbar() == PanelLayout.Side.NORTH) {
            add(toolbar, BorderLayout.NORTH);
            bottom.add(status, BorderLayout.CENTER);
        } else {
            bottom.add(toolbar, BorderLayout.NORTH);
            bottom.add(status, BorderLayout.SOUTH);
        }
        add(bottom, BorderLayout.SOUTH);

        JPanel body = new JPanel(new BorderLayout(4, 4));
        body.setOpaque(false);

        boolean inspectorEast = layout.inspector() == PanelLayout.Side.EAST;
        if (inspectorEast) {
            inspector.setPreferredSize(new Dimension(300, 10));
        } else {
            inspector.setPreferredSize(new Dimension(10, 200));
        }

        if (inspectorEast && layout.palette() == PanelLayout.Side.EAST) {
            // Palette and inspector share one column on the right.
            JPanel column = new JPanel(new BorderLayout(0, 4));
            column.setOpaque(false);
            column.add(palette, BorderLayout.NORTH);
            column.add(inspector, BorderLayout.CENTER);
            column.setPreferredSize(new Dimension(300, 10));
            body.add(column, BorderLayout.EAST);
            body.add(view, BorderLayout.CENTER);
        } else {
            switch (layout.palette()) {
                case WEST -> body.add(palette, BorderLayout.WEST);
                case EAST -> body.add(palette, BorderLayout.EAST);
                default -> body.add(palette, BorderLayout.SOUTH);
            }
            JPanel centre = new JPanel(new BorderLayout(4, 4));
            centre.setOpaque(false);
            centre.add(view, BorderLayout.CENTER);
            centre.add(inspector, inspectorEast ? BorderLayout.EAST : BorderLayout.SOUTH);
            body.add(centre, BorderLayout.CENTER);
        }
        add(body, BorderLayout.CENTER);

        Ui.applyStyle(this, style);
        Ui.applyStyle(optionsCards, style);
        for (JToggleButton b : toolButtons.values()) Ui.restyleButton(b, style);
        revalidate();
        repaint();
    }

    private JPanel buildToolbar(GuiStyle style, boolean compact) {
        JPanel bar = Ui.framed(new JPanel(new WrapLayout(FlowLayout.LEFT, 4, 2)));

        bar.add(button(style.caption(compact ? "y-" : "Layer -"), "View the layer below (PageDown)", controller::layerDown));
        bar.add(layerLabel);
        bar.add(button(style.caption(compact ? "y+" : "Layer +"), "View the layer above (PageUp)", controller::layerUp));
        bar.add(gap());

        bar.add(button(style.caption("Tick"), "Advance one tick", () -> controller.tick(1)));
        bar.add(button(style.caption("x10"), "Advance ten ticks", () -> controller.tick(10)));
        bar.add(button(style.caption("x100"), "Advance a hundred ticks", () -> controller.tick(100)));
        runButton.setText(style.caption(controller.isRunning() ? "Pause" : "Run"));
        runButton.setToolTipText("Run the simulation continuously (Space)");
        bar.add(runButton);
        bar.add(speedCombo);
        bar.add(gap());

        bar.add(button("<", "Pan left", () -> view.pan(-1, 0)));
        bar.add(button(">", "Pan right", () -> view.pan(1, 0)));
        bar.add(button("^", "Pan up (+z)", () -> view.pan(0, 1)));
        bar.add(button("v", "Pan down (-z)", () -> view.pan(0, -1)));
        bar.add(button(style.caption(compact ? "Fit" : "Fit view"), "Centre on the buildings of this layer (Home)", view::fitLayer));
        bar.add(button("-", "Zoom out", () -> view.zoom(-1)));
        bar.add(button("+", "Zoom in", () -> view.zoom(1)));
        ghostButton.setText(style.caption(compact ? "Ghost" : "Ghost layers"));
        ghostButton.setToolTipText("Show faint outlines of the layers above and below");
        bar.add(ghostButton);
        bar.add(gap());

        saveButton.setText(style.caption("Save"));
        loadButton.setText(style.caption("Load"));
        bar.add(saveButton);
        bar.add(loadButton);
        bar.add(gap());

        styleButton.setText(style.caption("Style: " + style.name()));
        bar.add(styleButton);
        bar.add(button("?", "Keyboard help", () -> controller.log(HELP)));
        return bar;
    }

    private JPanel buildPalette(GuiStyle style, boolean horizontal) {
        JPanel pal = Ui.titled(new JPanel(), "Tools");
        JPanel buttons;
        if (horizontal) {
            pal.setLayout(new BoxLayout(pal, BoxLayout.X_AXIS));
            buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 3, 0));
        } else {
            pal.setLayout(new BoxLayout(pal, BoxLayout.Y_AXIS));
            buttons = new JPanel(new GridLayout(0, 1, 0, 3));
        }
        buttons.setOpaque(false);
        for (var e : toolButtons.entrySet()) {
            Tool t = e.getKey();
            JToggleButton b = e.getValue();
            String caption = t.key() == 0 ? t.name() : t.key() + " " + t.name();
            b.setText(style.caption(caption));
            b.setToolTipText(t.hint());
            if (!horizontal) b.setHorizontalAlignment(JToggleButton.LEFT);
            buttons.add(b);
        }
        pal.add(buttons);
        pal.add(horizontal ? Box.createHorizontalStrut(8) : Box.createVerticalStrut(8));

        JPanel options = Ui.titled(new JPanel(new BorderLayout()), "Options");
        if (horizontal) {
            JPanel flow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            flow.setOpaque(false);
            flow.add(optionsCards);
            options.add(flow, BorderLayout.WEST);
        } else {
            options.add(optionsCards, BorderLayout.NORTH);
        }
        pal.add(options);
        if (!horizontal) {
            pal.add(Box.createVerticalStrut(8));
            toolHint.setText(" ");
            pal.add(toolHint);
            pal.add(Box.createVerticalGlue());
        }
        return pal;
    }

    private JPanel buildCampaignBox(GuiStyle style) {
        JPanel box = Ui.titled(new JPanel(new BorderLayout(0, 3)), "Campaign");
        box.add(new JScrollPane(campaignText), BorderLayout.CENTER);
        JPanel controls = new JPanel(new BorderLayout(4, 0));
        controls.setOpaque(false);
        controls.add(researchCombo, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 3, 0));
        buttons.setOpaque(false);
        researchButton.setText(style.caption("Research"));
        guideButton.setText(style.caption("Guide"));
        buttons.add(researchButton);
        buttons.add(guideButton);
        controls.add(buttons, BorderLayout.EAST);
        box.add(controls, BorderLayout.SOUTH);
        return box;
    }

    private JPanel buildInspector(GuiStyle style, boolean horizontal) {
        JPanel insp = Ui.titled(new JPanel(new BorderLayout()), "Inspector");
        insp.add(new JScrollPane(inspectorText), BorderLayout.CENTER);
        JPanel campaign = buildCampaignBox(style);

        JPanel logPanel = Ui.titled(new JPanel(new BorderLayout(0, 3)), "Log");
        logPanel.add(new JScrollPane(logText), BorderLayout.CENTER);
        JPanel cmd = new JPanel(new BorderLayout(4, 0));
        cmd.setOpaque(false);
        cmd.add(new JLabel(">"), BorderLayout.WEST);
        cmd.add(commandField, BorderLayout.CENTER);
        logPanel.add(cmd, BorderLayout.SOUTH);

        JPanel panel;
        if (horizontal) {
            panel = new JPanel(new GridLayout(1, 3, 4, 0));
            panel.add(campaign);
            panel.add(insp);
            panel.add(logPanel);
        } else {
            panel = new JPanel(new BorderLayout(0, 4));
            JPanel top = new JPanel(new GridLayout(2, 1, 0, 4));
            top.setOpaque(false);
            campaign.setPreferredSize(new Dimension(300, 190));
            insp.setPreferredSize(new Dimension(300, 160));
            top.add(campaign);
            top.add(insp);
            panel.add(top, BorderLayout.NORTH);
            panel.add(logPanel, BorderLayout.CENTER);
        }
        panel.setOpaque(false);
        return panel;
    }

    private static java.awt.Component gap() {
        return Box.createHorizontalStrut(10);
    }

    // =================================================================
    // Controller events
    // =================================================================

    @Override
    public void changed(GameController.Change change) {
        switch (change) {
            case STYLE -> {
                rebuild();
                updateAll();
            }
            case LAYER -> {
                updateLayer();
                updateStatus();
                updateInspector();
            }
            case SELECTION -> {
                updateInspector();
                view.repaint();
            }
            case WORLD -> {
                updateInspector();
                updateCampaign();
                updateStatus();
                view.repaint();
            }
            case PROGRESSION -> {
                updateCampaign();
                updateStatus();
            }
            case LOG -> updateLog();
            case TOOL -> updateTool();
            case RUNNING -> updateRunning();
            case VIEW -> {
                updateView();
                view.repaint();
            }
            default -> view.repaint();
        }
    }

    private void updateAll() {
        updateLayer();
        updateTool();
        updateRunning();
        updateView();
        updateInspector();
        updateCampaign();
        updateLog();
        updateStatus();
    }

    private void updateCampaign() {
        String text = controller.campaignStatus();
        if (!text.equals(campaignText.getText())) {
            campaignText.setText(text);
            campaignText.setCaretPosition(0);
        }
        java.util.List<ResearchNode> choices = controller.availableOrQueueableResearch();
        researchButton.setText(controller.style().caption(controller.isResearching() ? "Queue" : "Research"));
        boolean same = choices.size() == researchChoices.size();
        for (int i = 0; same && i < choices.size(); i++) {
            same = choices.get(i).getId().equals(researchChoices.get(i).getId());
        }
        if (!same) {
            updatingWidgets = true;
            try {
                researchChoices = choices;
                researchCombo.removeAllItems();
                for (ResearchNode n : choices) {
                    researchCombo.addItem(n.getName() + " (" + n.getCost().describe() + ")");
                }
            } finally {
                updatingWidgets = false;
            }
        }
        boolean campaign = controller.isCampaign();
        researchCombo.setEnabled(campaign && !choices.isEmpty());
        researchButton.setEnabled(campaign && !choices.isEmpty());
    }

    private void updateLayer() {
        layerLabel.setText("  y = " + controller.layer() + "  ");
    }

    private void updateTool() {
        updatingWidgets = true;
        try {
            Tool t = controller.tool();
            JToggleButton b = toolButtons.get(t);
            if (b != null && !b.isSelected()) b.setSelected(true);
            ((CardLayout) optionsCards.getLayout()).show(optionsCards, t.name());
            String extra = t.description().isEmpty() ? "" : "<br><br>" + t.description();
            toolHint.setText("<html><body style='width:150px'>" + t.hint(controller) + extra + "</body></html>");
            updateStatus();
        } finally {
            updatingWidgets = false;
        }
    }

    private void updateRunning() {
        updatingWidgets = true;
        try {
            runButton.setSelected(controller.isRunning());
            runButton.setText(controller.style().caption(controller.isRunning() ? "Pause" : "Run"));
            Ui.restyleButton(runButton, controller.style());
            int idx = -1;
            for (int i = 0; i < GameController.SPEEDS.length; i++) {
                if (GameController.SPEEDS[i] == controller.ticksPerSecond()) idx = i;
            }
            if (idx >= 0 && speedCombo.getSelectedIndex() != idx) speedCombo.setSelectedIndex(idx);
        } finally {
            updatingWidgets = false;
        }
    }

    private void updateView() {
        updatingWidgets = true;
        try {
            ghostButton.setSelected(controller.ghostLayers());
            Ui.restyleButton(ghostButton, controller.style());
        } finally {
            updatingWidgets = false;
        }
    }

    private void updateInspector() {
        inspectorText.setText(controller.describe(controller.selected()));
        inspectorText.setCaretPosition(0);
    }

    private void updateLog() {
        logText.setText(String.join("\n", controller.log()));
        logText.setCaretPosition(logText.getDocument().getLength());
    }

    private void updateStatus() {
        String hover = view.describeHover();
        statusLabel.setText(" tick " + controller.tickCount() + "  |  layer y=" + controller.layer()
                + (hover.isEmpty() ? "" : "  |  " + hover)
                + "  |  " + controller.tool().name() + ": " + controller.tool().hint(controller));
    }

    // =================================================================
    // Map interaction
    // =================================================================

    @Override
    public void cellPressed(Position pos, MouseEvent e) {
        if (SwingUtilities.isRightMouseButton(e) || e.isPopupTrigger()) {
            showPopup(pos, e);
            return;
        }
        if (SwingUtilities.isLeftMouseButton(e)) {
            controller.tool().pressed(controller, pos);
        }
    }

    @Override
    public void cellDragged(Position pos, MouseEvent e) {
        controller.tool().dragged(controller, pos);
    }

    @Override
    public void cellHovered(Position pos) {
        updateStatus();
    }

    /** Builds the right-click menu for a cell. Visible for tests. */
    JPopupMenu popupFor(Position pos) {
        JPopupMenu menu = new JPopupMenu();
        boolean occupied = controller.entityAt(pos) != null;
        Position source = controller.connectSource();

        JMenuItem inspect = new JMenuItem("Inspect " + pos);
        inspect.addActionListener(e -> controller.select(pos));
        menu.add(inspect);

        JMenuItem like = new JMenuItem("Build more like this");
        like.setEnabled(occupied);
        like.addActionListener(e -> {
            if (!Tools.pickLike(controller, controller.entityAt(pos))) controller.log("No tool places this building.");
        });
        menu.add(like);

        WorldEntity here = controller.entityAt(pos);
        int tier = here instanceof Belt b ? b.getTier()
                : here instanceof Machine m && !(here instanceof Chest)
                        && !(here instanceof Depot) ? m.getTier() : 0;
        JMenuItem upgrade = new JMenuItem(tier > 0 ? "Upgrade to tier " + (tier + 1) : "Upgrade");
        upgrade.setEnabled(tier > 0);
        upgrade.addActionListener(e -> controller.upgrade(pos));
        menu.add(upgrade);

        JMenuItem delete = new JMenuItem("Delete");
        delete.setEnabled(occupied);
        delete.addActionListener(e -> controller.run("delete - - - " + pos.x() + " " + pos.y() + " " + pos.z()));
        menu.add(delete);
        menu.addSeparator();

        Tool connect = connectTool();
        JMenuItem from = new JMenuItem("Connect from here");
        from.setEnabled(occupied && connect != null);
        from.addActionListener(e -> {
            controller.setTool(connect);
            controller.setConnectSource(null);
            connect.pressed(controller, pos);
        });
        menu.add(from);

        JMenuItem to = new JMenuItem(source == null ? "Connect to here (pick a source first)"
                : "Connect " + source + " to here");
        to.setEnabled(occupied && source != null && connect != null);
        to.addActionListener(e -> {
            controller.setTool(connect);
            connect.pressed(controller, pos);
        });
        menu.add(to);

        if (source != null) {
            JMenuItem cancel = new JMenuItem("Cancel connect");
            cancel.addActionListener(e -> controller.setConnectSource(null));
            menu.add(cancel);
        }
        menu.addSeparator();

        JMenuItem centre = new JMenuItem("Centre view here");
        centre.addActionListener(e -> view.centerOn(pos.x(), pos.z()));
        menu.add(centre);
        Ui.applyStyle(menu, controller.style());
        return menu;
    }

    private Tool connectTool() {
        for (Tool t : controller.tools()) {
            if (t instanceof Tools.ConnectTool) return t;
        }
        return null;
    }

    private void showPopup(Position pos, MouseEvent e) {
        if (GraphicsEnvironment.isHeadless()) return;
        popupFor(pos).show(view, e.getX(), e.getY());
    }

    /** The toggle button of a tool (for tests). */
    AbstractButton toolButton(Tool t) {
        return toolButtons.get(t);
    }

    JLabel statusLabel() {
        return statusLabel;
    }

    JTextArea inspectorText() {
        return inspectorText;
    }

    JTextArea logText() {
        return logText;
    }

    JTextField commandField() {
        return commandField;
    }

    JButton styleButton() {
        return styleButton;
    }

    JTextArea campaignText() {
        return campaignText;
    }

    JComboBox<String> researchCombo() {
        return researchCombo;
    }

    JButton researchButton() {
        return researchButton;
    }

    JButton guideButton() {
        return guideButton;
    }
}
