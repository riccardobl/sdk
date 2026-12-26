package com.jme3.gde.core.properties;

import com.jme3.bullet.collision.shapes.BoxCollisionShape;
import com.jme3.bullet.collision.shapes.CapsuleCollisionShape;
import com.jme3.bullet.collision.shapes.CollisionShape;
import com.jme3.bullet.collision.shapes.SphereCollisionShape;
import com.jme3.bullet.control.RigidBodyControl;
import com.jme3.math.Vector3f;
import com.jme3.system.NativeLibraryLoader;
import java.beans.FeatureDescriptor;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.openide.explorer.propertysheet.PropertyEnv;
import static org.junit.jupiter.api.Assertions.*;

class CollisionShapeEditorTest {
    @BeforeAll static void loadBullet() { NativeLibraryLoader.loadNativeLibrary("bulletjme", true); }

    @Test void onlyCommitShapesAfterValidation() throws Exception {
        var box = new BoxCollisionShape(2, 3, 4);
        var body = new RigidBodyControl(box, 1);
        var property = new SceneExplorerProperty<>(body, CollisionShape.class,
                "getCollisionShape", "setCollisionShape");
        var editor = assertInstanceOf(CollisionShapeEditor.class, property.getPropertyEditor());
        SwingUtilities.invokeAndWait(() -> {
            editor.setValue(box);
            var env = PropertyEnv.create(new FeatureDescriptor());
            editor.attachEnv(env);
            var panel = (CollisionShapeEditor.Form) editor.getCustomEditor();
            assertEquals("3.0", panel.values[1].getText());
            assertSame(box, panel.build());
            panel.kind.setSelectedItem("Sphere");
            panel.values[0].setText("NaN");
            assertThrows(IllegalArgumentException.class, panel::build);
            panel.values[0].setText("2.5");
            assertEquals(2.5f, ((SphereCollisionShape) panel.build()).getRadius());
            panel.kind.setSelectedItem("Capsule");
            panel.axis.setSelectedIndex(2);
            assertSame(box, editor.getValue());
            env.setState(PropertyEnv.STATE_VALID);
            assertEquals(2, ((CapsuleCollisionShape) editor.getValue()).getAxis());
            assertEquals(new Vector3f(2, 3, 4), box.getHalfExtents(null));
        });
        body.setCollisionShape((CollisionShape) editor.getValue());
        assertInstanceOf(CapsuleCollisionShape.class, body.getCollisionShape());
    }
}
