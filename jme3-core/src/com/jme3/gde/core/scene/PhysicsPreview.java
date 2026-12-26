package com.jme3.gde.core.scene;

import com.jme3.app.state.AppStateManager;
import com.jme3.bullet.BulletAppState;
import com.jme3.bullet.control.PhysicsControl;
import com.jme3.bullet.joints.Constraint;
import com.jme3.bullet.control.RigidBodyControl;
import com.jme3.bullet.control.VehicleControl;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;

/** Runs on the scene thread. Only the disposable copy enters the preview space. */
final class PhysicsPreview implements AutoCloseable {
    private final AppStateManager states;
    private final BulletAppState bullet = new BulletAppState();
    private final Node parent;
    private final Spatial original;
    private final Spatial simulation;
    private final int index;
    private final ArrayList<Constraint> addedJoints = new ArrayList<>();
    private boolean closed;

    PhysicsPreview(AppStateManager states, Spatial original) {
        this.states = states;
        this.original = original;
        parent = original.getParent();
        index = parent.getChildIndex(original);
        simulation = original.clone();
        if (simulation == original || simulation.getParent() != null) {
            throw new IllegalStateException("The selected scene cannot be cloned for physics preview.");
        }
        isolateControls(original, simulation);
        try {
            states.attach(bullet);
            var space = bullet.getPhysicsSpace();
            space.addAll(simulation);
            // Minie adds controls recursively, but two bodies can reference the same unregistered joint.
            for (var body : space.getRigidBodyList()) {
                for (var joint : body.listJoints()) {
                    if (joint instanceof Constraint constraint && joint.getPhysicsSpace() == null
                            && (joint.getBodyA() == null || space.contains(joint.getBodyA()))
                            && (joint.getBodyB() == null || space.contains(joint.getBodyB()))) {
                        space.addJoint(joint);
                        addedJoints.add(constraint);
                    }
                }
            }
            parent.attachChildAt(simulation, index);
            original.removeFromParent();
        } catch (RuntimeException | LinkageError failure) {
            close();
            throw failure;
        }
    }

    void setDebugVisible(boolean visible) {
        bullet.setDebugAxisLength(0.35f);
        bullet.setDebugEnabled(visible);
    }

    private static void isolateControls(Spatial source, Spatial copy) {
        var originals = Collections.newSetFromMap(new IdentityHashMap<PhysicsControl, Boolean>());
        source.depthFirstTraversal(spatial -> {
            for (int i = 0; i < spatial.getNumControls(); i++) {
                if (spatial.getControl(i) instanceof PhysicsControl control) {
                    originals.add(control);
                }
            }
        });
        copy.depthFirstTraversal(spatial -> {
            for (int i = 0; i < spatial.getNumControls(); i++) {
                if (spatial.getControl(i) instanceof PhysicsControl control) {
                    if (originals.contains(control) || control.getPhysicsSpace() != null) {
                        throw new IllegalStateException("Cannot isolate a physics control on " + spatial.getName());
                    }
                    // Minie 9 can clone the native body but keep the original spatial as its target.
                    if ((control instanceof RigidBodyControl body && body.getSpatial() != spatial)
                            || (control instanceof VehicleControl vehicle && vehicle.getSpatial() != spatial)) {
                        spatial.removeControl(control);
                        spatial.addControlAt(i, control);
                    }
                }
            }
        });
    }

    @Override public void close() {
        if (closed) {
            return;
        }
        closed = true;
        simulation.removeFromParent();
        if (original.getParent() == null) {
            parent.attachChildAt(original, Math.min(index, parent.getQuantity()));
        }
        try {
            if (bullet.getPhysicsSpace() != null) {
                for (var joint : addedJoints) {
                    if (joint.getPhysicsSpace() == bullet.getPhysicsSpace()) {
                        bullet.getPhysicsSpace().removeJoint(joint);
                    }
                }
                bullet.getPhysicsSpace().removeAll(simulation);
            }
        } finally {
            states.detach(bullet);
            // A rapid Play / Stop can detach the state before its first initialize().
            bullet.stopPhysics();
        }
    }
}
