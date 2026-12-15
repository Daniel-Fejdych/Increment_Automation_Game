package automationGame;

/**
 * One input requirement of a {@link Recipe}: a predicate over item stacks plus
 * the number of matching units that are consumed.
 */
public interface Ingredient {
    boolean matches(ItemStack stack);

    int getAmount();
}
