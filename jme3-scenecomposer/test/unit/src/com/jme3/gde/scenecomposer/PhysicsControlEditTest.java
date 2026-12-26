package com.jme3.gde.scenecomposer;

import com.jme3.bullet.control.CharacterControl;
import com.jme3.bullet.control.RigidBodyControl;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.system.NativeLibraryLoader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PhysicsControlEditTest {
    @BeforeAll static void loadBullet() {
        NativeLibraryLoader.loadNativeLibrary("bulletjme", true);
    }

    @Test void addingBodyKeepsWorldPositionAndUndoTargetsTheSelectedChild() {
        var parent = new Node("Tree");
        parent.setLocalTranslation(6, 8, 1);
        parent.rotate(0, 0.6f, 0);
        parent.setLocalScale(2);
        var trunk = new Geometry("Trunk", new Box(1, 2, 1));
        parent.attachChild(trunk);
        parent.attachChild(new Node("Leaves"));
        trunk.setLocalTranslation(1, 2, 3);
        var world = trunk.getWorldTranslation().clone();
        var edit = PhysicsControlEdit.body(trunk, 0, () -> {});
        edit.sceneRedo();
        var body = trunk.getControl(RigidBodyControl.class);
        assertEquals(world, body.getPhysicsLocation(null));
        assertEquals(0, parent.getChildIndex(trunk));
        edit.sceneUndo();
        assertNull(trunk.getControl(RigidBodyControl.class));
        edit.sceneRedo();
        assertSame(body, trunk.getControl(0));
        assertEquals(0, parent.getNumControls());
        assertEquals(world, trunk.getWorldTranslation());
    }

    @Test void undoRestoresOriginalBodyAndControlOrderOnRoot() {
        var root = new Geometry("Body", new Box(1, 1, 1));
        var old = new RigidBodyControl(4);
        root.addControl(old);
        var character = PhysicsControlEdit.character(root, 1, 2, () -> {});
        character.sceneRedo();
        var edit = PhysicsControlEdit.body(root, 8, () -> {});
        edit.sceneRedo();
        assertEquals(8, root.getControl(RigidBodyControl.class).getMass());
        edit.sceneUndo();
        assertSame(old, root.getControl(0));
        assertInstanceOf(CharacterControl.class, root.getControl(1));
        character.sceneUndo();
        assertEquals(1, root.getNumControls());
        assertThrows(IllegalArgumentException.class, () -> PhysicsControlEdit.body(root, Float.NaN, () -> {}));
        assertThrows(IllegalArgumentException.class, () -> PhysicsControlEdit.character(root, 0, 2, () -> {}));
        assertSame(old, root.getControl(0));
    }
}
