package automationGame;

import java.util.List;
import java.util.Optional;

/**
 * A crafting recipe executed by a {@link CrafterMachine}.
 * <p>
 * A recipe has a list of {@link Ingredient}s and either
 * <ul>
 *   <li>a list of explicit {@link RecipeOutput}s, or</li>
 *   <li>a {@link StateTransform}: one unit of the (first) ingredient that is
 *       in the {@code from} state is re-emitted in the {@code to} state. This
 *       lets a single "smelting" recipe serve every smeltable item.</li>
 * </ul>
 */
public class Recipe {
    /** Id used for recipes built in code without a content file. */
    public static final String UNNAMED = "unnamed";

    private final String id;
    private final List<Ingredient> inputs;
    private final List<RecipeOutput> outputs;
    private final Optional<StateTransform> stateTransform;
    private final int craftTimeTicks;

    public Recipe(List<Ingredient> inputs,
                  List<RecipeOutput> outputs,
                  StateTransform stateTransform,
                  int craftTimeTicks) {
        this(UNNAMED, inputs, outputs, stateTransform, craftTimeTicks);
    }

    public Recipe(String id,
                  List<Ingredient> inputs,
                  List<RecipeOutput> outputs,
                  StateTransform stateTransform,
                  int craftTimeTicks) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Recipe id must not be blank");
        }
        if (inputs == null || inputs.isEmpty()) {
            throw new IllegalArgumentException("A recipe needs at least one input");
        }
        if (craftTimeTicks < 1) {
            throw new IllegalArgumentException("Craft time must be at least 1 tick");
        }
        this.id = id;
        this.inputs = List.copyOf(inputs);
        this.outputs = outputs == null ? List.of() : List.copyOf(outputs);
        this.stateTransform = Optional.ofNullable(stateTransform);
        this.craftTimeTicks = craftTimeTicks;

        if (this.outputs.isEmpty() && this.stateTransform.isEmpty()) {
            throw new IllegalArgumentException(
                    "A recipe needs either outputs or a state transform");
        }
    }

    /** The id the recipe was registered under (see {@link RecipeRegistry}). */
    public String getId() {
        return id;
    }

    public Optional<StateTransform> getStateTransform() {
        return stateTransform;
    }

    public List<Ingredient> getInputs() {
        return inputs;
    }

    public List<RecipeOutput> getOutputs() {
        return outputs;
    }

    public int getCraftTimeTicks() {
        return craftTimeTicks;
    }

    @Override
    public String toString() {
        return "Recipe " + id + inputs + " -> "
                + (stateTransform.isPresent() ? stateTransform.get().toString() : outputs.toString())
                + " in " + craftTimeTicks + " ticks";
    }
}
