package automationGame;

/** Ingredient that accepts any item carrying a given tag, in a specific state. */
public class TagStateIngredient implements Ingredient {
    private final String tag;
    private final ItemState requiredState;
    private final int amount;

    public TagStateIngredient(String tag, ItemState requiredState, int amount) {
        if (tag == null || tag.isBlank()) throw new IllegalArgumentException("Tag must not be blank");
        if (amount < 1) throw new IllegalArgumentException("Ingredient amount must be at least 1");
        this.tag = tag;
        this.requiredState = requiredState;
        this.amount = amount;
    }

    @Override
    public boolean matches(ItemStack stack) {
        return stack.getItem().hasTag(tag)
                && stack.getState() == requiredState;
    }

    @Override
    public int getAmount() {
        return amount;
    }

    public String getTag() {
        return tag;
    }

    public ItemState getRequiredState() {
        return requiredState;
    }

    @Override
    public String toString() {
        return amount + "x #" + tag + "(" + requiredState + ")";
    }
}
