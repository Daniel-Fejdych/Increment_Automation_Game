package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class MachineRegistryTest {

    @Before
    @After
    public void clear() {
        ContentLoader.clearAll();
    }

    @Test
    public void createsCrafterFromDefinition() {
        MachineRegistry.register(new MachineDefinition("furnace", 3, 2, List.of(TestItems.smelting())));
        Machine m = MachineRegistry.create("furnace", new Position(1, 1, 1), 2);

        assertTrue(m instanceof CrafterMachine);
        assertEquals("furnace", m.getName());
        assertEquals(3, m.getInputInventory().getCapacity());
        assertEquals(2, m.getOutputInventory().getCapacity());
        assertEquals(2, m.getTier());
        assertEquals(1, ((CrafterMachine) m).getRecipes().size());
    }

    @Test
    public void createsProducerFromDefinition() {
        MachineRegistry.register(new MachineDefinition("miner", 0, 5, List.of()));
        Machine m = MachineRegistry.createP("miner", new Position(0, 0, 0), TestItems.iron(), ItemState.ORE, 7, 1);

        assertTrue(m instanceof ProducerMachine);
        assertEquals(5, m.getOutputInventory().getCapacity());
        assertEquals(7, ((ProducerMachine) m).getBaseProductionTime());
    }

    @Test(expected = IllegalArgumentException.class)
    public void unknownMachineIsRejected() {
        MachineRegistry.create("teleporter", new Position(0, 0, 0), 1);
    }

    @Test(expected = IllegalArgumentException.class)
    public void unknownProducerIsRejected() {
        MachineRegistry.createP("drill", new Position(0, 0, 0), TestItems.iron(), ItemState.ORE, 1, 1);
    }
}
