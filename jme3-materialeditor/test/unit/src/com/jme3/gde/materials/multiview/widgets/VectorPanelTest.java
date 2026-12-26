package com.jme3.gde.materials.multiview.widgets;

import com.jme3.gde.materials.MaterialProperty;
import java.awt.EventQueue;
import javax.swing.JPanel;
import javax.swing.JTextField;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class VectorPanelTest {
    @Test void rejectIncompleteAndNonFiniteValues() throws Exception {
        EventQueue.invokeAndWait(() -> {
            var prop = new MaterialProperty("Vector3", "Direction", "1 0 0");
            var editor = WidgetFactory.getWidget(prop, null);
            var values = (JPanel) editor.getComponent(1);
            var y = (JTextField) values.getComponent(1);
            for (String invalid : new String[]{"", "bad", "NaN", "Infinity"}) {
                y.setText(invalid);
                y.postActionEvent();
                assertEquals("1 0 0", prop.getValue());
            }
            y.setText("-2.5");
            y.postActionEvent();
            assertEquals("1 -2.5 0", prop.getValue());
        });
    }
}
