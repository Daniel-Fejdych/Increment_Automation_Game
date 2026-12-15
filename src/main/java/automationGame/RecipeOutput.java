package automationGame;

/**
 * One product of a {@link Recipe}: an item, the state it is produced in and
 * how many units are produced per craft.
 */
public record RecipeOutput(Item item, ItemState state, int amount) {

    public RecipeOutput {
        if (item == null) throw new IllegalArgumentException("Output item must not be null");
        if (amount < 1) throw new IllegalArgumentException("Output amount must be at least 1");
        if (!item.supportsState(state)) {
            throw new IllegalArgumentException(
                    "Item '" + item.getId() + "' does not support output state " + state);
        }
    }
}
