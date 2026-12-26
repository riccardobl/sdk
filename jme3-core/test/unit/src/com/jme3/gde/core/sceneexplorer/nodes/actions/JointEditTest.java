package com.jme3.gde.core.sceneexplorer.nodes.actions;

import com.jme3.bullet.control.RigidBodyControl;
import com.jme3.bullet.joints.HingeJoint;
import com.jme3.bullet.joints.SliderJoint;
import com.jme3.bullet.joints.SixDofJoint;
import com.jme3.export.binary.BinaryExporter;
import com.jme3.export.binary.BinaryImporter;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.system.NativeLibraryLoader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JointEditTest {
    @BeforeAll static void loadBullet() { NativeLibraryLoader.loadNativeLibrary("bulletjme", true); }

    private RigidBodyControl attach(Node parent, String name, float x, float mass) {
        var box = new Geometry(name, new Box(0.25f, 0.25f, 0.25f));
        parent.attachChild(box);
        box.setLocalTranslation(x, 0, 0);
        box.rotate(0.2f, 0.4f, 0);
        var body = new RigidBodyControl(mass);
        box.addControl(body);
        return body;
    }

    @Test void allJointTypesSurviveSaveRemoveAndUndo() throws IOException {
        for (var type : JointEdit.Type.values()) {
            var scene = new Node("Assembly");
            scene.setLocalTranslation(0, 4, 0);
            scene.setLocalScale(2);
            var a = attach(scene, "Frame", 0, 0);
            var b = attach(scene, "Door", 1, 2);
            var pivot = new Vector3f(1, 4, 0);
            var range = new JointEdit.Limits(Vector3f.ZERO, new Vector3f(1, 0, 2),
                    new Vector3f(-30, -10, 0), new Vector3f(70, 30, 0));
            var settings = new JointEdit.Settings(type, pivot, Vector3f.UNIT_Y, -10, 25, -5, 12, range);
            var edit = new JointEdit(a, b, null, settings, () -> {});
            edit.sceneRedo();
            var joint = JointEdit.between(a, b).getFirst();
            assertTrue(a.getPhysicsRotation(null).mult(joint.getPivotA(null))
                    .addLocal(a.getPhysicsLocation(null)).distance(pivot) < 1e-5f);
            assertTrue(b.getPhysicsRotation(null).mult(joint.getPivotB(null))
                    .addLocal(b.getPhysicsLocation(null)).distance(pivot) < 1e-5f);
            edit.sceneUndo();
            assertEquals(0, a.countJoints());
            assertEquals(0, b.countJoints());
            edit.sceneRedo();
            assertSame(joint, b.listJoints()[0]);
            assertThrows(IllegalArgumentException.class, edit::sceneRedo);
            var bytes = new ByteArrayOutputStream();
            BinaryExporter.getInstance().save(scene, bytes);
            var restored = (Node) BinaryImporter.getInstance().load(bytes.toByteArray());
            var left = restored.getChild("Frame").getControl(RigidBodyControl.class);
            var right = restored.getChild("Door").getControl(RigidBodyControl.class);
            var saved = JointEdit.between(left, right).getFirst();
            assertSame(saved, right.listJoints()[0]);
            assertEquals(joint.getClass(), saved.getClass());
            if (saved instanceof HingeJoint hinge) {
                assertTrue(hinge.getEnableMotor());
                assertEquals(-5 * FastMath.DEG_TO_RAD, hinge.getMotorTargetVelocity(), 1e-5f);
                assertEquals(12, hinge.getMaxMotorImpulse());
                assertEquals(25 * FastMath.DEG_TO_RAD, hinge.getUpperLimit(), 1e-5f);
            }
            if (saved instanceof SliderJoint slider) {
                assertTrue(slider.isPoweredLinMotor());
                assertEquals(-5, slider.getTargetLinMotorVelocity());
                assertEquals(12, slider.getMaxLinMotorForce());
                assertEquals(-10, slider.getLowerLinLimit());
            }
            if (saved instanceof SixDofJoint six) {
                var expected = type == JointEdit.Type.FIXED ? JointEdit.Limits.LOCKED : range;
                assertEquals(expected.linearMax(), six.getLinearUpperLimit(null));
                assertTrue(expected.angularMin().mult(FastMath.DEG_TO_RAD)
                        .distance(six.getAngularLowerLimit(null)) < 1e-5f);
            }
            var removal = new JointEdit(right, left, saved, null, () -> {});
            removal.sceneRedo();
            assertEquals(0, left.countJoints());
            removal.sceneUndo();
            assertSame(saved, right.listJoints()[0]);
        }
    }

    @Test void invalidPairsAndLimitsLeaveBothBodiesUnchanged() {
        assertThrows(IllegalArgumentException.class, () -> new JointEdit.Limits(Vector3f.ZERO,
                Vector3f.ZERO, Vector3f.ZERO, new Vector3f(10, 100, 0)));
        var parent = new Node();
        var a = attach(parent, "A", 0, 0);
        var b = attach(parent, "B", 2, 0);
        assertThrows(IllegalArgumentException.class, () -> JointEdit.between(a, a));
        assertThrows(IllegalArgumentException.class, () -> new JointEdit.Settings(
                JointEdit.Type.HINGE, Vector3f.ZERO, Vector3f.UNIT_Y, 50, 20));
        var settings = new JointEdit.Settings(JointEdit.Type.FIXED, Vector3f.ZERO, Vector3f.UNIT_Y, 0, 0);
        assertThrows(IllegalArgumentException.class, () -> settings.create(a, b));
        assertEquals(0, a.countJoints());
        assertEquals(0, b.countJoints());
    }
}
