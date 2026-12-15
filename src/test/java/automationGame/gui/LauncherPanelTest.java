package automationGame.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import automationGame.ContentLoader;
import automationGame.Factory;
import automationGame.Launcher;
import automationGame.Progression;
import automationGame.ProgressionPacks;
import automationGame.SaveEdits;
import automationGame.TestFiles;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class LauncherPanelTest {

    private Path tmp;
    private Path oldExternal;
    private Path oldSaves;

    @Before
    public void setUp() throws Exception {
        ContentLoader.clearAll();
        tmp = Files.createTempDirectory("launcherpanel");
        oldExternal = ProgressionPacks.externalDir();
        oldSaves = ProgressionPacks.savesDir();
        ProgressionPacks.setExternalDir(tmp.resolve("progressions"));
        ProgressionPacks.setSavesDir(tmp.resolve("saves"));
    }

    @After
    public void tearDown() throws Exception {
        ContentLoader.clearAll();
        ProgressionPacks.setExternalDir(oldExternal);
        ProgressionPacks.setSavesDir(oldSaves);
        TestFiles.deleteRecursively(tmp);
    }

    @Test
    public void listsPacksAndLaunches() throws Exception {
        List<Launcher.Launch> launches = new ArrayList<>();
        boolean[] quit = {false};
        LauncherPanel panel = new LauncherPanel(Styles.PHOSPHOR, launches::add, () -> quit[0] = true);

        assertEquals(3, panel.packList().getModel().getSize());
        assertEquals("ore-to-orbit", panel.packList().getSelectedValue().id());
        assertTrue(panel.description().getText().contains("Ore to Orbit"));
        assertTrue(panel.campaignButton().isEnabled());
        assertTrue(panel.sandboxButton().isEnabled());
        assertFalse("no saves yet", panel.loadButton().isEnabled());

        panel.packList().setSelectedIndex(1);
        assertTrue(panel.description().getText().contains("Tiny Example"));
        panel.campaignButton().doClick();
        assertEquals(1, launches.size());
        assertEquals("new campaign of 'tiny'", launches.get(0).describe());
        panel.sandboxButton().doClick();
        assertEquals("sandbox with the content of 'tiny'", launches.get(1).describe());

        // a save appears after refresh and can be launched
        ProgressionPacks.load("tiny");
        Factory f = new Factory();
        Progression.start(f);
        SaveEdits.run(f, "save quick");
        panel.refresh();
        assertEquals("selection kept", "tiny", panel.packList().getSelectedValue().id());
        assertEquals(1, panel.saveList().getModel().getSize());
        assertNotNull(panel.saveList().getSelectedValue());
        assertTrue(panel.loadButton().isEnabled());
        panel.loadButton().doClick();
        assertEquals(Launcher.Mode.LOAD, launches.get(2).mode());
        assertTrue(launches.get(2).saveFile().toString().endsWith("quick.json"));

        panel.quitButton().doClick();
        assertTrue(quit[0]);

        // the panel paints in every style without exceptions
        for (GuiStyle style : Styles.ALL) {
            LauncherPanel p = new LauncherPanel(style, l -> { }, () -> { });
            p.setSize(900, 500);
            StyleGallery.layoutAll(p);
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(900, 500, java.awt.image.BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g = img.createGraphics();
            p.print(g);
            g.dispose();
        }
    }
}
