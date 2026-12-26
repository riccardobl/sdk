package com.jme3.gde.core.sceneexplorer.nodes.actions;

import com.jme3.bullet.control.RigidBodyControl;
import com.jme3.bullet.joints.Constraint;
import com.jme3.bullet.joints.HingeJoint;
import com.jme3.bullet.joints.Point2PointJoint;
import com.jme3.bullet.joints.SixDofJoint;
import com.jme3.bullet.joints.SliderJoint;
import com.jme3.gde.core.undoredo.AbstractUndoableSceneEdit;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import java.util.ArrayList;
import java.util.List;

/** A native Minie constraint shared by its two bodies. Only accessed on the scene thread. */
final class JointEdit extends AbstractUndoableSceneEdit {
    enum Type {
        HINGE("Hinge"), BALL("Ball and socket"), SLIDER("Slider"), FIXED("Fixed"), SIX_DOF("Six degrees of freedom");
        private final String label;
        Type(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    record Limits(Vector3f linearMin, Vector3f linearMax, Vector3f angularMin, Vector3f angularMax) {
        static final Limits LOCKED = new Limits(Vector3f.ZERO, Vector3f.ZERO, Vector3f.ZERO, Vector3f.ZERO);

        Limits {
            if (!Vector3f.isValidVector(linearMin) || !Vector3f.isValidVector(linearMax)
                    || !Vector3f.isValidVector(angularMin) || !Vector3f.isValidVector(angularMax)) {
                throw new IllegalArgumentException("All six limits must be finite.");
            }
            for (int i = 0; i < 3; i++) {
                if (linearMin.get(i) > linearMax.get(i) || angularMin.get(i) > angularMax.get(i)) {
                    throw new IllegalArgumentException("Each minimum must be at most its maximum.");
                }
                // Bullet decomposes these frames as XYZ Euler angles.
                int bound = i == 1 ? 90 : 180;
                if (angularMin.get(i) <= -bound || angularMax.get(i) >= bound) {
                    throw new IllegalArgumentException("Use angles inside ±180° on X and Z and inside ±90° on Y.");
                }
            }
        }
    }

    record Settings(Type type, Vector3f pivot, Vector3f axis, float lower, float upper,
            float speed, float strength, Limits limits) {
        Settings(Type type, Vector3f pivot, Vector3f axis, float lower, float upper) {
            this(type, pivot, axis, lower, upper, 0, 0, Limits.LOCKED);
        }


        Settings {
            if (!Vector3f.isValidVector(pivot) || !Vector3f.isValidVector(axis) || !axis.isUnitVector()) {
                throw new IllegalArgumentException("Enter a finite pivot and a unit axis.");
            }
            if (!Float.isFinite(lower) || !Float.isFinite(upper) || lower > upper) {
                throw new IllegalArgumentException("The lower limit must not exceed the upper limit.");
            }
            if (!Float.isFinite(speed) || !Float.isFinite(strength) || strength < 0 || limits == null) {
                throw new IllegalArgumentException("Use a finite speed and a non-negative motor strength.");
            }
            if (type == Type.HINGE && (lower < -180 || upper > 180)) {
                throw new IllegalArgumentException("Hinge limits must be between -180 and 180 degrees.");
            }
        }

        Constraint create(RigidBodyControl a, RigidBodyControl b) {
            if (!a.isDynamic() && !b.isDynamic()) {
                throw new IllegalArgumentException("At least one body must be dynamic.");
            }
            if (!a.isEnabled() || !b.isEnabled()) {
                throw new IllegalArgumentException("Enable both rigid bodies first.");
            }
            if (a.isApplyPhysicsLocal() || b.isApplyPhysicsLocal()) {
                throw new IllegalArgumentException("Both controls must use world coordinates.");
            }
            // Minie expects scaled local offsets. Physics positions already include parent scale.
            Quaternion inverseA = a.getPhysicsRotation(null).inverseLocal();
            Quaternion inverseB = b.getPhysicsRotation(null).inverseLocal();
            Vector3f localA = inverseA.mult(pivot.subtract(a.getPhysicsLocation(null)));
            Vector3f localB = inverseB.mult(pivot.subtract(b.getPhysicsLocation(null)));
            return switch (type) {
                case BALL -> new Point2PointJoint(a, b, localA, localB);
                case HINGE -> {
                    var hinge = new HingeJoint(a, b, localA, localB, inverseA.mult(axis), inverseB.mult(axis));
                    hinge.setLimit(lower * FastMath.DEG_TO_RAD, upper * FastMath.DEG_TO_RAD);
                    if (strength > 0) {
                        hinge.enableMotor(true, speed * FastMath.DEG_TO_RAD, strength);
                    }
                    yield hinge;
                }
                case SLIDER -> {
                    var reference = Math.abs(axis.y) < 0.9f ? Vector3f.UNIT_Y : Vector3f.UNIT_Z;
                    var z = axis.cross(reference).normalizeLocal();
                    var frame = new Quaternion().fromAxes(axis, z.cross(axis), z);
                    var slider = new SliderJoint(a, b, localA, localB, inverseA.mult(frame).toRotationMatrix(),
                            inverseB.mult(frame).toRotationMatrix(), true);
                    slider.setLowerLinLimit(lower);
                    slider.setUpperLinLimit(upper);
                    slider.setLowerAngLimit(0);
                    slider.setUpperAngLimit(0);
                    if (strength > 0) {
                        slider.setTargetLinMotorVelocity(speed);
                        slider.setMaxLinMotorForce(strength);
                        slider.setPoweredLinMotor(true);
                    }
                    yield slider;
                }
                case FIXED, SIX_DOF -> {
                    Limits range = type == Type.FIXED ? Limits.LOCKED : limits;
                    var joint = new SixDofJoint(a, b, localA, localB, inverseA.toRotationMatrix(),
                            inverseB.toRotationMatrix(), true);
                    joint.setAngularLowerLimit(range.angularMin().mult(FastMath.DEG_TO_RAD));
                    joint.setAngularUpperLimit(range.angularMax().mult(FastMath.DEG_TO_RAD));
                    joint.setLinearLowerLimit(range.linearMin());
                    joint.setLinearUpperLimit(range.linearMax());
                    yield joint;
                }
            };
        }
    }

    static List<Constraint> between(RigidBodyControl a, RigidBodyControl b) {
        if (a == null || b == null || a == b) {
            throw new IllegalArgumentException("Select two different objects with rigid body controls.");
        }
        var result = new ArrayList<Constraint>();
        for (var joint : a.listJoints()) {
            if (joint instanceof Constraint constraint && joint.findOtherBody(a) == b) {
                result.add(constraint);
            }
        }
        return result;
    }

    private final RigidBodyControl a;
    private final RigidBodyControl b;
    private final Constraint before;
    private final Settings settings;
    private final Runnable changed;
    private Constraint after;

    JointEdit(RigidBodyControl a, RigidBodyControl b, Constraint before, Settings settings, Runnable changed) {
        this.a = a;
        this.b = b;
        this.before = before;
        this.settings = settings;
        this.changed = changed;
    }

    @Override public String getPresentationName() {
        return settings == null ? "Remove physics joint" : "Add " + settings.type() + " joint";
    }

    @Override public void sceneRedo() {
        var existing = between(a, b);
        if (a.getPhysicsSpace() != null || b.getPhysicsSpace() != null) {
            throw new IllegalArgumentException("Stop physics before editing joints.");
        }
        if (before != null) {
            if (!existing.contains(before)) {
                throw new IllegalArgumentException("This joint has already been removed.");
            }
            before.destroy();
        } else if (existing.isEmpty()) {
            if (after == null) {
                after = settings.create(a, b);
            } else {
                restore(after);
            }
        } else {
            throw new IllegalArgumentException("Remove the existing joint before adding a new one.");
        }
    }

    @Override public void sceneUndo() {
        if (before == null) {
            after.destroy();
        } else {
            restore(before);
        }
    }

    private void restore(Constraint joint) {
        // destroy() only unlinks the ends. Restore the exact native object, including its motors.
        a.addJoint(joint);
        b.addJoint(joint);
    }

    @Override public void awtUndo() { changed.run(); }
    @Override public void awtRedo() { changed.run(); }
}
