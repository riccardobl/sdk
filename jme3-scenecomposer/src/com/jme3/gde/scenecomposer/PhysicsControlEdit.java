package com.jme3.gde.scenecomposer;

import com.jme3.bullet.collision.shapes.CapsuleCollisionShape;
import com.jme3.bullet.control.CharacterControl;
import com.jme3.bullet.control.PhysicsControl;
import com.jme3.bullet.control.RigidBodyControl;
import com.jme3.gde.core.undoredo.AbstractUndoableSceneEdit;
import com.jme3.scene.Spatial;

/** Replace a control in place. Minie reads the world transform when the control is attached. */
final class PhysicsControlEdit extends AbstractUndoableSceneEdit {
    private final Spatial target;
    private final PhysicsControl original;
    private final PhysicsControl replacement;
    private final int index;
    private final Runnable changed;

    static PhysicsControlEdit body(Spatial target, float mass, Runnable changed) {
        if (!Float.isFinite(mass) || mass < 0) {
            throw new IllegalArgumentException("Mass must be a finite, non-negative number.");
        }
        return new PhysicsControlEdit(target, target.getControl(RigidBodyControl.class),
                new RigidBodyControl(mass), changed);
    }

    static PhysicsControlEdit character(Spatial target, float radius, float height, Runnable changed) {
        if (!Float.isFinite(radius) || radius <= 0 || !Float.isFinite(height) || height <= 0) {
            throw new IllegalArgumentException("Radius and height must be finite, positive numbers.");
        }
        return new PhysicsControlEdit(target, target.getControl(CharacterControl.class),
                new CharacterControl(new CapsuleCollisionShape(radius, height), 0.03f), changed);
    }

    private PhysicsControlEdit(Spatial target, PhysicsControl original,
            PhysicsControl replacement, Runnable changed) {
        if (original != null && original.getPhysicsSpace() != null) {
            throw new IllegalArgumentException("Stop the simulation before replacing an active physics control.");
        }
        if (original instanceof RigidBodyControl body && body.countJoints() > 0) {
            throw new IllegalArgumentException("Remove the body's joints before replacing its control.");
        }
        this.target = target;
        this.original = original;
        this.replacement = replacement;
        this.changed = changed;
        int position = 0;
        while (position < target.getNumControls() && target.getControl(position) != original) {
            position++;
        }
        index = position;
    }

    private void replace(PhysicsControl before, PhysicsControl after) {
        if (after != null) {
            try {
                target.addControlAt(index, after);
            } catch (RuntimeException | LinkageError failure) {
                // Spatial adds the control before calling setSpatial, which may fail to build a mesh.
                target.removeControl(after);
                throw failure;
            }
        }
        if (before != null) {
            target.removeControl(before);
        }
    }

    @Override public String getPresentationName() {
        return replacement instanceof RigidBodyControl ? "Set rigid body" : "Set character control";
    }

    @Override public void sceneRedo() { replace(original, replacement); }
    @Override public void sceneUndo() { replace(replacement, original); }
    @Override public void awtRedo() { changed.run(); }
    @Override public void awtUndo() { changed.run(); }
}
