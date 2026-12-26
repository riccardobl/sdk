package com.jme3.gde.terraineditor.sky;

import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SkyboxWizardTest {
    @Test void newWizardDoesNotRetainTheLastModeOrTextureEditors() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var first = SkyboxWizardPanel1.newSteps();
            var choice = ((SkyboxVisualPanel1) first[0].getComponent()).getSkyTypeCombo();
            int original = choice.getSelectedIndex();
            choice.setSelectedIndex(1 - original);
            var second = SkyboxWizardPanel1.newSteps();
            assertEquals(original, ((SkyboxVisualPanel1) second[0].getComponent())
                    .getSkyTypeCombo().getSelectedIndex());
            var previous = (SkyboxVisualPanel2) first[1].getComponent();
            var current = (SkyboxVisualPanel2) second[1].getComponent();
            assertNotSame(previous.getEditorSingle(), current.getEditorSingle());
            assertNotSame(previous.getEditorNorth(), current.getEditorNorth());
        });
    }
}
