/*
 *  Copyright (c) 2009-2023 jMonkeyEngine
 *  All rights reserved.
 * 
 *  Redistribution and use in source and binary forms, with or without
 *  modification, are permitted provided that the following conditions are
 *  met:
 * 
 *  * Redistributions of source code must retain the above copyright
 *    notice, this list of conditions and the following disclaimer.
 * 
 *  * Redistributions in binary form must reproduce the above copyright
 *    notice, this list of conditions and the following disclaimer in the
 *    documentation and/or other materials provided with the distribution.
 * 
 *  * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *    may be used to endorse or promote products derived from this software
 *    without specific prior written permission.
 * 
 *  THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 *  "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 *  TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 *  PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 *  CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 *  EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 *  PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 *  PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 *  LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 *  NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 *  SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.gde.assetbrowser;

import com.jme3.gde.assetbrowser.icons.Icons;
import com.jme3.gde.assetbrowser.widgets.AssetPreviewWidget;
import com.jme3.gde.assetbrowser.widgets.MatDefPreview;
import com.jme3.gde.assetbrowser.widgets.MaterialPreview;
import com.jme3.gde.assetbrowser.widgets.ModelPreview;
import com.jme3.gde.assetbrowser.widgets.PreviewInteractionListener;
import com.jme3.gde.assetbrowser.widgets.SoundPreview;
import com.jme3.gde.assetbrowser.widgets.TexturePreview;
import com.jme3.gde.core.assets.BinaryModelDataObject;
import com.jme3.gde.core.assets.ProjectAssetManager;
import com.jme3.gde.core.util.ProjectSelection;
import com.jme3.gde.materials.JMEMaterialDataObject;
import com.jme3.gde.materials.multiview.MaterialOpenSupport;
import com.jme3.gde.scenecomposer.SceneComposerTopComponent;
import com.jme3.gde.textureeditor.ImageEditorTopComponent;
import com.jme3.gde.textureeditor.JmeTextureDataObject;
import com.jme3.gde.textureeditor.OpenTexture;
import com.jme3.scene.Spatial;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.util.List;
import javax.swing.JOptionPane;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.filesystems.FileChangeListener;
import org.openide.filesystems.FileEvent;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileRenameEvent;
import org.openide.loaders.DataObject;
import org.openide.loaders.DataObjectNotFoundException;
import org.openide.nodes.CookieSet;
import org.openide.nodes.Node;
import org.openide.util.Exceptions;

/**
 * Top component for AssetBrowser
 *
 * @author rickard
 */
public class AssetBrowser extends javax.swing.JPanel implements PreviewInteractionListener {

    private static final String MATERIALS = "Materials";
    private static final String MAT_DEFS = "MatDefs";
    private static final String MODELS = "Models";
    private static final String TEXTURES = "Textures";
    private static final String SOUNDS = "Sounds";
    private ProjectAssetManager assetManager;
    private PreviewHelper previewUtil;
    private String projectName;

    private int lastGridRows = 0;
    private String lastFilter = "";

    private int sizeX = Constants.sizeX;
    private int sizeY = Constants.sizeY;
    private int imageSize = Constants.imageSize;
    private int oldSliderValue = 2;

    private record Entry(String type, String path) {}
    private List<Entry> catalog = List.of();
    private javax.swing.SwingWorker<List<Entry>, Void> scan;
    private final javax.swing.Timer search = new javax.swing.Timer(160, event -> loadAssets(this.filterField.getText()));
    private final javax.swing.Timer rescan = new javax.swing.Timer(250, event -> indexProject());
    private FileObject watched;
    private final FileChangeListener changes = new org.openide.filesystems.FileChangeAdapter() {
        private void refresh() { java.awt.EventQueue.invokeLater(rescan::restart); }
        @Override public void fileFolderCreated(FileEvent event) { refresh(); }
        @Override public void fileDataCreated(FileEvent event) { refresh(); }
        @Override public void fileChanged(FileEvent event) { refresh(); }
        @Override public void fileDeleted(FileEvent event) { refresh(); }
        @Override public void fileRenamed(FileRenameEvent event) { refresh(); }
    };

    public AssetBrowser() {
        initComponents();
        setBorder(javax.swing.BorderFactory.createEmptyBorder(6, 8, 6, 8));
        projectLabel.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 6, 0));
        search.setRepeats(false);
        rescan.setRepeats(false);
        filterField.putClientProperty("JTextField.placeholderText", "Search assets   type:model   ext:glb");
        filterField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { search.restart(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { search.restart(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { search.restart(); }
        });
        clearFilterButton.addActionListener(event -> filterField.setText(""));
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(javax.swing.KeyStroke.getKeyStroke(
                KeyEvent.VK_F, java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), "findAsset");
        getActionMap().put("findAsset", new javax.swing.AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent event) {
                filterField.requestFocusInWindow();
                filterField.selectAll();
            }
        });
        jScrollPane1.getViewport().addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentResized(ComponentEvent event) {
                loadAssets(filterField.getText());
            }
        });
    }

    @Override public void removeNotify() {
        stopWatching();
        super.removeNotify();
    }

    @Override public void addNotify() {
        super.addNotify();
        if (assetManager != null && watched == null) {
            watchProject();
        }
    }

    private void stopWatching() {
        search.stop();
        rescan.stop();
        if (scan != null) {
            scan.cancel(false);
            scan = null;
        }
        if (watched != null) {
            watched.removeRecursiveListener(changes);
            watched = null;
        }
    }

    private void watchProject() {
        watched = assetManager.getAssetFolder();
        if (watched != null) {
            watched.addRecursiveListener(changes);
        }
        indexProject();
    }

    private void indexProject() {
        if (scan != null) {
            scan.cancel(false);
        }
        var manager = assetManager;
        scan = new javax.swing.SwingWorker<>() {
            private final java.util.ArrayList<Entry> entries = new java.util.ArrayList<>();

            private void include(String type, String[] paths) {
                for (String path : paths) {
                    entries.add(new Entry(type, path));
                }
            }

            @Override protected List<Entry> doInBackground() {
                include(TEXTURES, manager.getTextures());
                include(MATERIALS, manager.getMaterials());
                include(MODELS, manager.getModels());
                for (String suffix : List.of("glb", "gltf", "obj")) {
                    include(MODELS, manager.getAssetsWithSuffix(suffix, false));
                }
                include(SOUNDS, manager.getSounds());
                include(MAT_DEFS, manager.getMatDefs());
                return List.copyOf(entries);
            }

            @Override protected void done() {
                if (scan != this || isCancelled()) {
                    return;
                }
                try {
                    catalog = get();
                    lastGridRows = -1;
                    loadAssets(filterField.getText());
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (java.util.concurrent.ExecutionException ex) {
                    Exceptions.printStackTrace(ex.getCause());
                }
            }
        };
        scan.execute();
    }

    private void loadAssets(String filter) {
        if (assetManager == null) {
            return;
        }
        int rows = Math.max(1, jScrollPane1.getViewport().getExtentSize().height / sizeY);
        if (rows == lastGridRows && lastFilter.equals(filter)) {
            return;
        }
        var query = new AssetQuery(filter);
        var matches = catalog.stream().filter(entry -> query.matches(entry.type(), entry.path())).toList();
        int columns = AssetQuery.columns(matches.size(), rows);
        if (!lastFilter.equals(filter)) {
            jScrollPane1.getViewport().setViewPosition(new java.awt.Point());
        }
        lastGridRows = rows;
        lastFilter = filter;
        previewsPanel.removeAll();
        previewsPanel.setPreferredSize(new Dimension(columns * sizeX, rows * sizeY));
        previewsPanel.setLayout(new GridBagLayout());
        var constraints = new GridBagConstraints();
        constraints.fill = GridBagConstraints.BOTH;
        int index = 0;
        for (String type : List.of(TEXTURES, MATERIALS, MODELS, SOUNDS, MAT_DEFS)) {
            var items = matches.stream().filter(e -> e.type().equals(type)).map(Entry::path).sorted().toList();
            index = addAssets(items, type, constraints, columns, rows, index);
        }
        if (matches.isEmpty() && !filter.isBlank()) {
            previewsPanel.add(new javax.swing.JLabel("No matching assets"));
        }
        projectLabel.setText(projectName + "  (" + matches.size() + ")");
        previewsPanel.revalidate();
        previewsPanel.repaint();
    }

    /**
     * Add assets of a specific type to the grid
     *
     * @param items the assets to preview
     * @param type type of asset
     * @param constraints
     * @param columns columns in the grid
     * @param rows rows in the grid
     * @param startIndex last used index when adding previews
     * @return
     */
    private int addAssets(List<String> items, String type, GridBagConstraints constraints, int columns, int rows, int startIndex) {
        int index = startIndex;
        for (String item : items) {
            constraints.gridx = index % columns;
            constraints.gridy = index / columns;
            var fallback = previewUtil.getDefaultIcon(item, imageSize);
            AssetPreviewWidget preview = switch (type) {
                case TEXTURES -> new TexturePreview(this, fallback);
                case MATERIALS -> new MaterialPreview(this);
                case MODELS -> new ModelPreview(this);
                case SOUNDS -> new SoundPreview(this, previewUtil.getSoundPreview(item, imageSize));
                default -> new MatDefPreview(this, fallback);
            };
            if (preview instanceof ModelPreview || preview instanceof MaterialPreview || preview instanceof TexturePreview) {
                preview.setPreviewImage(fallback);
                preview.onFirstDisplay(() -> showPreview(preview));
            }
            preview.setMinimumSize(new Dimension(sizeX, sizeY));
            preview.setPreferredSize(new Dimension(sizeX, sizeY));
            if (assetManager.getAbsoluteAssetPath(item) != null) {
                preview.setEditable(true);
            }
            preview.setPreviewName(item);
            previewsPanel.add(preview, constraints);
            index++;
        }
        return index;
    }

    private void showPreview(AssetPreviewWidget widget) {
        if (widget.getParent() != previewsPanel) {
            return;
        }
        String asset = widget.getPreviewName();
        try {
            if (widget instanceof TexturePreview) {
                widget.setPreviewImage(previewUtil.getOrCreateTexturePreview(asset, imageSize));
            } else if (widget instanceof MaterialPreview) {
                widget.setPreviewImage(previewUtil.getOrCreateMaterialPreview(asset, widget, imageSize));
            } else if (widget instanceof ModelPreview) {
                widget.setPreviewImage(previewUtil.getOrCreateModelPreview(asset, widget, imageSize));
            }
        } catch (RuntimeException unavailable) {
            widget.setToolTipText(asset + " — " + unavailable.getMessage());
        }
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        projectLabel = new javax.swing.JLabel();
        jScrollPane1 = new javax.swing.JScrollPane();
        previewsPanel = new javax.swing.JPanel();
        jPanel2 = new javax.swing.JPanel();
        filterField = new javax.swing.JTextField();
        clearFilterButton = new javax.swing.JButton();
        filler1 = new javax.swing.Box.Filler(new java.awt.Dimension(0, 0), new java.awt.Dimension(0, 0), new java.awt.Dimension(32767, 0));
        sizeSlider = new javax.swing.JSlider();

        setAlignmentX(0.0F);
        setAlignmentY(0.0F);
        setPreferredSize(new java.awt.Dimension(2000, 2000));
        setLayout(new javax.swing.BoxLayout(this, javax.swing.BoxLayout.PAGE_AXIS));

        projectLabel.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        org.openide.awt.Mnemonics.setLocalizedText(projectLabel, org.openide.util.NbBundle.getMessage(AssetBrowser.class, "AssetBrowser.projectLabel.text")); // NOI18N
        projectLabel.setVerticalAlignment(javax.swing.SwingConstants.TOP);
        projectLabel.setAlignmentX(0.5F);
        projectLabel.setAlignmentY(0.0F);
        projectLabel.setHorizontalTextPosition(javax.swing.SwingConstants.LEADING);
        projectLabel.setMaximumSize(new java.awt.Dimension(32000, 32000));
        projectLabel.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                projectLabelMouseClicked(evt);
            }
        });
        add(projectLabel);

        jScrollPane1.setMinimumSize(new java.awt.Dimension(150, 150));
        jScrollPane1.setPreferredSize(new java.awt.Dimension(2000, 3000));

        previewsPanel.setPreferredSize(new java.awt.Dimension(200, 300));
        previewsPanel.setLayout(new java.awt.GridBagLayout());
        jScrollPane1.setViewportView(previewsPanel);

        add(jScrollPane1);

        jPanel2.setMaximumSize(new java.awt.Dimension(2147483647, 23));
        jPanel2.setMinimumSize(new java.awt.Dimension(104, 33));
        jPanel2.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEADING));

        filterField.setText(org.openide.util.NbBundle.getMessage(AssetBrowser.class, "AssetBrowser.filterField.text")); // NOI18N
        filterField.setToolTipText(org.openide.util.NbBundle.getMessage(AssetBrowser.class, "AssetBrowser.filterField.toolTipText")); // NOI18N
        filterField.setMinimumSize(new java.awt.Dimension(40, 23));
        filterField.setPreferredSize(new java.awt.Dimension(250, 23));
        filterField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent evt) {
                filterFieldFocusLost(evt);
            }
        });
        filterField.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                filterFieldMouseClicked(evt);
            }
        });
        filterField.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                filterFieldActionPerformed(evt);
            }
        });
        filterField.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                filterFieldKeyPressed(evt);
            }
        });
        jPanel2.add(filterField);

        clearFilterButton.setIcon(Icons.clearFilter);
        org.openide.awt.Mnemonics.setLocalizedText(clearFilterButton, org.openide.util.NbBundle.getMessage(AssetBrowser.class, "AssetBrowser.clearFilterButton.text")); // NOI18N
        clearFilterButton.setMaximumSize(new java.awt.Dimension(23, 23));
        clearFilterButton.setMinimumSize(new java.awt.Dimension(23, 23));
        clearFilterButton.setPreferredSize(new java.awt.Dimension(23, 23));
        clearFilterButton.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                clearFilterButtonMouseClicked(evt);
            }
        });
        jPanel2.add(clearFilterButton);
        jPanel2.add(filler1);

        sizeSlider.setMaximum(2);
        sizeSlider.setToolTipText(org.openide.util.NbBundle.getMessage(AssetBrowser.class, "AssetBrowser.sizeSlider.toolTipText")); // NOI18N
        sizeSlider.setName("sizeSlider"); // NOI18N
        sizeSlider.setPreferredSize(new java.awt.Dimension(100, 20));
        sizeSlider.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                sizeSliderStateChanged(evt);
            }
        });
        jPanel2.add(sizeSlider);

        add(jPanel2);
    }// </editor-fold>//GEN-END:initComponents

    /**
     * Select project to view
     *
     * @param evt
     */
    private void projectLabelMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_projectLabelMouseClicked
        var selected = ProjectSelection.getProjectAssetManager("Select project");
        if (selected == null) {
            return;
        }
        showProject(selected);
    }//GEN-LAST:event_projectLabelMouseClicked

    void showProject(ProjectAssetManager selected) {
        stopWatching();
        assetManager = selected;
        projectName = assetManager.getProject().getProjectDirectory().getName();
        projectLabel.setText(projectName);
        previewUtil = new PreviewHelper(assetManager);
        catalog = List.of();
        previewsPanel.removeAll();
        watchProject();
    }

    private void filterFieldFocusLost(java.awt.event.FocusEvent evt) {//GEN-FIRST:event_filterFieldFocusLost

    }//GEN-LAST:event_filterFieldFocusLost

    private void filterFieldKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_filterFieldKeyPressed
        if (evt.getKeyCode() == KeyEvent.VK_ESCAPE) {
            filterField.setText("");
        } else if (evt.getKeyCode() == KeyEvent.VK_TAB || evt.getKeyCode() == KeyEvent.VK_ENTER) {
            previewsPanel.requestFocusInWindow();
            loadAssets(filterField.getText());
        }
    }//GEN-LAST:event_filterFieldKeyPressed

    private void filterFieldMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_filterFieldMouseClicked
        //filterField.setSelectionStart(0);
        //filterField.setSelectionEnd(filterField.getSelectedText().length());
    }//GEN-LAST:event_filterFieldMouseClicked

    private void filterFieldActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_filterFieldActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_filterFieldActionPerformed

    /**
     * Change size of previews
     *
     * @param evt
     */
    private void sizeSliderStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_sizeSliderStateChanged
        final var value = sizeSlider.getValue();
        switch (value) {
            case 0:
                sizeX = (int) (Constants.sizeX * 0.5f);
                sizeY = (int) (Constants.sizeY * 0.5f);
                imageSize = (int) (Constants.imageSize * 0.5f);
                break;
            case 1:
                sizeX = (int) (Constants.sizeX * 0.75f);
                sizeY = (int) (Constants.sizeY * 0.75f);
                imageSize = (int) (Constants.imageSize * 0.75f);
                break;
            case 2:
                sizeX = Constants.sizeX;
                sizeY = Constants.sizeY;
                imageSize = Constants.imageSize;
                break;
        }
        if (value != oldSliderValue) {
            lastGridRows = -1;
            loadAssets(filterField.getText());
            oldSliderValue = value;
        }
    }//GEN-LAST:event_sizeSliderStateChanged

    private void clearFilterButtonMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_clearFilterButtonMouseClicked
        filterField.setText("");
        loadAssets("");
    }//GEN-LAST:event_clearFilterButtonMouseClicked


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton clearFilterButton;
    private javax.swing.Box.Filler filler1;
    private javax.swing.JTextField filterField;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JPanel previewsPanel;
    private javax.swing.JLabel projectLabel;
    private javax.swing.JSlider sizeSlider;
    // End of variables declaration//GEN-END:variables

    /**
     * Double click an asset to open it (if supported)
     */
    @Override
    public void openAsset(AssetPreviewWidget widget) {
        FileObject pf = assetManager.getAssetFileObject(widget.getPreviewName());
        if (widget instanceof MaterialPreview) {
            try {
                JMEMaterialDataObject matObject = (JMEMaterialDataObject) DataObject.find(pf);
                new MaterialOpenSupport(matObject.getPrimaryEntry()).open();
            } catch (IOException ex) {
                Exceptions.printStackTrace(ex);
            }
        } else if (widget instanceof TexturePreview) {
            try {
                JmeTextureDataObject textureObject = (JmeTextureDataObject) DataObject.find(pf);
                DataObject dobj = textureObject.getPrimaryEntry().getDataObject();
                FileObject file = dobj.getPrimaryFile();
                ImageEditorTopComponent display = new ImageEditorTopComponent(file);
            } catch (DataObjectNotFoundException ex) {
                Exceptions.printStackTrace(ex);
            }

        } else if (widget instanceof ModelPreview) {
            try {
                var data = DataObject.find(pf);
                if (!(data instanceof BinaryModelDataObject model)) {
                    var open = data.getLookup().lookup(org.openide.cookies.OpenCookie.class);
                    if (open != null) {
                        open.open();
                    }
                    return;
                }
                var manager = assetManager;
                Runnable call = () -> {
                    manager.deleteFromCache(new com.jme3.asset.ModelKey(widget.getPreviewName()));
                    final Spatial asset = model.loadAsset();
                    if (asset != null) {
                        java.awt.EventQueue.invokeLater(() -> {
                            SceneComposerTopComponent composer = SceneComposerTopComponent.findInstance();
                            composer.openScene(asset, model, manager);
                        });
                    } else {
                        NotifyDescriptor.Confirmation msg = new NotifyDescriptor.Confirmation(
                                "Error opening " + model.getPrimaryFile().getNameExt(),
                                NotifyDescriptor.OK_CANCEL_OPTION,
                                NotifyDescriptor.ERROR_MESSAGE);
                        DialogDisplayer.getDefault().notify(msg);
                    }

                };
                new Thread(call).start();
            } catch (DataObjectNotFoundException ex) {
                Exceptions.printStackTrace(ex);
            }
        } else {
            JOptionPane.showMessageDialog(null, "Not yet supported");
        }
    }

    @Override
    public void refreshPreview(AssetPreviewWidget widget) {
        previewUtil.invalidate(widget.getPreviewName());
        showPreview(widget);
    }

    /**
     * Delete the asset
     */
    @Override
    public void deleteAsset(AssetPreviewWidget widget) {
        if (!widget.isEditable()) {
            return;
        }
        int result = JOptionPane.showConfirmDialog(null, "Delete asset? " + widget.getAssetName());
        if (result == JOptionPane.OK_OPTION) {
            FileObject pf = assetManager.getAssetFileObject(widget.getPreviewName());
            try {
                pf.delete();
            } catch (IOException ex) {
                Exceptions.printStackTrace(ex);
            }
        }
    }

}
