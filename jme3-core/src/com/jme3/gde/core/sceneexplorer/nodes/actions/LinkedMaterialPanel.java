package com.jme3.gde.core.sceneexplorer.nodes.actions;

import com.jme3.material.MatParamOverride;
import com.jme3.math.ColorRGBA;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JColorChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

final class LinkedMaterialPanel extends JPanel {
    private final List<Row> rows = new ArrayList<>();
    private record Row(LinkedMaterial field, JCheckBox active, Supplier<Object> read) {}

    LinkedMaterialPanel(List<LinkedMaterial> fields) {
        super(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        add(new JLabel("Check to override on this instance. Uncheck to inherit."), BorderLayout.NORTH);
        var grid = new JPanel(new GridLayout(0, 2, 16, 5));
        add(grid);
        for (var field : fields) {
            var active = new JCheckBox(field.name(), field.overridden());
            grid.add(active);
            switch (field.type()) {
                case Vector4 -> {
                    var color = ((ColorRGBA) field.initial()).clone();
                    var button = new JButton();
                    showColor(button, color);
                    button.addActionListener(event -> {
                        var selected = JColorChooser.showDialog(this, field.name(), srgb(color));
                        if (selected != null) {
                            color.setAsSrgb(selected.getRed() / 255f, selected.getGreen() / 255f,
                                    selected.getBlue() / 255f, color.a);
                            showColor(button, color);
                        }
                    });
                    grid.add(button);
                    rows.add(new Row(field, active, () -> color));
                }
                case Float -> {
                    var number = new JTextField(field.initial().toString());
                    number.getAccessibleContext().setAccessibleName(field.name());
                    grid.add(number);
                    rows.add(new Row(field, active, () -> {
                        try {
                            return Float.valueOf(number.getText().trim());
                        } catch (NumberFormatException ex) {
                            throw new IllegalArgumentException("Enter a number for " + field.name() + ".");
                        }
                    }));
                }
                case Boolean -> {
                    var flag = new JCheckBox("Enabled", (Boolean) field.initial());
                    grid.add(flag);
                    rows.add(new Row(field, active, flag::isSelected));
                }
                default -> throw new IllegalArgumentException(field.name());
            }
            Component editor = grid.getComponent(grid.getComponentCount() - 1);
            editor.setEnabled(active.isSelected());
            active.addItemListener(event -> editor.setEnabled(active.isSelected()));
        }
        var clear = new JButton("Inherit all");
        clear.addActionListener(event -> rows.forEach(row -> row.active.setSelected(false)));
        add(clear, BorderLayout.SOUTH);
    }

    private static Color srgb(ColorRGBA color) {
        var display = color.getAsSrgb();
        display.clamp();
        return new Color(display.r, display.g, display.b);
    }

    private static void showColor(JButton button, ColorRGBA color) {
        Color display = srgb(color);
        button.setText(String.format("#%06X", display.getRGB() & 0xffffff));
        button.setIcon(new javax.swing.Icon() {
            @Override public int getIconWidth() { return 24; }
            @Override public int getIconHeight() { return 14; }
            @Override public void paintIcon(Component c, java.awt.Graphics g, int x, int y) {
                var previous = g.getColor();
                g.setColor(display);
                g.fillRect(x, y, getIconWidth(), getIconHeight());
                g.setColor(previous);
            }
        });
    }

    Map<String, MatParamOverride> changes() {
        var changes = new LinkedHashMap<String, MatParamOverride>();
        for (var row : rows) {
            boolean enabled = row.active.isSelected();
            row.field.collect(changes, enabled, enabled ? row.read.get() : null);
        }
        return changes;
    }
}
