package com.jme3.gde.core.scene;

import com.jme3.app.state.AppStateManager;
import com.jme3.bullet.BulletAppState;
import com.jme3.bullet.control.RigidBodyControl;
import com.jme3.export.binary.BinaryExporter;
import com.jme3.export.binary.BinaryImporter;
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

class PhysicsPreviewTest {
    @BeforeAll static void loadBullet() {
        NativeLibraryLoader.loadNativeLibrary("bulletjme", true);
    }

    @Test void stopRestoresTheEditingSceneEvenAfterSavingDuringPlay() throws IOException {
        var states = new AppStateManager(null);
        var viewer = new Node("Viewer");
        var scene = new Node("Scene");
        var box = new Geometry("Box", new Box(1, 1, 1));
        var initial = new Vector3f(2, 10, 4);
        var velocity = new Vector3f(0, -1, 0);
        box.setLocalTranslation(initial);
        var body = new RigidBodyControl(2);
        box.addControl(body);
        body.setLinearVelocity(velocity);
        scene.attachChild(box);
        viewer.attachChild(scene);
        viewer.attachChild(new Node("Sky"));
        for (int run = 0; run < 2; run++) {
            try (var preview = new PhysicsPreview(states, scene)) {
                var space = states.getState(BulletAppState.class).getPhysicsSpace();
                var simulated = ((Node) viewer.getChild(0)).getChild("Box");
                assertNotSame(box, simulated);
                assertNotSame(body, simulated.getControl(RigidBodyControl.class));
                assertNull(body.getPhysicsSpace());
                for (int i = 0; i < 60; i++) {
                    space.update(1f / 60);
                    viewer.updateLogicalState(1f / 60);
                    viewer.updateGeometricState();
                }
                assertSame(simulated, simulated.getControl(RigidBodyControl.class).getSpatial());
                assertEquals(initial, box.getLocalTranslation());
                assertTrue(simulated.getLocalTranslation().y < 7);
                var bytes = new ByteArrayOutputStream();
                BinaryExporter.getInstance().save(scene, bytes);
                var saved = (Node) BinaryImporter.getInstance().load(bytes.toByteArray());
                assertEquals(initial, saved.getChild("Box").getLocalTranslation());
            }
            assertNull(states.getState(BulletAppState.class));
            assertSame(scene, viewer.getChild(0));
            assertSame(box, scene.getChild(0));
            assertEquals(initial, box.getLocalTranslation());
            assertEquals(initial, body.getPhysicsLocation(null));
            assertEquals(velocity, body.getLinearVelocity(null));
        }
    }

    @Test void registerEachJointOnceAndReleaseItBeforeRemovingTheBodies() {
        var states = new AppStateManager(null);
        var viewer = new Node();
        var scene = new Node();
        viewer.attachChild(scene);
        var anchor = new Geometry("Anchor", new Box(.1f, .1f, .1f));
        var weight = new Geometry("Weight", new Box(.1f, .1f, .1f));
        anchor.setLocalTranslation(0, 4, 0);
        weight.setLocalTranslation(0, 2, 0);
        scene.attachChild(anchor);
        scene.attachChild(weight);
        var a = new RigidBodyControl(0);
        var b = new RigidBodyControl(2);
        anchor.addControl(a);
        weight.addControl(b);
        var joint = new com.jme3.bullet.joints.Point2PointJoint(a, b, Vector3f.ZERO, new Vector3f(0, 2, 0));
        for (int pass = 0; pass < 2; pass++) {
            var preview = new PhysicsPreview(states, scene);
            var space = states.getState(BulletAppState.class).getPhysicsSpace();
            try (preview) {
                assertEquals(1, space.countJoints());
                assertNull(joint.getPhysicsSpace());
                for (int frame = 0; frame < 60; frame++) {
                    space.update(1f / 60);
                    viewer.updateLogicalState(1f / 60);
                    viewer.updateGeometricState();
                }
                assertEquals(2, viewer.getChild("Weight").getLocalTranslation().y, 0.01f);
            }
            assertEquals(0, space.countJoints());
            assertEquals(0, space.countRigidBodies());
            assertSame(joint, b.listJoints()[0]);
        }
    }
}
