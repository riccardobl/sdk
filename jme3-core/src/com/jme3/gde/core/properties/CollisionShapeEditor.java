package com.jme3.gde.core.properties;

import com.jme3.bullet.collision.shapes.BoxCollisionShape;
import com.jme3.bullet.collision.shapes.CapsuleCollisionShape;
import com.jme3.bullet.collision.shapes.CollisionShape;
import com.jme3.bullet.collision.shapes.SphereCollisionShape;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GridLayout;
import java.beans.PropertyEditorSupport;
import java.beans.PropertyVetoException;
import java.beans.VetoableChangeListener;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import org.openide.explorer.propertysheet.ExPropertyEditor;
import org.openide.explorer.propertysheet.PropertyEnv;
import org.openide.util.Exceptions;

/** Replace a shape on confirmation, leaving shared shapes and undo history intact. */
public final class CollisionShapeEditor extends PropertyEditorSupport implements ExPropertyEditor {
    private PropertyEnv environment;
    private VetoableChangeListener validation;

    @Override public String getAsText() {
        return switch (getValue()) {
            case null -> "No shape";
            case BoxCollisionShape box -> "Box " + box.getHalfExtents(null);
            case SphereCollisionShape sphere -> "Sphere · " + sphere.getRadius();
            case CapsuleCollisionShape capsule -> "Capsule · " + capsule.getRadius() + " × " + capsule.getHeight();
            default -> getValue().getClass().getSimpleName();
        };
    }

    @Override public void attachEnv(PropertyEnv env) {
        removeValidation();
        environment = env;
        env.getFeatureDescriptor().setValue("canEditAsText", Boolean.FALSE);
    }

    @Override public boolean supportsCustomEditor() { return true; }

    private void removeValidation() {
        if (validation != null) {
            environment.removeVetoableChangeListener(validation);
            validation = null;
        }
    }

    @Override public Component getCustomEditor() {
        removeValidation();
        var original = (CollisionShape) getValue();
        var form = new Form(original);
        if (environment != null) {
            environment.setState(PropertyEnv.STATE_NEEDS_VALIDATION);
            validation = event -> {
                if (PropertyEnv.PROP_STATE.equals(event.getPropertyName())
                        && PropertyEnv.STATE_VALID.equals(event.getNewValue())) {
                    try {
                        var shape = form.build();
                        removeValidation();
                        if (shape != original) {
                            setValue(shape);
                        }
                    } catch (IllegalArgumentException ex) {
                        var veto = new PropertyVetoException(ex.getMessage(), event);
                        Exceptions.attachLocalizedMessage(veto, ex.getMessage());
                        throw veto;
                    }
                }
            };
            environment.addVetoableChangeListener(validation);
        }
        return form;
    }

    static final class Form extends JPanel {
        final JComboBox<String> kind = new JComboBox<>(new String[]{"Box", "Sphere", "Capsule"});
        final JComboBox<String> axis = new JComboBox<>(new String[]{"X", "Y", "Z"});
        final JTextField[] values = {new JTextField(10), new JTextField(10), new JTextField(10)};
        private final JLabel[] labels = {new JLabel(), new JLabel(), new JLabel()};
        private final CollisionShape original;

        Form(CollisionShape original) {
            super(new BorderLayout(12, 8));
            this.original = original;
            setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
            var names = new JPanel(new GridLayout(0, 1, 0, 6));
            var fields = new JPanel(new GridLayout(0, 1, 0, 6));
            add(names, BorderLayout.WEST);
            add(fields, BorderLayout.CENTER);
            names.add(new JLabel("Shape"));
            fields.add(kind);
            for (int i = 0; i < values.length; i++) {
                labels[i].setLabelFor(values[i]);
                names.add(labels[i]);
                fields.add(values[i]);
            }
            names.add(new JLabel("Capsule axis"));
            fields.add(axis);
            axis.setSelectedIndex(1);
            if (original instanceof SphereCollisionShape) {
                kind.setSelectedIndex(1);
            } else if (original instanceof CapsuleCollisionShape capsule) {
                kind.setSelectedIndex(2);
                axis.setSelectedIndex(capsule.getAxis());
            } else if (original != null && !(original instanceof BoxCollisionShape)) {
                kind.addItem("Keep " + original.getClass().getSimpleName());
                kind.setSelectedIndex(3);
            }
            kind.addActionListener(event -> populate());
            populate();
        }

        private void populate() {
            String[] dimensions = switch (kind.getSelectedIndex()) {
                case 0 -> new String[]{"Half extent X", "Half extent Y", "Half extent Z"};
                case 1 -> new String[]{"Radius"};
                case 2 -> new String[]{"Radius", "Cylinder height"};
                default -> new String[0];
            };
            axis.setEnabled(kind.getSelectedIndex() == 2);
            for (int i = 0; i < values.length; i++) {
                boolean visible = i < dimensions.length;
                labels[i].setText(visible ? dimensions[i] : "");
                values[i].setVisible(visible);
                values[i].setText("1.0");
            }
            if (kind.getSelectedIndex() == 0 && original instanceof BoxCollisionShape box) {
                var size = box.getHalfExtents(null);
                for (int i = 0; i < 3; i++) {
                    values[i].setText(Float.toString(size.get(i)));
                }
            } else if (kind.getSelectedIndex() == 1 && original instanceof SphereCollisionShape sphere) {
                values[0].setText(Float.toString(sphere.getRadius()));
            } else if (kind.getSelectedIndex() == 2 && original instanceof CapsuleCollisionShape capsule) {
                values[0].setText(Float.toString(capsule.getRadius()));
                values[1].setText(Float.toString(capsule.getHeight()));
            }
        }

        private float dimension(int index) {
            float value;
            try {
                value = Float.parseFloat(values[index].getText());
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Enter a number for " + labels[index].getText() + ".");
            }
            if (!Float.isFinite(value) || value <= 0) {
                throw new IllegalArgumentException(labels[index].getText() + " must be finite and positive.");
            }
            return value;
        }

        CollisionShape build() {
            if (kind.getSelectedIndex() == 3) {
                return original;
            }
            float first = dimension(0);
            CollisionShape result;
            if (kind.getSelectedIndex() == 0) {
                var size = new com.jme3.math.Vector3f(first, dimension(1), dimension(2));
                if (original instanceof BoxCollisionShape box && box.getHalfExtents(null).equals(size)) {
                    return original;
                }
                result = new BoxCollisionShape(size);
                if (original instanceof BoxCollisionShape box && box.getMargin() > 0) {
                    result.setMargin(box.getMargin());
                }
            } else if (kind.getSelectedIndex() == 1) {
                if (original instanceof SphereCollisionShape sphere && sphere.getRadius() == first) {
                    return original;
                }
                result = new SphereCollisionShape(first);
            } else {
                float height = dimension(1);
                int direction = axis.getSelectedIndex();
                if (original instanceof CapsuleCollisionShape capsule && capsule.getRadius() == first
                        && capsule.getHeight() == height && capsule.getAxis() == direction) {
                    return original;
                }
                result = new CapsuleCollisionShape(first, height, direction);
            }
            if (original != null) {
                var scale = original.getScale(null);
                if (!result.canScale(scale)) {
                    throw new IllegalArgumentException("The selected shape does not support the current scale " + scale);
                }
                result.setScale(scale);
                result.setContactFilterEnabled(original.isContactFilterEnabled());
            }
            return result;
        }
    }
}
