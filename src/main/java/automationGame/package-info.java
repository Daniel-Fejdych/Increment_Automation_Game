/**
 * The game model and its text interface.
 * <p>
 * The world is a {@link automationGame.Factory}: a sparse 3D grid of
 * {@link automationGame.WorldEntity}s ({@link automationGame.Machine}s,
 * {@link automationGame.Belt}s) ticked by {@link automationGame.Factory#tick()}.
 * Content (items, recipes, machine types, campaign) is loaded from a
 * {@link automationGame.ProgressionPack} by {@link automationGame.ContentLoader}
 * into static registries. The campaign state lives in
 * {@link automationGame.Progression}; observers use {@link automationGame.FactoryListener}.
 * {@link automationGame.CommandProcessor} executes the console commands defined in
 * {@link automationGame.command}; {@link automationGame.SaveGame} serialises everything.
 * <p>
 * Entry point: {@link automationGame.Game}. See {@code docs/ARCHITECTURE.md}.
 */
package automationGame;
