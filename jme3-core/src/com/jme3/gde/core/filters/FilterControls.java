package com.jme3.gde.core.filters;

import com.jme3.gde.core.scene.SceneApplication;
import java.awt.BorderLayout;
import java.awt.EventQueue;
import java.awt.GridLayout;
import java.beans.PropertyChangeListener;
import java.lang.reflect.InvocationTargetException;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.*;
import org.openide.nodes.Node;
import org.openide.util.Exceptions;

/** A compact inspector backed by the same scene properties as the property sheet. */
final class FilterControls extends JPanel {
    private final Map<Node.Property<?>, JSpinner> inputs = new LinkedHashMap<>();
    private final PropertyChangeListener changes = event -> EventQueue.invokeLater(this::refresh);
    private AbstractFilterNode selected;
    private boolean syncing;
    private JSpinner shadowDistance;
    private JSpinner shadowFade;
    private JLabel fadeLabel;

    FilterControls() {
        super(new GridLayout(0, 1, 0, 4));
        setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));
    }

    void select(AbstractFilterNode node) {
        if (selected != null) {
            selected.removePropertyChangeListener(changes);
        }
        selected = node;
        inputs.clear();
        shadowDistance = shadowFade = null;
        fadeLabel = null;
        removeAll();
        if (node != null) {
            node.addPropertyChangeListener(changes);
            add(new JLabel(node.getDisplayName()));
            for (var group : node.getPropertySets()) {
                for (Node.Property<?> property : group.getProperties()) {
                    Class<?> type = property.getValueType();
                    if (property.canWrite() && property.canRead()
                            && (type == float.class || type == int.class)) {
                        addInput(property);
                    }
                }
            }
            // SceneExplorerProperty caches its value on the render thread.
            SceneApplication.getApplication().enqueue(() -> {
                node.syncSceneData(0);
                EventQueue.invokeLater(this::refresh);
            });
        }
        revalidate();
        repaint();
    }

    private void addInput(Node.Property<?> property) {
        boolean integer = property.getValueType() == int.class;
        JSpinner input = new JSpinner(integer
                ? new SpinnerNumberModel(0, Integer.MIN_VALUE, Integer.MAX_VALUE, 1)
                : new SpinnerNumberModel(0f, null, null, 0.05f));
        input.setEnabled(false);
        if (!integer) {
            input.setEditor(new JSpinner.NumberEditor(input, "0.######"));
        }
        input.addChangeListener(event -> {
            if (!syncing && input.isEnabled()) {
                write(property, (Number) input.getValue());
            }
        });
        String name = property.getDisplayName();
        JLabel label = new JLabel(name);
        label.setLabelFor(input);
        if (Boolean.TRUE.equals(property.getValue("shadowDistance"))) {
            shadowDistance = input;
        } else if (Boolean.TRUE.equals(property.getValue("shadowFade"))) {
            shadowFade = input;
            fadeLabel = label;
            label.setToolTipText(property.getShortDescription());
            input.setToolTipText(property.getShortDescription());
        }
        input.getAccessibleContext().setAccessibleName(name);
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.add(label, BorderLayout.CENTER);
        row.add(input, BorderLayout.EAST);
        inputs.put(property, input);
        add(row);
    }

    @SuppressWarnings("unchecked")
    private void write(Node.Property<?> property, Number number) {
        try {
            if (!Float.isFinite(number.floatValue())) {
                refresh();
                return;
            }
            if (property.getName().replace(" ", "").equalsIgnoreCase("DownSamplingFactor")
                    && number.floatValue() < 1f) {
                refresh();
                return;
            }
            if (property.getValueType() == int.class) {
                ((Node.Property<Integer>) property).setValue(number.intValue());
            } else {
                float value = number.floatValue();
                ((Node.Property<Float>) property).setValue(value);
            }
        } catch (IllegalAccessException | InvocationTargetException | IllegalArgumentException ex) {
            Exceptions.printStackTrace(ex);
            refresh();
        }
    }

    private void refresh() {
        syncing = true;
        try {
            for (var entry : inputs.entrySet()) {
                Object value = entry.getKey().getValue();
                if (value instanceof Number) {
                    entry.getValue().setValue(value);
                    entry.getValue().setEnabled(true);
                }
            }
            if (shadowFade != null && shadowDistance != null) {
                boolean ready = shadowDistance.isEnabled()
                        && ((Number) shadowDistance.getValue()).floatValue() > 0;
                shadowFade.setEnabled(ready);
                fadeLabel.setText(ready ? shadowFade.getAccessibleContext().getAccessibleName()
                        : "Fade needs Shadow Z Extend > 0");
            }
        } catch (IllegalAccessException | InvocationTargetException ex) {
            Exceptions.printStackTrace(ex);
        } finally {
            syncing = false;
        }
    }
}
