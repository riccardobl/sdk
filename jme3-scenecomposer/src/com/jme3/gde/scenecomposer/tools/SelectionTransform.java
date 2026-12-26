package com.jme3.gde.scenecomposer.tools;

import com.jme3.bullet.control.CharacterControl;
import com.jme3.bullet.control.RigidBodyControl;
import com.jme3.gde.core.undoredo.AbstractUndoableSceneEdit;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Transform;
import com.jme3.math.Vector3f;
import com.jme3.scene.Spatial;
import java.util.ArrayList;
import java.util.List;

/** One gesture, always evaluated relative to the original pose on the render thread. */
public final class SelectionTransform extends AbstractUndoableSceneEdit {
    public enum Pivot {
        CENTER("Selection center"), ACTIVE("First object"), CURSOR("3D cursor"), EACH("Individual origins");
        private final String label;
        Pivot(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    private record Target(Spatial spatial, Transform before, Transform world, Transform after) {}
    private final List<Target> targets = new ArrayList<>();
    private final Vector3f pivot;
    private final Quaternion frame;
    private final Vector3f originalScale;
    private final Runnable refresh;
    private String name;

    public SelectionTransform(Spatial anchor, List<Spatial> selection, Pivot mode, Vector3f cursor, Runnable refresh) {
        this.refresh = refresh;
        frame = anchor.getWorldRotation().clone();
        originalScale = anchor.getLocalScale().clone();
        var sum = new Vector3f();
        for (var spatial : SelectionMove.roots(anchor, selection)) {
            var local = spatial.getLocalTransform().clone();
            var world = spatial.getWorldTransform().clone();
            targets.add(new Target(spatial, local, world, local.clone()));
            sum.addLocal(world.getTranslation());
        }
        pivot = switch (mode) {
            case CENTER -> sum.divideLocal(targets.size());
            case ACTIVE -> anchor.getWorldTranslation().clone();
            case CURSOR -> cursor.clone();
            case EACH -> null;
        };
    }

    public void rotate(Quaternion delta, float snapDegrees) {
        if (snapDegrees > 0) {
            var axis = new Vector3f();
            float angle = delta.toAngleAxis(axis);
            float step = snapDegrees * FastMath.DEG_TO_RAD;
            delta = new Quaternion().fromAngleAxis(Math.round(angle / step) * step, axis);
        }
        preview(delta, null);
    }

    public void scale(Vector3f next, float step) {
        var factors = new Vector3f();
        for (int i = 0; i < 3; i++) {
            float base = originalScale.get(i);
            float factor = base == 0 ? 1 : next.get(i) / base;
            if (step > 0) {
                factor = 1 + Math.round((factor - 1) / step) * step;
            }
            factors.set(i, factor);
        }
        if (Vector3f.isValidVector(factors)) {
            preview(null, factors);
        }
    }

    private void preview(Quaternion rotation, Vector3f factors) {
        var pending = new ArrayList<Transform>(targets.size());
        for (var target : targets) {
            var parent = target.spatial.getParent();
            var next = target.before.clone();
            if (rotation != null) {
                var world = rotation.mult(target.world.getRotation());
                var local = parent == null ? world : parent.getWorldRotation().inverse().mult(world);
                if (!Float.isFinite(local.norm()) || local.norm() == 0) {
                    return;
                }
                next.setRotation(local.normalizeLocal());
            } else {
                next.setScale(target.before.getScale().mult(factors));
            }
            if (pivot != null) {
                var offset = target.world.getTranslation().subtract(pivot);
                // Local scales cannot represent shear. Scale spacing in the anchor's basis.
                var moved = rotation != null ? rotation.mult(offset)
                        : frame.mult(frame.inverse().mult(offset).multLocal(factors));
                moved.addLocal(pivot);
                next.setTranslation(parent == null ? moved : parent.worldToLocal(moved, null));
            }
            if (!Vector3f.isValidVector(next.getTranslation()) || !Vector3f.isValidVector(next.getScale())) {
                return;
            }
            pending.add(next);
        }
        name = rotation == null ? "Scale selection" : "Rotate selection";
        for (int i = 0; i < targets.size(); i++) {
            var target = targets.get(i);
            target.after.set(pending.get(i));
            target.spatial.setLocalTransform(target.after);
        }
    }

    public boolean changed() {
        return targets.stream().anyMatch(t -> !t.before.equals(t.after));
    }

    private void apply(boolean undo) {
        for (var target : targets) {
            var spatial = target.spatial;
            spatial.setLocalTransform(undo ? target.before : target.after);
            var body = spatial.getControl(RigidBodyControl.class);
            if (body != null) {
                var transform = body.isApplyPhysicsLocal() ? spatial.getLocalTransform() : spatial.getWorldTransform();
                body.setPhysicsLocation(transform.getTranslation());
                body.setPhysicsRotation(transform.getRotation());
            }
            var character = spatial.getControl(CharacterControl.class);
            if (character != null) {
                character.setPhysicsLocation(spatial.getWorldTranslation());
            }
        }
        refresh.run();
    }

    @Override public String getPresentationName() { return name; }
    @Override public void sceneUndo() { apply(true); }
    @Override public void sceneRedo() { apply(false); }
}
