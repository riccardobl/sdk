/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package com.jme3.gde.materials.multiview;

import com.jme3.asset.MaterialKey;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import javax.swing.*;
import javax.swing.undo.AbstractUndoableEdit;
import org.openide.awt.UndoRedo;
import org.openide.util.RequestProcessor;
import com.jme3.gde.core.assets.AssetDataObject;
import com.jme3.gde.core.assets.ProjectAssetManager;
import com.jme3.gde.core.sceneexplorer.SceneExplorerTopComponent;
import com.jme3.gde.materials.EditableMaterialFile;
import com.jme3.gde.materials.MaterialProperty;
import com.jme3.gde.core.sceneexplorer.MaterialChangeListener;
import com.jme3.gde.core.sceneexplorer.MaterialChangeProvider;
import com.jme3.gde.materials.multiview.widgets.MaterialPropertyWidget;
import com.jme3.gde.materials.multiview.widgets.MaterialWidgetListener;
import com.jme3.gde.materials.multiview.widgets.WidgetFactory;
import com.jme3.material.Material;
import java.awt.Component;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import org.openide.loaders.DataObjectNotFoundException;
import org.openide.util.Exceptions;
import org.openide.util.NbBundle;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.cookies.SaveCookie;
import org.openide.filesystems.FileUtil;
import org.openide.filesystems.FileChangeAdapter;
import org.openide.filesystems.FileEvent;
import org.openide.filesystems.FileObject;
import org.openide.loaders.DataObject;
import org.openide.nodes.Node;
import org.openide.util.HelpCtx;
import org.openide.windows.CloneableTopComponent;

/**
 * Top component for Material Editor
 */
@ConvertAsProperties(dtd = "-//com.jme3.gde.materials.multiview//MaterialEditor//EN",
autostore = false)
@SuppressWarnings({"unchecked", "rawtypes"})
public final class MaterialEditorTopComponent extends CloneableTopComponent implements MaterialWidgetListener, MaterialChangeProvider {

    private static MaterialEditorTopComponent instance;
    private static final String PREFERRED_ID = "MaterialEditorTopComponent";
    private DataObject dataObject;
    private EditableMaterialFile materialFile;
    private String materialFileName;
    private String relativeMaterialFileName;
    private ProjectAssetManager manager;
    private final SaveCookie saveCookie = new SaveCookieImpl();
    private boolean saveImmediate = true;
    private final UndoRedo.Manager history = new UndoRedo.Manager();
    private final JTextField search = new JTextField(16);
    private final JLabel status = new JLabel();
    private final List<Component> options = new ArrayList<>();
    private static final RequestProcessor LOADER = new RequestProcessor("Material preview", 2);
    private final Timer debounce = new Timer(150, event -> preview());
    private String previousText;
    private String savedText;
    private Material savedMaterial;
    private Material currentPreview;
    private String previewText;
    private boolean internalEdit;
    private boolean sourceChanged;
    private long revision;
    private RequestProcessor.Task pending;
    private boolean closed;
    private FileObject definition;
    private final FileChangeAdapter definitionChanges = new FileChangeAdapter() {
        @Override public void fileChanged(FileEvent event) {
            EventQueue.invokeLater(() -> {
                if (closed || !event.getFile().equals(definition)) {
                    return;
                }
                manager.deleteFromCache(new com.jme3.asset.AssetKey<>(materialFile.getMatDefName()));
                sourceChanged = true;
                schedulePreview();
            });
        }
    };
    private final List<MaterialChangeListener> materialListeners = new ArrayList<>();

    public MaterialEditorTopComponent() {
        initComponents();
        layoutEditor();
        debounce.setRepeats(false);
    }

    public MaterialEditorTopComponent(DataObject dataObject) {
        this();
        this.dataObject = dataObject;
        materialFileName = dataObject.getPrimaryFile().getPath();
        initWindow();

    }

    private void initWindow() {
        setName(NbBundle.getMessage(MaterialEditorTopComponent.class, "CTL_MaterialEditorTopComponent"));
        setToolTipText(NbBundle.getMessage(MaterialEditorTopComponent.class, "HINT_MaterialEditorTopComponent"));
        setActivatedNodes(new Node[]{dataObject.getNodeDelegate()});
        ((AssetDataObject) dataObject).setSaveCookie(saveCookie);
        manager = dataObject.getLookup().lookup(ProjectAssetManager.class);
        materialFile = new EditableMaterialFile(dataObject.getPrimaryFile(), dataObject.getLookup().lookup(ProjectAssetManager.class));
        materialFile.read();
        watchDefinition();
        setMatDefList(manager.getMatDefs(), materialFile.getMatDefName());
        try {
            jTextArea1.setText(dataObject.getPrimaryFile().asText());
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }
        previousText = savedText = jTextArea1.getText();
        jTextArea1.getDocument().addDocumentListener(new TextChange(() -> {
            if (!internalEdit) {
                sourceChanged = true;
                schedulePreview();
            }
        }));

        updateProperties();


        relativeMaterialFileName = manager.getRelativeAssetPath(materialFileName);
        schedulePreview();
        
        jTextField1.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                updateName();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                updateName();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                updateName();
            }

            private void updateName() {
                if (materialFile != null) {
                    if (sourceChanged) {
                        return;
                    }
                    String text = jTextArea1.getText();
                    var header = java.util.regex.Pattern.compile("(?m)^(\\h*Material\\h+)[^:\\r\\n]*:").matcher(text);
                    if (header.find()) {
                        String name = jTextField1.getText();
                        materialFile.setName(name);
                        replaceText(text.substring(0, header.end(1)) + name + " :" + text.substring(header.end()));
                    }
                }
            }

        });
    }

    /** This method is called from within the constructor to
     * initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is
     * always regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jPanel2 = new javax.swing.JPanel();
        jTabbedPane1 = new javax.swing.JTabbedPane();
        jScrollPane4 = new javax.swing.JScrollPane();
        editorPanel = new javax.swing.JPanel();
        texturesAndColorsPane = new javax.swing.JTabbedPane();
        jScrollPane3 = new javax.swing.JScrollPane();
        texturePanel = new javax.swing.JPanel();
        optionsPane = new javax.swing.JTabbedPane();
        jScrollPane2 = new javax.swing.JScrollPane();
        optionsPanel = new javax.swing.JPanel();
        jToolBar2 = new javax.swing.JToolBar();
        jPanel3 = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
        jComboBox1 = new javax.swing.JComboBox();
        jToolBar3 = new javax.swing.JToolBar();
        jPanel1 = new javax.swing.JPanel();
        jLabel3 = new javax.swing.JLabel();
        jTextField1 = new javax.swing.JTextField();
        jCheckBox1 = new javax.swing.JCheckBox();
        animationCheckBox = new javax.swing.JCheckBox();
        materialPreviewWidget1 = new com.jme3.gde.materials.multiview.widgets.MaterialPreviewWidget();
        additionalRenderStatePane = new javax.swing.JTabbedPane();
        jScrollPane10 = new javax.swing.JScrollPane();
        statesPanel = new javax.swing.JPanel();
        jScrollPane1 = new javax.swing.JScrollPane();
        jTextArea1 = new javax.swing.JTextArea();

        javax.swing.GroupLayout jPanel2Layout = new javax.swing.GroupLayout(jPanel2);
        jPanel2.setLayout(jPanel2Layout);
        jPanel2Layout.setHorizontalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 100, Short.MAX_VALUE)
        );
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 100, Short.MAX_VALUE)
        );

        jTabbedPane1.setTabLayoutPolicy(javax.swing.JTabbedPane.SCROLL_TAB_LAYOUT);
        jTabbedPane1.setMinimumSize(new java.awt.Dimension(0, 0));
        jTabbedPane1.setPreferredSize(new java.awt.Dimension(0, 0));

        jScrollPane4.setPreferredSize(new java.awt.Dimension(0, 0));

        texturesAndColorsPane.setTabLayoutPolicy(javax.swing.JTabbedPane.SCROLL_TAB_LAYOUT);
        texturesAndColorsPane.setMinimumSize(new java.awt.Dimension(150, 31));
        texturesAndColorsPane.setPreferredSize(new java.awt.Dimension(480, 355));

        jScrollPane3.setBorder(null);
        jScrollPane3.setMinimumSize(new java.awt.Dimension(0, 0));

        texturePanel.setLayout(new javax.swing.BoxLayout(texturePanel, javax.swing.BoxLayout.PAGE_AXIS));
        jScrollPane3.setViewportView(texturePanel);

        texturesAndColorsPane.addTab(org.openide.util.NbBundle.getMessage(MaterialEditorTopComponent.class, "MaterialEditorTopComponent.jScrollPane3.TabConstraints.tabTitle"), jScrollPane3); // NOI18N

        optionsPane.setTabLayoutPolicy(javax.swing.JTabbedPane.SCROLL_TAB_LAYOUT);
        optionsPane.setMinimumSize(new java.awt.Dimension(200, 355));
        optionsPane.setPreferredSize(new java.awt.Dimension(500, 355));

        jScrollPane2.setBorder(null);
        jScrollPane2.setMinimumSize(new java.awt.Dimension(220, 0));

        optionsPanel.setLayout(new java.awt.GridLayout(0, 2));
        jScrollPane2.setViewportView(optionsPanel);

        optionsPane.addTab(org.openide.util.NbBundle.getMessage(MaterialEditorTopComponent.class, "MaterialEditorTopComponent.jScrollPane2.TabConstraints.tabTitle_1"), jScrollPane2); // NOI18N

        jToolBar2.setRollover(true);

        jPanel3.setPreferredSize(new java.awt.Dimension(0, 21));

        org.openide.awt.Mnemonics.setLocalizedText(jLabel1, org.openide.util.NbBundle.getMessage(MaterialEditorTopComponent.class, "MaterialEditorTopComponent.jLabel1.text")); // NOI18N

        javax.swing.GroupLayout jPanel3Layout = new javax.swing.GroupLayout(jPanel3);
        jPanel3.setLayout(jPanel3Layout);
        jPanel3Layout.setHorizontalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabel1)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel3Layout.setVerticalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addComponent(jLabel1)
                .addGap(0, 4, Short.MAX_VALUE))
        );

        jToolBar2.add(jPanel3);

        jComboBox1.setModel(new javax.swing.DefaultComboBoxModel(new String[] { " ", "Common/MatDefs/Misc/SolidColor.j3md", "Common/MatDefs/Misc/VertexColor.j3md", "Common/MatDefs/Misc/SimpleTextured.j3md", "Common/MatDefs/Misc/ColoredTextured.j3md", "Common/MatDefs/Misc/Particle.j3md", "Common/MatDefs/Misc/Sky.j3md", "Common/MatDefs/Gui/Gui.j3md", "Common/MatDefs/Light/Lighting.j3md", "Common/MatDefs/Light/Reflection.j3md", "Common/MatDefs/Misc/ShowNormals.j3md", "Common/MatDefs/Hdr/LogLum.j3md", "Common/MatDefs/Hdr/ToneMap.j3md", "Common/MatDefs/Shadow/PreShadow.j3md", "Common/MatDefs/Shadow/PostShadow.j3md" }));
        jComboBox1.setMaximumSize(new java.awt.Dimension(32767, 27));
        jComboBox1.setMinimumSize(new java.awt.Dimension(256, 27));
        jComboBox1.setPreferredSize(new java.awt.Dimension(390, 23));
        jComboBox1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jComboBox1ActionPerformed(evt);
            }
        });
        jToolBar2.add(jComboBox1);

        jToolBar3.setRollover(true);

        jPanel1.setPreferredSize(new java.awt.Dimension(140, 21));

        org.openide.awt.Mnemonics.setLocalizedText(jLabel3, org.openide.util.NbBundle.getMessage(MaterialEditorTopComponent.class, "MaterialEditorTopComponent.jLabel3.text")); // NOI18N

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabel3)
                .addContainerGap(100, Short.MAX_VALUE))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                .addGap(0, 4, Short.MAX_VALUE)
                .addComponent(jLabel3))
        );

        jToolBar3.add(jPanel1);

        jTextField1.setText(org.openide.util.NbBundle.getMessage(MaterialEditorTopComponent.class, "MaterialEditorTopComponent.jTextField1.text")); // NOI18N
        jToolBar3.add(jTextField1);

        jCheckBox1.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(jCheckBox1, org.openide.util.NbBundle.getMessage(MaterialEditorTopComponent.class, "MaterialEditorTopComponent.jCheckBox1.text")); // NOI18N
        jCheckBox1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jCheckBox1ActionPerformed(evt);
            }
        });

        animationCheckBox.setSelected(false);
        animationCheckBox.setText("Enable Animation"); // NOI18N
        animationCheckBox.setToolTipText("Enable continuous rendering for animated materials");
        animationCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                animationCheckBoxActionPerformed(evt);
            }
        });

        additionalRenderStatePane.setTabLayoutPolicy(javax.swing.JTabbedPane.SCROLL_TAB_LAYOUT);
        additionalRenderStatePane.setMinimumSize(new java.awt.Dimension(100, 100));
        additionalRenderStatePane.setPreferredSize(new java.awt.Dimension(380, 355));

        jScrollPane10.setBorder(null);

        statesPanel.setLayout(new javax.swing.BoxLayout(statesPanel, javax.swing.BoxLayout.PAGE_AXIS));
        jScrollPane10.setViewportView(statesPanel);

        additionalRenderStatePane.addTab(org.openide.util.NbBundle.getMessage(MaterialEditorTopComponent.class, "MaterialEditorTopComponent.jScrollPane10.TabConstraints.tabTitle"), jScrollPane10); // NOI18N

        javax.swing.GroupLayout editorPanelLayout = new javax.swing.GroupLayout(editorPanel);
        editorPanel.setLayout(editorPanelLayout);
        editorPanelLayout.setHorizontalGroup(
            editorPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(editorPanelLayout.createSequentialGroup()
                .addGroup(editorPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(materialPreviewWidget1, javax.swing.GroupLayout.PREFERRED_SIZE, 255, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(optionsPane, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(editorPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(editorPanelLayout.createSequentialGroup()
                        .addComponent(texturesAndColorsPane, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(additionalRenderStatePane, javax.swing.GroupLayout.DEFAULT_SIZE, 331, Short.MAX_VALUE)
                        .addContainerGap(16, Short.MAX_VALUE))
                    .addGroup(editorPanelLayout.createSequentialGroup()
                        .addGroup(editorPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jToolBar3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(jToolBar2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jCheckBox1, javax.swing.GroupLayout.PREFERRED_SIZE, 148, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(animationCheckBox, javax.swing.GroupLayout.PREFERRED_SIZE, 148, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(39, 39, 39))))
        );
        editorPanelLayout.setVerticalGroup(
            editorPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(editorPanelLayout.createSequentialGroup()
                .addGroup(editorPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(editorPanelLayout.createSequentialGroup()
                        .addContainerGap()
                        .addGroup(editorPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(jToolBar3, javax.swing.GroupLayout.PREFERRED_SIZE, 25, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jCheckBox1)
                            .addComponent(animationCheckBox))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jToolBar2, javax.swing.GroupLayout.PREFERRED_SIZE, 25, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(materialPreviewWidget1, javax.swing.GroupLayout.PREFERRED_SIZE, 225, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(editorPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(optionsPane, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(texturesAndColorsPane, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(additionalRenderStatePane, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
        );

        jScrollPane4.setViewportView(editorPanel);

        jTabbedPane1.addTab(org.openide.util.NbBundle.getMessage(MaterialEditorTopComponent.class, "MaterialEditorTopComponent.jScrollPane4.TabConstraints.tabTitle"), jScrollPane4); // NOI18N

        jTextArea1.setColumns(20);
        jTextArea1.setRows(5);
        jScrollPane1.setViewportView(jTextArea1);

        jTabbedPane1.addTab(org.openide.util.NbBundle.getMessage(MaterialEditorTopComponent.class, "MaterialEditorTopComponent.jScrollPane1.TabConstraints.tabTitle"), jScrollPane1); // NOI18N

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jTabbedPane1, javax.swing.GroupLayout.DEFAULT_SIZE, 1351, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jTabbedPane1, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, 619, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents

    private void jCheckBox1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jCheckBox1ActionPerformed
        saveImmediate = jCheckBox1.isSelected();
        schedulePreview();
    }//GEN-LAST:event_jCheckBox1ActionPerformed

    private void jComboBox1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jComboBox1ActionPerformed
        if (!sourceChanged && materialFile != null && jComboBox1.getSelectedItem() instanceof String def && !def.isBlank()) {
            materialFile.setMatDefName(def);
            watchDefinition();
            applyWidgets();
            updateProperties();
        }
    }//GEN-LAST:event_jComboBox1ActionPerformed

    private void animationCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {
        boolean enabled = animationCheckBox.isSelected();
        materialPreviewWidget1.setAnimationEnabled(enabled);
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JTabbedPane additionalRenderStatePane;
    private javax.swing.JCheckBox animationCheckBox;
    private javax.swing.JPanel editorPanel;
    private javax.swing.JCheckBox jCheckBox1;
    private javax.swing.JComboBox jComboBox1;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane10;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JScrollPane jScrollPane3;
    private javax.swing.JScrollPane jScrollPane4;
    private javax.swing.JTabbedPane jTabbedPane1;
    private javax.swing.JTextArea jTextArea1;
    private javax.swing.JTextField jTextField1;
    private javax.swing.JToolBar jToolBar2;
    private javax.swing.JToolBar jToolBar3;
    private com.jme3.gde.materials.multiview.widgets.MaterialPreviewWidget materialPreviewWidget1;
    private javax.swing.JTabbedPane optionsPane;
    private javax.swing.JPanel optionsPanel;
    private javax.swing.JPanel statesPanel;
    private javax.swing.JPanel texturePanel;
    private javax.swing.JTabbedPane texturesAndColorsPane;
    // End of variables declaration//GEN-END:variables

    /**
     * Gets default instance. Do not use directly: reserved for *.settings files only,
     * i.e. deserialization routines; otherwise you could get a non-deserialized instance.
     * To obtain the singleton instance, use {@link #findInstance}.
     */
    public static synchronized MaterialEditorTopComponent getDefault() {
        if (instance == null) {
            instance = new MaterialEditorTopComponent();
        }
        return instance;
    }

    /**
     * Obtain the MaterialEditorTopComponent instance. Never call {@link #getDefault} directly!
     */
    public static synchronized MaterialEditorTopComponent findInstance() {
        TopComponent win = WindowManager.getDefault().findTopComponent(PREFERRED_ID);
        if (win == null) {
            Logger.getLogger(MaterialEditorTopComponent.class.getName()).warning(
                    "Cannot find " + PREFERRED_ID + " component. It will not be located properly in the window system.");
            return getDefault();
        }
        if (win instanceof MaterialEditorTopComponent) {
            return (MaterialEditorTopComponent) win;
        }
        Logger.getLogger(MaterialEditorTopComponent.class.getName()).warning(
                "There seem to be multiple components with the '" + PREFERRED_ID
                + "' ID. That is a potential source of errors and unexpected behavior.");
        return getDefault();
    }

    @Override
    public int getPersistenceType() {
        return TopComponent.PERSISTENCE_NEVER;//ALWAYS;
    }

    @Override
    public HelpCtx getHelpCtx() {
        HelpCtx ctx = new HelpCtx("sdk.material_editing");
        return ctx;
    }

    private void watchDefinition() {
        FileObject folder = manager.getAssetFolder();
        String path = materialFile.getMatDefName();
        FileObject next = folder == null || path == null ? null : folder.getFileObject(path);
        if (java.util.Objects.equals(next, definition)) {
            return;
        }
        if (definition != null) {
            definition.removeFileChangeListener(definitionChanges);
        }
        definition = next;
        if (definition != null) {
            definition.addFileChangeListener(definitionChanges);
        }
    }

    @Override
    public void componentOpened() {
        closed = false;
        SceneExplorerTopComponent.findInstance().addMaterialChangeProvider(this);
    }

    @Override
    protected boolean closeLast() {
        if (dataObject == null || !dataObject.isModified()) {
            return true;
        }
        int choice = JOptionPane.showConfirmDialog(this, "Save changes to " + relativeMaterialFileName + "?",
                "Unsaved material", JOptionPane.YES_NO_CANCEL_OPTION);
        if (choice == JOptionPane.YES_OPTION) {
            try {
                saveCookie.save();
                return true;
            } catch (IOException ex) {
                Exceptions.printStackTrace(ex);
            }
        } else if (choice == JOptionPane.NO_OPTION) {
            if (savedMaterial != null) {
                updateScene(savedMaterial);
            }
            dataObject.setModified(false);
            return true;
        }
        return false;
    }

    @Override
    public void componentClosed() {
        closed = true;
        if (definition != null) {
            definition.removeFileChangeListener(definitionChanges);
            definition = null;
        }
        debounce.stop();
        if (pending != null) {
            pending.cancel();
        }
        if (dataObject instanceof AssetDataObject asset) {
            asset.setSaveCookie(null);
        }
        materialPreviewWidget1.cleanUp();
        for (int i = 0; i < texturePanel.getComponentCount(); i++) {
            Component c = texturePanel.getComponent(i);
            if (c instanceof MaterialPropertyWidget) {
                ((MaterialPropertyWidget) c).cleanUp();
            }
        }

        clearMaterialChangeListeners();
        SceneExplorerTopComponent.findInstance().removeMaterialChangeProvider(this);

    }

    void writeProperties(java.util.Properties p) {
        p.setProperty("version", "1.0");
        p.setProperty("MaterialFileName", materialFileName);
    }

    Object readProperties(java.util.Properties p) {
        if (instance == null) {
            instance = this;
        }
        instance.readPropertiesImpl(p);
        return instance;
    }

    private void readPropertiesImpl(java.util.Properties p) {
        try {
            String version = p.getProperty("version");
            materialFileName = p.getProperty("MaterialFileName");
            // TODO read your settings according to their version
            dataObject = DataObject.find(FileUtil.toFileObject(new File(materialFileName)));
            initWindow();
        } catch (DataObjectNotFoundException ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    @Override
    protected String preferredID() {
        return PREFERRED_ID;
    }

    @Override
    public String getKey() {
        return relativeMaterialFileName;
    }

    @Override
    public void addMaterialChangeListener(MaterialChangeListener listener) {
        materialListeners.add(listener);
    }

    @Override
    public void removeMaterialChangeListener(MaterialChangeListener listener) {
        materialListeners.remove(listener);
    }

    @Override
    public void clearMaterialChangeListeners() {
        materialListeners.clear();

    }

    @Override
    public void addAllMaterialChangeListener(List<MaterialChangeListener> listeners) {
        materialListeners.addAll(listeners);
    }

    private record TextChange(Runnable action) implements DocumentListener {
        @Override public void insertUpdate(DocumentEvent event) { action.run(); }
        @Override public void removeUpdate(DocumentEvent event) { action.run(); }
        @Override public void changedUpdate(DocumentEvent event) { action.run(); }
    }

    private void layoutEditor() {
        editorPanel.setBorder(BorderFactory.createEmptyBorder(10, 12, 8, 12));
        optionsPane.setPreferredSize(new Dimension(446, 355));
        texturesAndColorsPane.setPreferredSize(new Dimension(454, 355));
        jComboBox1.setPreferredSize(new Dimension(280, 25));
        int labelWidth = Math.max(jLabel1.getPreferredSize().width, jLabel3.getPreferredSize().width) + 20;
        for (var label : List.of(jPanel1, jPanel3)) {
            Dimension size = new Dimension(labelWidth, label.getPreferredSize().height);
            label.setMinimumSize(size);
            label.setPreferredSize(size);
            label.setMaximumSize(size);
        }
        jToolBar2.setFloatable(false);
        jToolBar3.setFloatable(false);
        for (var pane : List.of(jScrollPane2, jScrollPane3, jScrollPane10)) {
            pane.getVerticalScrollBar().setUnitIncrement(32);
            pane.setViewportBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        }
        java.awt.GridLayout grid = new java.awt.GridLayout(0, 2, 14, 6);
        optionsPanel.setLayout(grid);
        JPanel gridContainer = new JPanel(new BorderLayout()) {
            @Override public Dimension getPreferredSize() {
                Dimension size = super.getPreferredSize();
                // Use the available width even when a long parameter label would
                // otherwise push the second column's spinners off screen.
                size.width = 0;
                return size;
            }
        };
        gridContainer.add(optionsPanel, BorderLayout.NORTH);
        jScrollPane2.setViewportView(gridContainer);
        jScrollPane2.getViewport().addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentResized(java.awt.event.ComponentEvent event) {
                int columns = event.getComponent().getWidth() >= 440 ? 2 : 1;
                if (columns != grid.getColumns()) {
                    grid.setColumns(columns);
                    gridContainer.revalidate();
                }
            }
        });

        JPanel footer = new JPanel(new BorderLayout(12, 0));
        footer.setBorder(BorderFactory.createEmptyBorder(4, 12, 8, 12));
        JLabel label = new JLabel("Find parameter");
        label.setLabelFor(search);
        footer.add(label, BorderLayout.WEST);
        search.putClientProperty("JTextField.showClearButton", true);
        search.getDocument().addDocumentListener(new TextChange(this::filterParameters));
        JPanel fields = new JPanel(new BorderLayout(18, 0));
        fields.add(search, BorderLayout.WEST);
        fields.add(status, BorderLayout.CENTER);
        footer.add(fields, BorderLayout.CENTER);
        setLayout(new BorderLayout());
        add(jTabbedPane1, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);

        // Share the original preview and its vertical toolbar with the source tab.
        JPanel source = new JPanel(new BorderLayout(12, 0));
        source.setBorder(BorderFactory.createEmptyBorder(10, 12, 8, 12));
        JPanel side = new JPanel(new BorderLayout());
        source.add(side, BorderLayout.WEST);
        jTabbedPane1.setComponentAt(1, source);
        source.add(jScrollPane1, BorderLayout.CENTER);
        jScrollPane1.setVisible(true);
        jTextArea1.setFont(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.PLAIN, 14));
        jTextArea1.setTabSize(4);
        JPanel slot = new JPanel(new BorderLayout());
        ((GroupLayout) editorPanel.getLayout()).replace(materialPreviewWidget1, slot);
        slot.add(materialPreviewWidget1, BorderLayout.CENTER);
        jTabbedPane1.addChangeListener(event -> {
            boolean editingSource = jTabbedPane1.getSelectedComponent() == source;
            if (editingSource) {
                side.add(materialPreviewWidget1, BorderLayout.NORTH);
            } else {
                slot.add(materialPreviewWidget1, BorderLayout.CENTER);
                if (sourceChanged && dataObject != null) {
                    preview();
                }
            }
            search.setEnabled(!editingSource);
            jTabbedPane1.revalidate();
        });
    }

    private void filterParameters() {
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        // GridLayout reserves a cell for hidden children, so rebuild only that grid.
        optionsPanel.removeAll();
        for (Component option : options) {
            if (matches(option, query)) {
                optionsPanel.add(option);
            }
        }
        for (JPanel panel : List.of(texturePanel, statesPanel)) {
            for (Component row : panel.getComponents()) {
                row.setVisible(matches(row, query));
            }
        }
        editorPanel.revalidate();
        editorPanel.repaint();
    }

    private static boolean matches(Component row, String query) {
        MaterialProperty prop = ((MaterialPropertyWidget) row).getProperty();
        return prop.getName().toLowerCase(Locale.ROOT).contains(query);
    }

    @Override public UndoRedo getUndoRedo() {
        return history;
    }

    private void remember(String text) {
        if (text.equals(previousText)) {
            return;
        }
        String before = previousText;
        previousText = text;
        history.addEdit(new AbstractUndoableEdit() {
            @Override public String getPresentationName() { return "Material change"; }
            @Override public void undo() { super.undo(); restore(before); }
            @Override public void redo() { super.redo(); restore(text); }
        });
    }

    private void restore(String text) {
        previousText = text;
        replaceText(text);
        sourceChanged = true;
        preview();
    }

    private void replaceText(String text) {
        internalEdit = true;
        try {
            jTextArea1.setText(text);
        } finally {
            internalEdit = false;
        }
        schedulePreview();
    }

    private void applyWidgets() {
        if (sourceChanged) {
            return;
        }
        String text = materialFile.getUpdatedContent(jTextArea1.getText());
        if (!text.isBlank() && !text.equals(jTextArea1.getText())) {
            replaceText(text);
            remember(text);
        }
    }

    private void schedulePreview() {
        revision++;
        boolean modified = !savedText.equals(jTextArea1.getText());
        if (dataObject.isModified() != modified) {
            dataObject.setModified(modified);
        }
        status.setText("Updating preview…");
        debounce.restart();
    }

    private void updateScene(Material material) {
        if (materialListeners.isEmpty()) {
            return;
        }
        // Identical relative paths can belong to different open projects.
        var request = com.jme3.gde.core.scene.SceneApplication.getApplication().getCurrentSceneRequest();
        if (request != null && request.getManager() == manager) {
            for (MaterialChangeListener listener : List.copyOf(materialListeners)) {
                listener.setMaterial(material);
            }
        }
    }

    private void preview() {
        debounce.stop();
        final String text = jTextArea1.getText();
        remember(text);
        final long requested = ++revision;
        if (pending != null) {
            pending.cancel();
        }
        pending = LOADER.post(() -> {
            try {
                MaterialKey key = new MaterialKey(relativeMaterialFileName);
                Material material = manager.loadAssetFromStream(key,
                        new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
                EventQueue.invokeLater(() -> {
                    if (closed || requested != revision) {
                        return;
                    }
                    if (sourceChanged) {
                        String previousDefinition = materialFile.getMatDefName();
                        materialFile.read(text);
                        watchDefinition();
                        if (!java.util.Objects.equals(previousDefinition, materialFile.getMatDefName())) {
                            setMatDefList(manager.getMatDefs(), materialFile.getMatDefName());
                        }
                        sourceChanged = false;
                        updateProperties();
                    }
                    material.setKey(key);
                    currentPreview = material;
                    previewText = text;
                    if (text.equals(savedText)) {
                        savedMaterial = material;
                    }
                    materialPreviewWidget1.showMaterial(material);
                    updateScene(material);
                    if (saveImmediate && !savedText.equals(text)) {
                        try {
                            saveCookie.save();
                        } catch (IOException ex) {
                            status.setText("Save failed — " + ex.getMessage());
                            return;
                        }
                    }
                    status.setText("Live preview   /   " + relativeMaterialFileName
                            + (savedText.equals(text) ? "   /   Saved" : "   /   Unsaved changes"));
                });
            } catch (RuntimeException ex) {
                EventQueue.invokeLater(() -> {
                    if (!closed && requested == revision) {
                        Throwable problem = ex.getCause() == null ? ex : ex.getCause();
                        status.setText("Preview paused — " + problem.getMessage());
                    }
                });
            }
        });
    }

    private class SaveCookieImpl implements SaveCookie {
        @Override public void save() throws IOException {
            String text = jTextArea1.getText();
            materialFile.setAsText(text);
            manager.deleteFromCache(new MaterialKey(relativeMaterialFileName));
            savedText = text;
            savedMaterial = text.equals(previewText) ? currentPreview : null;
            dataObject.setModified(false);
            status.setText("Saved   /   " + relativeMaterialFileName);
        }
    }

    public void setMatDefList(final String[] matDefs, String selected) {
        EditableMaterialFile prop = materialFile;
        materialFile = null;
        jComboBox1.removeAllItems();

        Set<String> matDefList = new TreeSet<>(Arrays.asList(matDefs));
        if (selected != null) {
            matDefList.add(selected);
        }
        for (String string : matDefList) {
            jComboBox1.addItem(string);
        }
        jComboBox1.setSelectedItem(selected);
        materialFile = prop;
    }

    private void updateProperties() {
        for (Component component : options) {
            if (component instanceof MaterialPropertyWidget materialPropertyWidget) {
                materialPropertyWidget.registerChangeListener(null);
                materialPropertyWidget.cleanUp();
            }
        }
        for (Component component : texturePanel.getComponents()) {
            if (component instanceof MaterialPropertyWidget materialPropertyWidget) {
                materialPropertyWidget.registerChangeListener(null);
                materialPropertyWidget.cleanUp();
            }
        }
        optionsPanel.removeAll();
        texturePanel.removeAll();
        List<Component> optionList = new LinkedList<>();
        List<Component> colorList = new LinkedList<>();
        List<Component> valueList = new LinkedList<>();
        List<Component> textureList = new LinkedList<>();
        List<Component> otherList = new LinkedList<>();
        Map<String, MaterialProperty> sorted = materialFile.getParameterMap().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue,
                        (oldValue, newValue) -> oldValue, LinkedHashMap::new));
        for (Entry<String, MaterialProperty> entry : sorted.entrySet()) {
            MaterialPropertyWidget widget = WidgetFactory.getWidget(entry.getValue(), manager);
            widget.registerChangeListener(this);
            widget.setAlignmentX(LEFT_ALIGNMENT);
            widget.setMaximumSize(new Dimension(Integer.MAX_VALUE,
                    Math.max(widget.getPreferredSize().height, 36)));
            if ("Boolean".equals(entry.getValue().getType())) {
                optionList.add(widget);
            } else if (entry.getValue().getType().contains("Texture")) {
                textureList.add(widget);
            } else if ("Color".equals(entry.getValue().getType())) {
                colorList.add(widget);
            } else if ("Float".equals(entry.getValue().getType())) {
                valueList.add(widget);
            } else if ("Int".equals(entry.getValue().getType())) {
                valueList.add(widget);
            } else {
                otherList.add(widget);
            }
        }
        colorList.forEach(texturePanel::add);
        textureList.forEach(texturePanel::add);
        options.clear();
        options.addAll(optionList);
        for (Component component : valueList) {
            options.add(component);
        }
        for (Component component : otherList) {
            options.add(component);
        }
        jScrollPane2.repaint();
        jScrollPane3.repaint();
        setDisplayName(materialFile.getName() + " - " + materialFile.getMaterialPath());
        EditableMaterialFile prop = materialFile;
        materialFile = null;
        jTextField1.setText(prop.getName());
        materialFile = prop;
        updateStates();
        filterParameters();
    }

    private void updateStates() {
        for (Component component : statesPanel.getComponents()) {
            if (component instanceof MaterialPropertyWidget materialPropertyWidget) {
                materialPropertyWidget.registerChangeListener(null);
                materialPropertyWidget.cleanUp();
            }
        }
        statesPanel.removeAll();
        for (Entry<String, MaterialProperty> entry : materialFile.getStateMap().entrySet()) {
            MaterialPropertyWidget widget = WidgetFactory.getWidget(entry.getValue(), manager);
            widget.registerChangeListener(this);
            widget.setAlignmentX(LEFT_ALIGNMENT);
            widget.setMaximumSize(new Dimension(Integer.MAX_VALUE,
                    Math.max(widget.getPreferredSize().height, 36)));
            statesPanel.add(widget);
        }
    }

    @Override
    public void propertyChanged(MaterialProperty property) {
        if (sourceChanged) {
            status.setText("Finish correcting the material in Source before editing parameters.");
            jTabbedPane1.setSelectedIndex(1);
            return;
        }
        String text = materialFile.updateProperty(jTextArea1.getText(), property);
        if (!text.equals(jTextArea1.getText())) {
            replaceText(text);
            remember(text);
        }
    }
}
