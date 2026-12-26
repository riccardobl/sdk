package com.jme3.gde.scenecomposer.tools;

import com.jme3.bullet.control.CharacterControl;
import com.jme3.bullet.control.RigidBodyControl;
import com.jme3.gde.core.undoredo.AbstractUndoableSceneEdit;
import com.jme3.math.Vector3f;
import com.jme3.scene.Spatial;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** A single translation gesture. All spatial accesses happen on the scene thread. */
public final class SelectionMove extends AbstractUndoableSceneEdit {
    private record Target(Spatial spatial, Vector3f before, Vector3f after) {}
    private final List<Target> targets = new ArrayList<>();
    private final Spatial anchor;
    private final Vector3f start;
    private final Runnable refresh;

    public SelectionMove(Spatial anchor, List<Spatial> selection, Runnable refresh) {
        this.anchor = anchor;
        this.start = anchor.getLocalTranslation().clone();
        this.refresh = refresh;
        for (var spatial : roots(anchor, selection)) {
            var before = spatial.getLocalTranslation().clone();
            targets.add(new Target(spatial, before, before.clone()));
        }
    }

    static List<Spatial> roots(Spatial anchor, List<Spatial> selection) {
        var result = new ArrayList<Spatial>();
        var roots = new LinkedHashSet<>(selection.contains(anchor) ? selection : List.of(anchor));
        for (Spatial spatial : roots) {
            // Moving a selected parent already carries all of its descendants.
            Spatial parent = spatial.getParent();
            while (parent != null && !roots.contains(parent)) {
                parent = parent.getParent();
            }
            if (parent == null) {
                result.add(spatial);
            }
        }
        return result;
    }

    /** Apply a snapped local target as the same world delta for every selected root. */
    public void preview(Vector3f position) {
        Vector3f delta = position.subtract(start);
        Spatial parent = anchor.getParent();
        if (parent != null) {
            delta = parent.getWorldRotation().mult(delta.multLocal(parent.getWorldScale()));
        }
        List<Vector3f> positions = new ArrayList<>(targets.size());
        for (Target target : targets) {
            parent = target.spatial.getParent();
            Vector3f local = delta;
            if (parent != null) {
                Vector3f scale = parent.getWorldScale();
                if (scale.x == 0 || scale.y == 0 || scale.z == 0) {
                    return;
                }
                local = parent.getWorldRotation().inverse().mult(delta).divideLocal(scale);
            }
            Vector3f next = target.before.add(local);
            if (!Vector3f.isValidVector(next)) {
                return;
            }
            positions.add(next);
        }
        for (int i = 0; i < targets.size(); i++) {
            Target target = targets.get(i);
            target.after.set(positions.get(i));
            target.spatial.setLocalTranslation(target.after);
        }
    }

    public boolean changed() {
        return targets.stream().anyMatch(target -> !target.before.equals(target.after));
    }

    private void apply(boolean undo) {
        for (Target target : targets) {
            Spatial spatial = target.spatial;
            spatial.setLocalTranslation(undo ? target.before : target.after);
            var body = spatial.getControl(RigidBodyControl.class);
            if (body != null) {
                body.setPhysicsLocation(spatial.getWorldTranslation());
            }
            var character = spatial.getControl(CharacterControl.class);
            if (character != null) {
                character.setPhysicsLocation(spatial.getWorldTranslation());
            }
        }
        refresh.run();
    }

    @Override public String getPresentationName() { return "Move selection"; }
    @Override public void sceneUndo() { apply(true); }
    @Override public void sceneRedo() { apply(false); }
}
