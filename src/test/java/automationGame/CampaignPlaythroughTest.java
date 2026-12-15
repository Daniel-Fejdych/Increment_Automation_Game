package automationGame;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.function.BooleanSupplier;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * Plays the whole campaign through the command interface, the way a player
 * would: build, ship, research, expand, win, then fulfil contracts until the
 * final victory. Doubles as the pacing benchmark (see the printed tick
 * counts).
 */
public class CampaignPlaythroughTest {

    private Factory f;
    private Progression p;
    private final StringBuilder transcript = new StringBuilder();

    @Before
    public void setUp() throws Exception {
        ContentLoader.clearAll();
        ContentLoader.loadDefaults();
        f = new Factory();
        p = Progression.start(f);
        p.contracts().setSeed(7);
    }

    @After
    public void tearDown() {
        ContentLoader.clearAll();
    }

    /** Runs a command that is expected to be refused; returns the output. */
    private String refused(String cmd) {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        CommandProcessor.processUserInput(f, cmd, new PrintStream(buf, true));
        String out = buf.toString();
        transcript.append("> ").append(cmd).append('\n').append(out);
        assertTrue("expected an error for: " + cmd + "\n" + out, out.contains("Error:"));
        return out;
    }

    private String run(String cmd) {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        CommandProcessor.processUserInput(f, cmd, new PrintStream(buf, true));
        String out = buf.toString();
        transcript.append("> ").append(cmd).append('\n').append(out);
        if (out.contains("Error:")) {
            throw new AssertionError("Command failed: " + cmd + "\n" + out + "\n--- transcript ---\n" + transcript);
        }
        return out;
    }

    /** Ticks until the condition holds; fails after {@code maxTicks}. Returns ticks used. */
    private long until(String what, BooleanSupplier done, long maxTicks) {
        long start = f.getTickCount();
        while (!done.getAsBoolean()) {
            if (f.getTickCount() - start >= maxTicks) {
                throw new AssertionError("Timed out waiting for " + what + " after " + maxTicks + " ticks\n"
                        + p.status(f) + "\n--- transcript ---\n" + transcript);
            }
            f.tick();
        }
        long used = f.getTickCount() - start;
        transcript.append("   [").append(what).append(" after ").append(used).append(" ticks, total ")
                .append(f.getTickCount()).append("]\n");
        return used;
    }

    private boolean milestoneDone(String id) {
        return p.milestones().isCompleted(id);
    }

    private boolean researched(String id) {
        return p.research().isCompleted(id);
    }

    @Test
    public void fullCampaignToFinalVictory() {
        // ---------------- start ----------------
        assertFalse(f.getUnlocks().unrestricted());
        assertEquals(40, f.getStockpile().count("iron:INGOT"));
        assertTrue(run("progress").contains("Milestone 1/6: First ingots"));
        assertTrue("press needs research", refused("craft press 1 - 3 0 -3").contains("Locked: 'press' is not unlocked"));
        assertTrue("copper needs a milestone", refused("prod copper 10 1 0 0 5").contains("Locked: mining 'copper'"));
        assertTrue("no land to the east yet", refused("prod iron 10 1 9 0 0").contains("Locked: no land"));
        assertTrue("too expensive", refused("craft furnace 5 - 3 0 -3").contains("Locked: 'furnace' tier 5"));

        // iron core: miner -> furnace -> depot, furnace also feeds a lab
        run("prod iron - 1 0 0 0");
        run("craft furnace 1 - 3 0 0");
        run("craft depot 1 - 6 0 0");
        run("connect 5 1 - 0 0 0 3 0 0");
        run("connect 5 1 - 3 0 0 6 0 0");
        assertEquals(40 - 5 - 6 - 4 - 4, f.getStockpile().count("iron:INGOT"));
        assertTrue(run("craft furnace 1 - 3 0 -3").contains("Placed furnace"));
        assertTrue(run("delete - - - 3 0 -3").contains("refunded 6 iron ingot"));

        until("milestone 1", () -> milestoneDone("first_ingots"), 3000);
        assertTrue(f.getUnlocks().canBuildAt(new Position(9, 0, 0)));

        // lab fed by the furnace, research the first technology
        run("craft lab 1 - 3 0 3");
        run("connect 5 1 - 3 0 0 3 0 3");
        assertTrue(run("research list").contains("[ ] basic_metallurgy"));
        assertTrue(run("research basic_metallurgy").contains("Researching Basic metallurgy"));
        until("basic_metallurgy", () -> researched("basic_metallurgy"), 4000);
        assertTrue(f.getUnlocks().canBuildMachine("press", 1));
        assertTrue(f.getUnlocks().canUseRecipe("ingot_to_plate"));
        assertEquals(2, f.getUnlocks().maxTier("furnace"));

        // use the research: replace the furnace with a tier-2 one (refund + rebuild)
        assertTrue(refused("craft furnace 3 - 3 0 -3").contains("max tier 2"));
        run("delete - - - 3 0 0");
        run("craft furnace 2 - 3 0 0");
        assertEquals(2, ((Machine) f.getEntityAt(new Position(3, 0, 0))).getTier());

        // plates: press south of the furnace, to the depot and to a second lab
        run("craft press 1 - 3 0 -3");
        run("connect 5 1 - 3 0 0 3 0 -3");
        run("connect 5 1 - 3 0 -3 6 0 0");
        run("craft lab 1 - 0 0 -3");
        run("connect 5 1 - 3 0 -3 0 0 -3");
        until("milestone 2", () -> milestoneDone("pressing_on"), 12000);
        assertTrue(f.getUnlocks().canMine("copper"));

        // build the copper line and the gear press while researching (a player would not wait idly)
        run("prod copper 10 1 0 0 5");
        run("craft furnace 2 - 3 0 5");
        run("craft press 1 - 6 0 5");
        run("connect 5 1 - 0 0 5 3 0 5");
        run("connect 5 1 - 3 0 5 6 0 5");
        run("connect 5 1 - 6 0 5 6 0 0");
        run("craft lab 1 - 6 0 7");
        run("connect 5 1 - 6 0 5 6 0 7");

        run("research wire_drawing");
        until("wire_drawing", () -> researched("wire_drawing"), 8000);
        run("research gears");
        until("gears", () -> researched("gears"), 8000);

        // gears: a second press fed with plates (built only now - an unresearched press would just hoard plates)
        run("craft press 1 - 3 0 -6");
        run("connect 5 1 - 3 0 -3 3 0 -6");
        run("craft depot 1 - 6 0 -6");
        run("connect 5 1 - 3 0 -6 6 0 -6");
        run("craft lab 1 - 0 0 -6");
        run("connect 5 1 - 3 0 -6 0 0 -6");
        until("milestone 3", () -> milestoneDone("wired"), 15000);
        assertTrue(f.getUnlocks().canMine("coal"));

        run("research electronics");
        until("electronics", () -> researched("electronics"), 10000);
        assertTrue(f.getUnlocks().canBuildMachine("assembler", 1));

        // assembler east: wire from the copper press, plates from a new iron line
        run("craft assembler 1 - 9 0 -3");
        run("connect 5 1 - 6 0 5 9 0 -3");
        run("prod iron 10 1 12 0 3");
        run("craft furnace 1 - 12 0 0");
        run("craft press 1 - 12 0 -3");
        run("connect 5 1 - 12 0 3 12 0 0");
        run("connect 5 1 - 12 0 0 12 0 -3");
        run("connect 5 1 - 12 0 -3 9 0 -3");
        run("craft depot 1 - 9 0 -6");
        run("connect 5 1 - 9 0 -3 9 0 -6");
        run("craft lab 1 - 7 0 -3");
        run("connect 5 1 - 9 0 -3 7 0 -3");
        run("research fast_belts");
        until("fast_belts", () -> researched("fast_belts"), 8000);
        assertEquals(2, f.getUnlocks().maxBeltTier());
        until("milestone 4", () -> milestoneDone("electronics"), 20000);
        assertTrue("second floor unlocked", f.getUnlocks().canBuildAt(new Position(0, 1, 0)));

        run("research induction_smelting");
        until("induction_smelting", () -> researched("induction_smelting"), 10000);
        assertEquals(2.0, f.getModifiers().speed("furnace"), 1e-9);
        assertEquals(4.0, ((Machine) f.getEntityAt(new Position(3, 0, 0))).getSpeedMultiplier() * 2 / 2, 1e-9);

        // steel line north: iron ore -> ingots -> steel furnace (+coal) -> press -> depot, labs for coal and steel
        run("prod iron 10 1 0 0 12");
        run("craft furnace 1 - 3 0 9");
        run("connect 5 1 - 0 0 12 3 0 9");
        run("craft furnace 1 - 6 0 9");
        run("connect 5 1 - 3 0 9 6 0 9");
        run("prod coal 10 1 6 0 12");
        run("connect 5 1 - 6 0 12 6 0 9");
        run("craft lab 1 - 6 0 14");
        run("connect 5 1 - 6 0 12 6 0 14");
        run("research steelmaking");
        until("steelmaking", () -> researched("steelmaking"), 10000);
        run("craft press 1 - 9 0 9");
        run("connect 5 1 - 6 0 9 9 0 9");
        run("craft depot 1 - 12 0 9");
        run("connect 5 1 - 9 0 9 12 0 9");
        run("craft lab 1 - 9 0 12");
        run("connect 5 1 - 9 0 9 9 0 12");
        until("milestone 5", () -> milestoneDone("steel_age"), 30000);

        run("research rolling_mill");
        until("rolling_mill", () -> researched("rolling_mill"), 15000);
        run("research precision_tools");
        until("precision_tools", () -> researched("precision_tools"), 15000);
        run("research express_belts");
        until("express_belts", () -> researched("express_belts"), 15000);
        run("research automation_mastery");
        until("automation_mastery", () -> researched("automation_mastery"), 20000);
        assertEquals("only logistics was skipped", 1, p.research().available().size());
        assertEquals("logistics", p.research().available().get(0).getId());
        assertEquals(1.5, f.getModifiers().speed("chest"), 1e-9); // wildcard applies to everything

        // use the research: upgrade the busiest machines
        run("delete - - - 9 0 -3");
        run("craft assembler 3 - 9 0 -3");
        run("delete - - - 3 0 -3");
        run("craft press 4 - 3 0 -3");
        until("initial victory", () -> p.isInitialVictory(), 60000);
        long victoryTick = f.getTickCount();
        assertTrue(p.contracts().isEnabled());
        assertNotNull(p.contracts().active());

        // ---------------- contracts ----------------
        until("final victory", () -> p.isFinalVictory(), 60000);
        assertTrue(p.contracts().completedCount() >= ContractRules.current().pool().size());
        assertEquals(ContractRules.current().pool().size(), p.contracts().fulfilled().size());
        assertNull(p.contracts().active());
        String status = run("progress");
        assertTrue(status, status.contains("FINAL VICTORY"));
        assertTrue(run("milestones").contains("All milestones complete"));

        transcript.toString().lines().filter(l -> l.startsWith("   [")).forEach(System.out::println);
        System.out.println("Campaign playthrough: initial victory at tick " + victoryTick + ", final victory at tick "
                + f.getTickCount() + " (" + p.contracts().completedCount() + " contracts fulfilled, "
                + p.contracts().failedCount() + " failed); " + f.getEntities().size() + " buildings; "
                + f.getStockpile().summary());
    }
}
