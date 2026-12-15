package automationGame;

/** Ingredient that requires a specific item in a specific state. */
public class ItemStateIngredient implements Ingredient {
    private final Item item;
    private final ItemState requiredState;
    private final int amount;

    public ItemStateIngredient(Item item, ItemState requiredState, int amount) {
        if (item == null) throw new IllegalArgumentException("Item must not be null");
        if (amount < 1) throw new IllegalArgumentException("Ingredient amount must be at least 1");
        this.item = item;
        this.requiredState = requiredState;
        this.amount = amount;
    }

    @Override
    public boolean matches(ItemStack stack) {
        return stack.getItem().getId().equals(item.getId())
                && stack.getState() == requiredState;
    }

    @Override
    public int getAmount() {
        return amount;
    }

    public Item getItem() {
        return item;
    }

    public ItemState getRequiredState() {
        return requiredState;
    }

    @Override
    public String toString() {
        return amount + "x " + item.getId() + "(" + requiredState + ")";
    }
}
