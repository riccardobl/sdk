/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */

 /*
 * SelectionPanel.java
 *
 * Created on 14.06.2010, 16:52:22
 */
package com.jme3.gde.materials.multiview.widgets;

import com.jme3.asset.AssetNotFoundException;
import com.jme3.gde.core.assets.ProjectAssetManager;
import com.jme3.gde.core.properties.TexturePropertyEditor;
import com.jme3.gde.core.properties.preview.TexturePreview;
import com.jme3.gde.materials.dnd.TextureDropTargetListener;
import com.jme3.gde.materials.dnd.TextureDropTargetListener.TextureDropTarget;
import com.jme3.gde.materials.multiview.MaterialEditorTopComponent;
import com.jme3.gde.materials.multiview.widgets.icons.Icons;
import java.awt.Component;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import javax.swing.*;
import com.jme3.texture.Texture;
import java.awt.dnd.DropTarget;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The TexturePanel is a row in the material editor representing a special
 * texture
 *
 * @author normenhansen
 */
public class TexturePanel extends MaterialPropertyWidget implements TextureDropTarget{

    private final String REPEAT = "Repeat";
    private final String FLIP = "Flip";
    private final String EMPTY = "";
    
    private TexturePropertyEditor editor;
    private ProjectAssetManager manager;
    private boolean flip = false;
    private boolean repeat = false;
    protected String textureName = null; // always enclosed with ""
    protected String extraProperties = ""; // in case the source file has extra properties on texture
    private TexturePreview texPreview;
    private final ScheduledThreadPoolExecutor exec = new ScheduledThreadPoolExecutor(1);

    /**
     * Used by tests
     */
    protected TexturePanel() {
        initComponents();
    }
    
    /**
     * Creates new form SelectionPanel
     */
    public TexturePanel(ProjectAssetManager manager) {
        this.manager = manager;
        editor = new TexturePropertyEditor(manager);
        initComponents();
        
        setDropTarget(new DropTarget(this, new TextureDropTargetListener(this)));
        removeAll();
        setLayout(new BorderLayout(8, 0));
        setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
        setPreferredSize(new java.awt.Dimension(390, 42));
        add(jLabel1, BorderLayout.WEST);
        texturePreview.setHorizontalAlignment(SwingConstants.LEADING);
        texturePreview.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));

        add(texturePreview, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.TRAILING, 5, 3));
        jCheckBox1.setText("Flip");
        jCheckBox2.setText("Repeat");
        actions.add(jCheckBox1);
        actions.add(jCheckBox2);
        JButton sampler = new JButton(com.jme3.gde.core.icons.IconList.filter);
        sampler.setMargin(new java.awt.Insets(2, 4, 2, 4));
        sampler.setToolTipText("Set minification and magnification filters");
        sampler.addActionListener(event -> editSampler());
        actions.add(sampler);
        jButton2.setToolTipText("Remove texture");
        actions.add(jButton2);
        add(actions, BorderLayout.EAST);
    }
    
    private void editSampler() {
        var min = new JComboBox<String>();
        var mag = new JComboBox<String>();
        min.addItem("Default");
        mag.addItem("Default");
        for (var filter : Texture.MinFilter.values()) {
            min.addItem(filter.name());
        }
        for (var filter : Texture.MagFilter.values()) {
            mag.addItem(filter.name());
        }
        List<String> options = new ArrayList<>();
        for (String token : extraProperties.split("\\s+")) {
            if (token.startsWith("Min")) {
                min.setSelectedItem(token.substring(3));
            } else if (token.startsWith("Mag")) {
                mag.setSelectedItem(token.substring(3));
            } else if (!token.isBlank()) {
                options.add(token);
            }
        }
        Object[] fields = {"Minification", min, "Magnification", mag};
        if (JOptionPane.showConfirmDialog(this, fields, property.getName(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            if (min.getSelectedIndex() > 0) {
                options.add("Min" + min.getSelectedItem());
            }
            if (mag.getSelectedIndex() > 0) {
                options.add("Mag" + mag.getSelectedItem());
            }
            extraProperties = String.join(" ", options);
            updateFlipRepeat();
            fireChanged();
        }
    }

    private void displayPreview() {
        String path = textureName == null ? "" : extractTextureName(textureName);
        texturePreview.setToolTipText(path.isEmpty() ? "Choose texture…" : path);
        texturePreview.setBorder(BorderFactory.createLineBorder(javax.swing.UIManager.getColor("Separator.foreground")));
        texturePreview.setPreferredSize(new java.awt.Dimension(48, 32));
        jButton2.setEnabled(!path.isEmpty());
        if (manager != null && !exec.isShutdown() && textureName != null && !textureName.equals("\"\"")) {
            exec.execute(() -> {
                try {
                    if (texPreview == null) {
                        texPreview = new TexturePreview(manager);
                    }
                    texPreview.requestPreview(extractTextureName(textureName), "", 80, 25, texturePreview, null);
                } catch (AssetNotFoundException a) {
                    Logger.getLogger(MaterialEditorTopComponent.class.getName()).log(Level.WARNING, "Could not load texture {0}", textureName);
                }
            });
        }
    }

    // visible for tests
    protected String extractTextureName(final String property) {
        int start = property.indexOf('"');
        int end = property.lastIndexOf('"');
        if (start >= 0 && end > start) {
            return property.substring(start + 1, end);
        }
        return property.strip().replaceFirst("^(?:(?:Flip|Repeat|Wrap\\w+|Min\\w+|Mag\\w+)\\s+)+", "");
    }

    // visible for tests
    protected void updateFlipRepeat() {
        if (textureName == null || textureName.equals("\"\"")) {
            property.setValue("");
            return;
        }
        final List<String> segments = new ArrayList<>();
        if (flip) {
            segments.add(FLIP);
        }
        if (repeat) {
            segments.add(REPEAT);
        }
        if (!extraProperties.isBlank()) {
            segments.add(extraProperties);
        }
        segments.add(textureName);
        property.setValue(String.join(" ", segments).trim());
        texturePreview.setToolTipText(property.getValue());
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jLabel1 = new javax.swing.JLabel();
        jPanel1 = new javax.swing.JPanel();
        jCheckBox1 = new javax.swing.JCheckBox();
        jCheckBox2 = new javax.swing.JCheckBox();
        jButton2 = new javax.swing.JButton();
        jSeparator1 = new javax.swing.JSeparator();
        texturePreview = new javax.swing.JLabel();

        setMaximumSize(new java.awt.Dimension(32767, 45));
        setMinimumSize(new java.awt.Dimension(80, 0));
        setPreferredSize(new java.awt.Dimension(467, 45));

        jLabel1.setText(org.openide.util.NbBundle.getMessage(TexturePanel.class, "TexturePanel.jLabel1.text")); // NOI18N
        jLabel1.setMinimumSize(new java.awt.Dimension(20, 14));
        jLabel1.setPreferredSize(new java.awt.Dimension(100, 16));

        jPanel1.setPreferredSize(new java.awt.Dimension(10, 0));

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 4, Short.MAX_VALUE)
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 0, Short.MAX_VALUE)
        );

        jCheckBox1.setFont(new java.awt.Font("Lucida Grande", 0, 10)); // NOI18N
        jCheckBox1.setText(org.openide.util.NbBundle.getMessage(TexturePanel.class, "TexturePanel.jCheckBox1.text")); // NOI18N
        jCheckBox1.setFocusable(false);
        jCheckBox1.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jCheckBox1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jCheckBox1ActionPerformed(evt);
            }
        });

        jCheckBox2.setFont(new java.awt.Font("Lucida Grande", 0, 10)); // NOI18N
        jCheckBox2.setText(org.openide.util.NbBundle.getMessage(TexturePanel.class, "TexturePanel.jCheckBox2.text")); // NOI18N
        jCheckBox2.setFocusable(false);
        jCheckBox2.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jCheckBox2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jCheckBox2ActionPerformed(evt);
            }
        });

        jButton2.setIcon(Icons.textureRemove);
        jButton2.setText(org.openide.util.NbBundle.getMessage(TexturePanel.class, "TexturePanel.jButton2.text")); // NOI18N
        jButton2.setToolTipText(org.openide.util.NbBundle.getMessage(TexturePanel.class, "TexturePanel.jButton2.toolTipText")); // NOI18N
        jButton2.setBorder(null);
        jButton2.setFocusable(false);
        jButton2.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        jButton2.setMargin(new java.awt.Insets(0, 0, 0, 0));
        jButton2.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jButton2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton2ActionPerformed(evt);
            }
        });

        texturePreview.setText(org.openide.util.NbBundle.getMessage(TexturePanel.class, "TexturePanel.texturePreview.text")); // NOI18N
        texturePreview.setToolTipText(org.openide.util.NbBundle.getMessage(TexturePanel.class, "TexturePanel.texturePreview.toolTipText")); // NOI18N
        texturePreview.setVerticalAlignment(javax.swing.SwingConstants.TOP);
        texturePreview.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(153, 153, 153)));
        texturePreview.setFocusable(false);
        texturePreview.setIconTextGap(0);
        texturePreview.setMaximumSize(new java.awt.Dimension(75, 25));
        texturePreview.setMinimumSize(new java.awt.Dimension(75, 25));
        texturePreview.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                texturePreviewMouseClicked(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(jSeparator1, javax.swing.GroupLayout.DEFAULT_SIZE, 455, Short.MAX_VALUE)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(jLabel1, javax.swing.GroupLayout.DEFAULT_SIZE, 236, Short.MAX_VALUE)
                        .addGap(55, 55, 55)
                        .addComponent(texturePreview, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jCheckBox2)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jCheckBox1)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jButton2, javax.swing.GroupLayout.PREFERRED_SIZE, 24, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap())
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(layout.createSequentialGroup()
                    .addGap(0, 232, Short.MAX_VALUE)
                    .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 4, Short.MAX_VALUE)
                    .addGap(0, 231, Short.MAX_VALUE)))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jButton2, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jCheckBox2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jCheckBox1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(texturePreview, javax.swing.GroupLayout.PREFERRED_SIZE, 33, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(layout.createSequentialGroup()
                    .addGap(0, 34, Short.MAX_VALUE)
                    .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGap(0, 19, Short.MAX_VALUE)))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void jButton2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton2ActionPerformed
        textureName = "\"\"";
        texturePreview.setIcon(null);
        texturePreview.setToolTipText("");
        displayPreview();
        property.setValue("");
        fireChanged();
    }//GEN-LAST:event_jButton2ActionPerformed

    private void jCheckBox1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jCheckBox1ActionPerformed
        if (property == null) {
            return;
        }
        flip = jCheckBox1.isSelected();
        updateFlipRepeat();
        fireChanged();
    }//GEN-LAST:event_jCheckBox1ActionPerformed

    private void jCheckBox2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jCheckBox2ActionPerformed
        if (property == null) {
            return;
        }
        repeat = jCheckBox2.isSelected();
        updateFlipRepeat();
        fireChanged();
    }//GEN-LAST:event_jCheckBox2ActionPerformed

    private void texturePreviewMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_texturePreviewMouseClicked
        // Set the current texture on the editor so the dialog initializes correctly
        String originalAssetKey = null;
        if (textureName != null && !textureName.equals("\"\"")) {
            originalAssetKey = extractTextureName(textureName);
            editor.setAsText(originalAssetKey);
        } else {
            editor.setAsText(null);
        }
        
        Component view = editor.getCustomEditor();
        view.setVisible(true);
        
        applyTextureChoice(originalAssetKey, editor.getAsText());
    }//GEN-LAST:event_texturePreviewMouseClicked

    void applyTextureChoice(String originalAssetKey, String newAssetKey) {
        if (java.util.Objects.equals(newAssetKey, originalAssetKey)) {
            return;
        }
        texturePreview.setIcon(null);
        if (newAssetKey == null) {
            property.setValue(EMPTY);
            textureName = "\"\"";
        } else {
            textureName = "\"" + newAssetKey + "\"";
            updateFlipRepeat();
        }
        displayPreview();
        fireChanged();
    }

    @Override
    protected void readProperty() {
        if (!java.awt.EventQueue.isDispatchThread()) {
            java.awt.EventQueue.invokeLater(this::readProperty);
            return;
        }
        String prop = java.util.Objects.toString(property.getValue(), "").strip();
        String file = extractTextureName(prop);
        textureName = "\"" + file + "\"";
        String options = prop.contains(textureName) ? prop.replace(textureName, "")
                : prop.substring(0, prop.length() - file.length());
        List<String> tokens = new ArrayList<>(List.of(options.strip().split("\\s+")));
        flip = tokens.remove(FLIP);
        repeat = tokens.remove(REPEAT);
        extraProperties = String.join(" ", tokens).strip();
        jLabel1.setText(property.getName());
        jLabel1.setToolTipText(property.getName());
        displayPreview();
        jCheckBox1.setSelected(flip);
        jCheckBox2.setSelected(repeat);
    }

    @Override
    public void cleanUp() {
        if (texPreview != null) {
            texPreview.cleanUp();
        }
        exec.shutdownNow();
    }
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton jButton2;
    private javax.swing.JCheckBox jCheckBox1;
    private javax.swing.JCheckBox jCheckBox2;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JLabel texturePreview;
    // End of variables declaration//GEN-END:variables

    @Override
    public void setTexture(String name) {
        property.setValue("");
        java.awt.EventQueue.invokeLater(() -> {
            if(name.startsWith("\"")){
                textureName = name;
            } else {
                textureName = "\"" + name + "\"";
            }
            property.setValue(textureName);
            
            updateFlipRepeat();
            displayPreview();
            java.awt.EventQueue.invokeLater(() -> {
                fireChanged();
            });
        });
        
    }
    
    // visible for tests
    protected boolean isFlip() {
        return flip;
    }
    
    // visible for tests
    protected boolean isRepeat() {
        return repeat;
    }
}
