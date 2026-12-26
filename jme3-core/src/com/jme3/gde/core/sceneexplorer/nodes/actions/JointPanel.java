package com.jme3.gde.core.sceneexplorer.nodes.actions;

import com.jme3.math.Vector3f;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.CardLayout;
import javax.swing.JCheckBox;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

/** All fields use world coordinates. Native objects are created only after confirmation. */
final class JointPanel extends JPanel {
    private final JComboBox<JointEdit.Type> type = new JComboBox<>(JointEdit.Type.values());
    private final JComboBox<String> axis = new JComboBox<>(new String[]{"X", "Y", "Z"});
    private final JTextField[] coordinates = new JTextField[3];
    private final JTextField lower = new JTextField(7);
    private final JTextField upper = new JTextField(7);
    private final JLabel limits = new JLabel();

    private final JCheckBox motor = new JCheckBox("Motor");
    private final JTextField speed = new JTextField("30");
    private final JTextField strength = new JTextField("1");
    private final JLabel velocityLabel = new JLabel();
    private final JLabel strengthLabel = new JLabel();
    private final CardLayout cards = new CardLayout();
    private final JPanel options = new JPanel(cards);
    private final JTextField[][] ranges = new JTextField[4][3];

    JointPanel(String first, String second, Vector3f pivot) {
        super(new BorderLayout(8, 12));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        add(new JLabel(first + "   ↔   " + second), BorderLayout.NORTH);
        JPanel labels = new JPanel(new GridLayout(0, 1, 0, 8));
        JPanel fields = new JPanel(new GridLayout(0, 1, 0, 8));
        add(labels, BorderLayout.WEST);
        add(fields, BorderLayout.CENTER);
        labels.add(new JLabel("Joint type"));
        fields.add(type);
        labels.add(new JLabel("World pivot"));
        var position = new JPanel(new GridLayout(1, 3, 8, 0));
        for (int i = 0; i < 3; i++) {
            var coordinate = new JPanel(new BorderLayout(4, 0));
            String label = axis.getItemAt(i);
            coordinates[i] = new JTextField(Float.toString(pivot.get(i)), 6);
            coordinates[i].getAccessibleContext().setAccessibleName("World pivot " + label);
            coordinate.add(new JLabel(label), BorderLayout.WEST);
            coordinate.add(coordinates[i], BorderLayout.CENTER);
            position.add(coordinate);
        }
        fields.add(position);
        add(options, BorderLayout.SOUTH);
        var basic = new JPanel(new BorderLayout(8, 0));
        labels = new JPanel(new GridLayout(0, 1, 0, 8));
        fields = new JPanel(new GridLayout(0, 1, 0, 8));
        basic.add(labels, BorderLayout.WEST);
        basic.add(fields, BorderLayout.CENTER);
        options.add(basic, "axis");
        labels.add(new JLabel("World axis"));
        fields.add(axis);
        axis.setSelectedIndex(1);
        labels.add(limits);
        var range = new JPanel(new GridLayout(1, 2, 8, 0));
        lower.getAccessibleContext().setAccessibleName("Lower limit");
        upper.getAccessibleContext().setAccessibleName("Upper limit");
        range.add(lower);
        range.add(upper);
        fields.add(range);
        labels.add(motor);
        fields.add(new JLabel("Drive along the joint axis"));
        labels.add(velocityLabel);
        fields.add(speed);
        labels.add(strengthLabel);
        fields.add(strength);
        motor.addActionListener(event -> updateMotor());

        var six = new JPanel(new GridLayout(0, 5, 6, 6));
        String[] names = {"Min (units)", "Max (units)", "Min (°)", "Max (°)"};
        six.add(new JLabel("Axis"));
        for (String name : names) {
            six.add(new JLabel(name));
        }
        for (int i = 0; i < 3; i++) {
            six.add(new JLabel(axis.getItemAt(i)));
            for (int j = 0; j < names.length; j++) {
                var field = new JTextField("0", 6);
                field.getAccessibleContext().setAccessibleName(axis.getItemAt(i) + " " + names[j]);
                six.add(field);
                ranges[j][i] = field;
            }
        }
        var frames = new JPanel(new BorderLayout(0, 8));
        frames.add(six);
        frames.add(new JLabel("Axes start in world space. Set both limits to zero to lock an axis."), BorderLayout.SOUTH);
        options.add(frames, "six");
        options.add(new JLabel("Free rotation around the pivot"), "ball");
        options.add(new JLabel("All translation and rotation locked"), "fixed");
        type.addActionListener(event -> updateFields());
        updateFields();
    }

    private void updateFields() {
        boolean hinge = type.getSelectedItem() == JointEdit.Type.HINGE;
        boolean slider = type.getSelectedItem() == JointEdit.Type.SLIDER;
        cards.show(options, switch ((JointEdit.Type) type.getSelectedItem()) {
            case SIX_DOF -> "six";
            case BALL -> "ball";
            case FIXED -> "fixed";
            default -> "axis";
        });
        velocityLabel.setText(hinge ? "Speed (°/s)" : "Speed (units/s)");
        strengthLabel.setText(hinge ? "Max impulse" : "Max force");
        speed.setText(hinge ? "30" : "1");
        motor.setSelected(false);
        updateMotor();
        axis.setEnabled(hinge || slider);
        limits.setText(hinge ? "Limits (degrees)" : slider ? "Limits (units)" : "Limits");
        lower.setEnabled(axis.isEnabled());
        upper.setEnabled(axis.isEnabled());
        lower.setText(hinge ? "-90" : slider ? "-1" : "");
        upper.setText(hinge ? "90" : slider ? "1" : "");
    }

    private void updateMotor() {
        speed.setEnabled(motor.isSelected());
        strength.setEnabled(motor.isSelected());
        velocityLabel.setEnabled(motor.isSelected());
        strengthLabel.setEnabled(motor.isSelected());
    }

    private Vector3f limits(int column) {
        var result = new Vector3f();
        for (int i = 0; i < 3; i++) {
            result.set(i, Float.parseFloat(ranges[column][i].getText()));
        }
        return result;
    }

    JointEdit.Settings settings() {
        try {
            var pivot = new Vector3f();
            var direction = new Vector3f();
            direction.set(axis.getSelectedIndex(), 1);
            for (int i = 0; i < 3; i++) {
                pivot.set(i, Float.parseFloat(coordinates[i].getText()));
            }
            var selected = (JointEdit.Type) type.getSelectedItem();
            float maximum = motor.isSelected() ? Float.parseFloat(strength.getText()) : 0;
            if (motor.isSelected() && maximum <= 0) {
                throw new IllegalArgumentException("Enter a positive motor strength.");
            }
            return new JointEdit.Settings(selected, pivot, direction,
                    lower.isEnabled() ? Float.parseFloat(lower.getText()) : 0,
                    upper.isEnabled() ? Float.parseFloat(upper.getText()) : 0,
                    motor.isSelected() ? Float.parseFloat(speed.getText()) : 0, maximum,
                    selected == JointEdit.Type.SIX_DOF
                            ? new JointEdit.Limits(limits(0), limits(1), limits(2), limits(3))
                            : JointEdit.Limits.LOCKED);
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException("Enter numbers in all active fields.");
        }
    }
}
