package com.jme3.gde.terraineditor;

import java.awt.Component;
import javax.swing.DefaultCellEditor;
import javax.swing.ImageIcon;
import javax.swing.JComboBox;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;

/** Array slices are assigned independently of the layer's alpha-map slot. */
final class TerrainArrayColumns {
    private TerrainArrayColumns() {}

    static void install(JTable table, TerrainArrays.Snapshot snapshot) {
        table.setRowHeight(58);
        column(table, 1, snapshot.albedos(), false);
        column(table, 2, snapshot.normals(), true);
        column(table, 6, snapshot.packed(), true);
        table.getColumnModel().getColumn(4).setPreferredWidth(90);
        table.getColumnModel().getColumn(7).setPreferredWidth(82);
    }

    private static void column(JTable table, int index, int count, boolean optional) {
        var column = table.getColumnModel().getColumn(index);
        var choices = new JComboBox<TerrainArrays.Slice>();
        if (optional) {
            choices.addItem(new TerrainArrays.Slice(-1, null));
        }
        for (int i = 0; i < count; i++) {
            choices.addItem(new TerrainArrays.Slice(i, null));
        }
        column.setCellEditor(new DefaultCellEditor(choices) {
            @Override public Component getTableCellEditorComponent(JTable grid, Object value,
                    boolean selected, int row, int col) {
                var current = (TerrainArrays.Slice) value;
                int item = current.index() + (optional ? 1 : 0);
                return super.getTableCellEditorComponent(grid,
                        item >= 0 && item < choices.getItemCount() ? choices.getItemAt(item) : null, selected, row, col);
            }
        });
        column.setCellRenderer(new DefaultTableCellRenderer() {
            @Override protected void setValue(Object value) {
                var slice = (TerrainArrays.Slice) value;
                boolean missing = slice.index() >= count || slice.index() < (optional ? -1 : 0);
                setText(missing ? "Missing " + slice.index() : slice.toString());
                setIcon(slice.thumbnail() == null ? null : new ImageIcon(slice.thumbnail()));
                setToolTipText("Array slices available: " + count);
            }
        });
    }
}
