package automationGame;

import java.util.List;
import java.util.Set;

/** Hand-built items and recipes used by the unit tests (independent of the JSON content). */
public final class TestItems {
    private TestItems() {}

    public static final String TAG_SMELTABLE = "Smeltable";
    public static final String TAG_PLATES = "Can be made into plates";

    public static Item iron() {
        return new Item("iron", "Iron", 100,
                Set.of(TAG_SMELTABLE, TAG_PLATES),
                Set.of(ItemState.ORE, ItemState.INGOT, ItemState.PLATE));
    }

    public static Item copper() {
        return new Item("copper", "Copper", 100,
                Set.of(TAG_SMELTABLE),
                Set.of(ItemState.ORE, ItemState.INGOT, ItemState.WIRE));
    }

    /** Small max stack size to make capacity tests easy. */
    public static Item pebble() {
        return new Item("pebble", "Pebble", 4, Set.of(), Set.of(ItemState.RAW));
    }

    public static Item stone() {
        return new Item("stone", "Stone", 200, Set.of(), Set.of(ItemState.RAW));
    }

    /** 1x any Smeltable ORE -> same item as INGOT, 10 ticks. */
    public static Recipe smelting() {
        return new Recipe(
                List.of(new TagStateIngredient(TAG_SMELTABLE, ItemState.ORE, 1)),
                List.of(),
                new StateTransform(ItemState.ORE, ItemState.INGOT),
                10);
    }

    /** 2x plate-able INGOT -> 1 PLATE, 6 ticks. */
    public static Recipe pressing() {
        return new Recipe(
                List.of(new TagStateIngredient(TAG_PLATES, ItemState.INGOT, 2)),
                List.of(),
                new StateTransform(ItemState.INGOT, ItemState.PLATE),
                6);
    }

    /** 1x iron INGOT -> 2x copper WIRE, 4 ticks. */
    public static Recipe ironToCopperWire(Item iron, Item copper) {
        return new Recipe(
                List.of(new ItemStateIngredient(iron, ItemState.INGOT, 1)),
                List.of(new RecipeOutput(copper, ItemState.WIRE, 2)),
                null,
                4);
    }
}
