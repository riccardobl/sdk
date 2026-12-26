package com.jme3.gde.materialdefinition.shadervisual;

import javax.swing.JEditorPane;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShaderPopupTest {
    @Test void copiesTheSelectionWithoutEditingGeneratedCode() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var editor = new JEditorPane() {
                String copied;
                @Override public void copy() { copied = getSelectedText(); }
            };
            editor.setEditable(false);
            editor.setText("void main() {}");
            MatDefShaderElement.installPopup(editor);
            var menu = editor.getComponentPopupMenu();
            var copy = (JMenuItem) menu.getComponent(0);
            assertFalse(copy.isEnabled());
            ((JMenuItem) menu.getComponent(1)).doClick(0);
            assertTrue(copy.isEnabled());
            copy.doClick(0);
            assertEquals(editor.getText(), editor.copied);
            assertFalse(editor.isEditable());
        });
    }
}
