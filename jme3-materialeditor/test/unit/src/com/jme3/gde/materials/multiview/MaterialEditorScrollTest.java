package com.jme3.gde.materials.multiview;

import java.awt.Component;
import java.awt.Container;
import java.awt.EventQueue;
import java.util.Arrays;
import java.util.stream.Stream;
import javax.swing.AbstractButton;
import javax.swing.JTabbedPane;
import javax.swing.JToolBar;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class MaterialEditorScrollTest {
    private static Stream<Component> descendants(Container parent) {
        return Arrays.stream(parent.getComponents()).flatMap(child -> child instanceof Container nested
                ? Stream.concat(Stream.of(child), descendants(nested)) : Stream.of(child));
    }

    @Test
    public void editorKeepsPropertyGroupsAndPreviewIcons() throws Exception {
        EventQueue.invokeAndWait(() -> {
            var editor = new MaterialEditorTopComponent();
            var tabs = descendants(editor).filter(JTabbedPane.class::isInstance)
                    .map(JTabbedPane.class::cast).toList();
            assertEquals(2, tabs.getFirst().getTabCount());
            assertEquals(3, tabs.stream().filter(tab -> tab.getTabCount() == 1).count());
            Component contents = tabs.getFirst().getComponentAt(0);
            var view = ((javax.swing.JScrollPane) contents).getViewport().getView();
            assertTrue(view.getPreferredSize().width > 0);
            assertTrue(view.getPreferredSize().height > 0);
            var toolbar = descendants(editor).filter(JToolBar.class::isInstance)
                    .map(JToolBar.class::cast).filter(bar -> bar.getOrientation() == JToolBar.VERTICAL)
                    .findFirst().orElseThrow();
            var buttons = descendants(toolbar).filter(AbstractButton.class::isInstance)
                    .map(AbstractButton.class::cast).toList();
            assertEquals(5, buttons.size());
            for (var button : buttons) {
                assertNotNull(button.getIcon());
                assertNotNull(button.getSelectedIcon());
                assertTrue(button.getText() == null || button.getText().isEmpty());
            }
            tabs.getFirst().setSelectedIndex(1);
            assertTrue(javax.swing.SwingUtilities.isDescendingFrom(toolbar, tabs.getFirst().getSelectedComponent()));
            tabs.getFirst().setSelectedIndex(0);
            assertTrue(javax.swing.SwingUtilities.isDescendingFrom(toolbar, contents));
        });
    }
}
