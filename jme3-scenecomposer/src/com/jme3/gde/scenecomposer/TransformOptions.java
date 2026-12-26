package com.jme3.gde.scenecomposer;

import com.jme3.gde.scenecomposer.tools.SelectionTransform.Pivot;
import java.util.function.Supplier;
import javax.swing.ButtonGroup;
import javax.swing.JMenu;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;

/** Per-editor choices shared by the transform tools and their keyboard shortcuts. */
final class TransformOptions extends JPopupMenu {
    private final Supplier<SceneComposerToolController> controller;
    private Pivot pivot = Pivot.CENTER;
    private int grid = 100;
    private int angle = 15;
    private int scale = 10;

    TransformOptions(Supplier<SceneComposerToolController> controller) {
        this.controller = controller;
        var origins = new JMenu("Pivot");
        var group = new ButtonGroup();
        for (var value : Pivot.values()) {
            var item = new JRadioButtonMenuItem(value.toString(), value == pivot);
            item.addActionListener(event -> {
                pivot = value;
                apply();
            });
            group.add(item);
            origins.add(item);
        }
        add(origins);
        addSeparator();
        choices("Grid spacing", new int[]{10, 25, 50, 100, 200, 500}, grid, "", n -> grid = n);
        choices("Rotation step", new int[]{1, 5, 10, 15, 30, 45, 90}, angle, "°", n -> angle = n);
        choices("Scale step", new int[]{1, 5, 10, 25, 50, 100}, scale, "%", n -> scale = n);
    }

    private void choices(String name, int[] values, int initial, String unit, java.util.function.IntConsumer update) {
        var menu = new JMenu(name);
        var group = new ButtonGroup();
        for (int value : values) {
            String label = unit.isEmpty() ? Float.toString(value / 100f) : value + unit;
            var item = new JRadioButtonMenuItem(label, value == initial);
            item.addActionListener(event -> {
                update.accept(value);
                apply();
            });
            group.add(item);
            menu.add(item);
        }
        add(menu);
    }

    void apply() {
        var active = controller.get();
        if (active != null) {
            active.setTransformOptions(pivot, grid / 100f, angle, scale / 100f);
        }
    }
}
