package com.jme3.gde.materials.multiview.widgets;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.StringJoiner;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

/** Edit vector components as one value. Blank fields never publish a partial vector. */
final class VectorPanel extends MaterialPropertyWidget {
    private final JLabel label = new JLabel();
    private final JTextField[] fields;

    VectorPanel(int dimensions) {
        setLayout(new BorderLayout(6, 0));
        add(label, BorderLayout.WEST);
        fields = new JTextField[dimensions];
        JPanel values = new JPanel(new GridLayout(1, dimensions, 3, 0));
        for (int i = 0; i < dimensions; i++) {
            JTextField field = new JTextField(3);
            fields[i] = field;
            values.add(field);
            field.addActionListener(event -> commit());
            field.addFocusListener(new FocusAdapter() {
                @Override public void focusLost(FocusEvent event) {
                    if (!event.isTemporary()) {
                        commit();
                    }
                }
            });
        }
        label.setLabelFor(fields[0]);
        add(values, BorderLayout.CENTER);
    }

    @Override protected void readProperty() {
        label.setText(property.getName());
        label.setToolTipText(property.getName());
        String[] parts = property.getValue().strip().split("\\s+");
        for (int i = 0; i < fields.length; i++) {
            String name = property.getName() + " " + "XYZW".charAt(i);
            fields[i].setToolTipText(name);
            fields[i].getAccessibleContext().setAccessibleName(name);
            fields[i].setText(i < parts.length ? parts[i] : "");
        }
    }

    private void commit() {
        StringJoiner vector = new StringJoiner(" ");
        boolean valid = true;
        boolean empty = true;
        for (JTextField field : fields) {
            String text = field.getText().strip();
            empty &= text.isEmpty();
            boolean finite;
            try {
                finite = Float.isFinite(Float.parseFloat(text));
            } catch (NumberFormatException ex) {
                finite = false;
            }
            field.putClientProperty("JComponent.outline", finite || text.isEmpty() ? null : "error");
            valid &= finite;
            vector.add(text);
        }
        if (!empty && !valid) {
            return;
        }
        String value = empty ? "" : vector.toString();
        if (!value.equals(property.getValue())) {
            property.setValue(value);
            fireChanged();
        }
    }
}
