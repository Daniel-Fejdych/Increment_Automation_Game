package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class IngredientTest {

    @Test
    public void itemStateIngredientMatchesExactItemAndState() {
        Ingredient ing = new ItemStateIngredient(TestItems.iron(), ItemState.INGOT, 2);
        assertTrue(ing.matches(new ItemStack(TestItems.iron(), ItemState.INGOT, 1)));
        assertFalse(ing.matches(new ItemStack(TestItems.iron(), ItemState.ORE, 1)));
        assertFalse(ing.matches(new ItemStack(TestItems.copper(), ItemState.INGOT, 1)));
        assertEquals(2, ing.getAmount());
    }

    @Test
    public void tagStateIngredientMatchesAnyTaggedItem() {
        Ingredient ing = new TagStateIngredient(TestItems.TAG_SMELTABLE, ItemState.ORE, 1);
        assertTrue(ing.matches(new ItemStack(TestItems.iron(), ItemState.ORE, 1)));
        assertTrue(ing.matches(new ItemStack(TestItems.copper(), ItemState.ORE, 1)));
        assertFalse(ing.matches(new ItemStack(TestItems.iron(), ItemState.INGOT, 1)));
        assertFalse(ing.matches(new ItemStack(TestItems.stone(), ItemState.RAW, 1)));
    }

    @Test(expected = IllegalArgumentException.class)
    public void amountMustBePositive() {
        new TagStateIngredient("x", ItemState.ORE, 0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void itemMustNotBeNull() {
        new ItemStateIngredient(null, ItemState.ORE, 1);
    }
}
