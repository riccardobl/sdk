package com.jme3.gde.scenecomposer.tools;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class SelectionMoveTest {
    @Test void transformsEachRootInWorldSpaceAndUndoesAsOneEdit() {
        Node root = new Node("scene");
        Node a = new Node("a");
        Node b = new Node("b");
        Node child = new Node("child");
        Node parent = new Node("parent");
        root.attachChild(a);
        root.attachChild(parent);
        a.attachChild(child);
        parent.attachChild(b);
        parent.setLocalScale(2, 3, 4);
        parent.rotate(0, FastMath.HALF_PI, 0);
        a.setLocalTranslation(1, 2, 3);
        b.setLocalTranslation(2, 0, 0);
        child.setLocalTranslation(1, 0, 0);
        var original = b.getWorldTranslation().clone();
        var move = new SelectionMove(a, List.of(child, a, b), () -> { });
        assertFalse(move.changed());
        move.preview(new Vector3f(2, 3, 4));
        move.preview(new Vector3f(4, 5, 6));
        assertTrue(move.changed());
        assertEquals(new Vector3f(5, 5, 6), child.getWorldTranslation());
        assertEquals(0f, original.add(3, 3, 3).distance(b.getWorldTranslation()), 0.0001f);
        move.sceneUndo();
        assertEquals(original, b.getWorldTranslation());
        assertEquals(new Vector3f(2, 2, 3), child.getWorldTranslation());
        move.sceneRedo();
        assertEquals(new Vector3f(5, 5, 6), child.getWorldTranslation());
        assertEquals(0f, original.add(3, 3, 3).distance(b.getWorldTranslation()), 0.0001f);
    }

    @Test void singularParentPreventsPartialMovement() {
        Node a = new Node("a");
        Node b = new Node("b");
        Node parent = new Node("parent");
        parent.setLocalScale(1, 0, 1);
        parent.attachChild(b);
        var move = new SelectionMove(a, List.of(a, b), () -> { });
        move.preview(Vector3f.UNIT_X);
        assertFalse(move.changed());
        assertEquals(Vector3f.ZERO, a.getLocalTranslation());
        assertEquals(Vector3f.ZERO, b.getLocalTranslation());
    }
}
