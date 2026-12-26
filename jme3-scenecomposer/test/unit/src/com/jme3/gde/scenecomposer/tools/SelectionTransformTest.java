package com.jme3.gde.scenecomposer.tools;

import com.jme3.gde.scenecomposer.tools.SelectionTransform.Pivot;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class SelectionTransformTest {
    private final Node first = new Node("First");
    private final Node second = new Node("Second");

    @Test void rotateAroundCenterAcrossParentsAndUndoOnce() {
        var parent = new Node();
        parent.rotate(0, 0, FastMath.HALF_PI);
        parent.setLocalScale(2);
        parent.attachChild(second);
        first.setLocalTranslation(-2, 0, 0);
        second.setLocalTranslation(0, -1, 0);
        var edit = new SelectionTransform(first, List.of(first, second), Pivot.CENTER, Vector3f.ZERO, () -> {});
        var delta = new Quaternion().fromAngleAxis(86 * FastMath.DEG_TO_RAD, Vector3f.UNIT_Z);
        edit.rotate(delta, 15);
        edit.rotate(delta, 15);
        assertTrue(edit.changed());
        assertTrue(first.getWorldTranslation().distance(new Vector3f(0, -2, 0)) < 1e-5f);
        assertTrue(second.getWorldTranslation().distance(new Vector3f(0, 2, 0)) < 1e-5f);
        edit.sceneUndo();
        assertEquals(new Vector3f(0, -1, 0), second.getLocalTranslation());
        edit.sceneRedo();
        assertTrue(second.getWorldRotation().mult(Vector3f.UNIT_X).distance(new Vector3f(-1, 0, 0)) < 1e-5f);
    }

    @Test void cursorScaleSkipsSelectedDescendantsAndKeepsRatios() {
        first.attachChild(second);
        first.setLocalTranslation(3, 0, 0);
        second.setLocalTranslation(1, 0, 0);
        var edit = new SelectionTransform(first, List.of(second, first), Pivot.CURSOR, Vector3f.UNIT_X, () -> {});
        edit.scale(new Vector3f(1.97f, 1, 1), 0.1f);
        assertEquals(new Vector3f(7, 0, 0), second.getWorldTranslation());
        assertEquals(Vector3f.UNIT_XYZ, second.getLocalScale());
        edit.sceneUndo();
        assertEquals(new Vector3f(4, 0, 0), second.getWorldTranslation());
    }

    @Test void invalidParentsCannotPartiallyApplyAndIndividualOriginsStayFixed() {
        first.setLocalTranslation(1, 2, 3);
        var parent = new Node();
        parent.attachChild(second);
        parent.setLocalScale(0, 1, 1);
        var edit = new SelectionTransform(first, List.of(first, second), Pivot.CENTER, Vector3f.ZERO, () -> {});
        edit.scale(new Vector3f(3, 3, 3), 0);
        assertFalse(edit.changed());
        var local = new SelectionTransform(first, List.of(first, second), Pivot.EACH, Vector3f.ZERO, () -> {});
        local.scale(new Vector3f(2, 2, 2), 0);
        assertEquals(new Vector3f(1, 2, 3), first.getLocalTranslation());
        assertEquals(2, second.getLocalScale().y);
    }
}
