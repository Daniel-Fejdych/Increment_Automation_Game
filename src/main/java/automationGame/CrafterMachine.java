package automationGame;

import java.util.List;

/**
 * A machine that turns items from its input inventory into items in its
 * output inventory according to a list of {@link Recipe}s.
 * <p>
 * Each tick the crafter picks the first recipe whose ingredients are present
 * (if it is idle), and accumulates progress at {@code speedMultiplier} per
 * tick. When progress reaches the recipe's craft time the inputs are consumed
 * and the outputs are produced. If the output inventory cannot take the
 * products, the crafter stalls at 100% and retries every tick - inputs are
 * never consumed without the products being delivered.
 */
public class CrafterMachine extends Machine {

    protected final List<Recipe> recipes;
    protected Recipe activeRecipe;
    protected double progress;
    private final String name;

    public CrafterMachine(String name, Position position, int inputSize,
                          int outputSize, List<Recipe> recipes, int tier) {
        super(position, inputSize, outputSize, tier);
        this.recipes = recipes == null ? List.of() : List.copyOf(recipes);
        this.name = name;
    }

    @Override
    public void tick() {
        if (activeRecipe == null) {
            activeRecipe = findCraftableRecipe();
            progress = 0;
        }
        if (activeRecipe == null) {
            return;
        }

        progress += getSpeedMultiplier();

        if (progress >= activeRecipe.getCraftTimeTicks()) {
            if (completeCraft()) {
                activeRecipe = null;
                progress = 0;
            } else {
                // Output full (or inputs vanished while crafting): hold at 100% and retry.
                progress = activeRecipe.getCraftTimeTicks();
                if (!canCraft(activeRecipe)) {
                    // Inputs were removed from under us: drop the job.
                    activeRecipe = null;
                    progress = 0;
                }
            }
        }
    }

    public Recipe getActiveRecipe() {
        return activeRecipe;
    }

    public List<Recipe> getRecipes() {
        return recipes;
    }

    protected Recipe findCraftableRecipe() {
        for (Recipe recipe : recipes) {
            if (isRecipeAvailable(recipe) && canCraft(recipe)) {
                return recipe;
            }
        }
        return null;
    }

    /** Recipes must be researched (see {@link Unlocks#checkRecipe}) unless the machine is outside a factory. */
    public boolean isRecipeAvailable(Recipe recipe) {
        return factory == null || factory.getUnlocks().canUseRecipe(recipe.getId());
    }

    /** The recipes this machine may currently run. */
    public List<Recipe> getAvailableRecipes() {
        return recipes.stream().filter(this::isRecipeAvailable).toList();
    }

    /** Progress of the active recipe in ticks of work (for saving). */
    public double getProgress() {
        return progress;
    }

    /** Restores a job in progress (for loading). */
    void restore(Recipe active, double progress) {
        this.activeRecipe = active;
        this.progress = Math.max(0, progress);
    }

    /** True if every ingredient of {@code recipe} is present in the input inventory. */
    protected boolean canCraft(Recipe recipe) {
        for (Ingredient ingredient : recipe.getInputs()) {
            if (inputInventory.countMatching(ingredient) < ingredient.getAmount()) {
                return false;
            }
        }
        if (recipe.getStateTransform().isPresent()) {
            return findTransformSource(recipe) != null;
        }
        return true;
    }

    protected void consumeInputs(Recipe recipe) {
        for (Ingredient ingredient : recipe.getInputs()) {
            inputInventory.removeMatching(ingredient);
        }
    }

    /**
     * For a state-transform recipe: the input stack whose item will be
     * re-emitted in the new state. It must match one of the recipe's
     * ingredients, be in the {@code from} state and support the {@code to} state.
     */
    private ItemStack findTransformSource(Recipe recipe) {
        StateTransform t = recipe.getStateTransform().orElse(null);
        if (t == null) return null;

        for (Ingredient ingredient : recipe.getInputs()) {
            for (ItemStack stack : inputInventory.findMatching(ingredient)) {
                if (stack.getState() == t.getFrom() && stack.getItem().supportsState(t.getTo())) {
                    return stack;
                }
            }
        }
        return null;
    }

    /**
     * Tries to finish the active recipe: checks inputs are still present and
     * the outputs fit, then consumes inputs and emits outputs.
     *
     * @return {@code true} if the craft was completed
     */
    protected boolean completeCraft() {
        if (activeRecipe == null || !canCraft(activeRecipe)) {
            return false;
        }

        // ---------- State transform recipe ----------
        if (activeRecipe.getStateTransform().isPresent()) {
            StateTransform t = activeRecipe.getStateTransform().get();
            ItemStack source = findTransformSource(activeRecipe);
            if (source == null) return false;

            Item produced = source.getItem();
            if (!outputInventory.canAdd(produced, t.getTo(), 1)) {
                return false; // output full - stall
            }

            consumeInputs(activeRecipe);
            outputInventory.addItem(produced, t.getTo(), 1);
            events.craftCompleted(this, activeRecipe, List.of(new ItemStack(produced, t.getTo(), 1)));
            return true;
        }

        // ---------- Explicit output recipe ----------
        if (!outputsFit(activeRecipe)) {
            return false; // output full - stall
        }

        consumeInputs(activeRecipe);
        List<ItemStack> produced = new java.util.ArrayList<>();
        for (RecipeOutput out : activeRecipe.getOutputs()) {
            outputInventory.addItem(out.item(), out.state(), out.amount());
            produced.add(new ItemStack(out.item(), out.state(), out.amount()));
        }
        events.craftCompleted(this, activeRecipe, produced);
        return true;
    }

    /**
     * Conservative check that all outputs fit. Outputs are checked one by one
     * against the current inventory; different products competing for the
     * same last free slot are tolerated by requiring every product to fit
     * on its own <em>and</em> enough free slots/room for all of them combined.
     */
    private boolean outputsFit(Recipe recipe) {
        List<RecipeOutput> outs = recipe.getOutputs();
        if (outs.size() == 1) {
            RecipeOutput o = outs.get(0);
            return outputInventory.canAdd(o.item(), o.state(), o.amount());
        }
        // Multiple products: simulate on a scratch copy of the output inventory.
        Inventory scratch = new Inventory(outputInventory.getCapacity());
        for (ItemStack s : outputInventory.getStacks()) {
            scratch.addItem(s.getItem(), s.getState(), s.getQuantity());
        }
        for (RecipeOutput o : outs) {
            if (!scratch.addItem(o.item(), o.state(), o.amount())) return false;
        }
        return true;
    }

    @Override
    public double getProgressPercent() {
        if (activeRecipe == null) return 0;
        return Math.min(100.0, (progress / activeRecipe.getCraftTimeTicks()) * 100.0);
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getTypeId() {
        return name;
    }

    @Override
    public String getStatus() {
        if (activeRecipe != null) {
            if (progress >= activeRecipe.getCraftTimeTicks()) return "output full - cannot deliver " + activeRecipe.getId();
            return "working on " + activeRecipe.getId() + " (" + Math.round(getProgressPercent()) + "%)";
        }
        List<Recipe> available = getAvailableRecipes();
        if (available.isEmpty()) {
            return recipes.isEmpty() ? "idle - this machine has no recipes"
                    : "idle - none of its recipes is researched yet (" + String.join(", ", recipes.stream().map(Recipe::getId).toList()) + ")";
        }
        if (inputInventory.isEmpty()) {
            return "idle - waiting for input (" + String.join(", ", available.stream().map(Recipe::getId).toList()) + ")";
        }
        for (Recipe r : available) {
            for (Ingredient ing : r.getInputs()) {
                if (inputInventory.countMatching(ing) > 0) {
                    return "idle - needs more ingredients for " + r.getId() + " (has "
                            + inputInventory.countMatching(ing) + "/" + ing.getAmount() + " of " + ing + ")";
                }
            }
        }
        return "idle - holds items no researched recipe uses (" + inputInventory.getTotalItemCount() + " items)";
    }

    @Override
    public int getInputPriority() {
        return 50;
    }

    @Override
    public int getOutputPriority() {
        return 50;
    }
}
