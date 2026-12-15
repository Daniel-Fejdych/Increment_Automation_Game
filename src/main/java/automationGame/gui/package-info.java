/**
 * The Swing interface: the launcher ({@link automationGame.gui.LauncherDialog}),
 * the game window ({@link automationGame.gui.GameWindow} /
 * {@link automationGame.gui.GamePanel}), the clickable map
 * ({@link automationGame.gui.FactoryView}), the tools that translate clicks
 * into console commands ({@link automationGame.gui.Tools}) and the visual
 * styles ({@link automationGame.gui.Styles}). All state and actions go
 * through {@link automationGame.gui.GameController}, which has no Swing
 * dependencies and is unit-tested headless. See {@code docs/GUI.md}.
 */
package automationGame.gui;
