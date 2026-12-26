package com.jme3.gde.core.sceneexplorer.nodes.actions;

import com.jme3.gde.core.icons.IconList;
import com.jme3.gde.core.scene.SceneApplication;
import com.jme3.gde.core.sceneexplorer.SceneExplorerTopComponent;
import com.jme3.gde.core.sceneexplorer.nodes.AbstractSceneExplorerNode;
import com.jme3.gde.core.sceneexplorer.nodes.JmeGeometry;
import com.jme3.gde.core.sceneexplorer.nodes.JmeNode;
import com.jme3.gde.core.undoredo.SceneUndoRedoManager;
import com.jme3.scene.Geometry;
import java.awt.EventQueue;
import java.awt.event.ActionEvent;
import java.util.Arrays;
import javax.swing.AbstractAction;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.loaders.DataObject;
import org.openide.util.Lookup;

/** Shared actions so NetBeans keeps them in the intersection of multi-selection menus. */
public final class GroupGeometryAction extends AbstractAction {
    public static final GroupGeometryAction MATCHING = new GroupGeometryAction("Select Matching Geometries", true);
    public static final GroupGeometryAction INSTANCES = new GroupGeometryAction("Group as Instances", true);
    public static final GroupGeometryAction BATCH = new GroupGeometryAction("Group as Batch", false);
    private final boolean instances;

    private GroupGeometryAction(String label, boolean instances) {
        super(label, IconList.node);
        this.instances = instances;
    }

    @Override public void actionPerformed(ActionEvent event) {
        var explorer = SceneExplorerTopComponent.findInstance();
        var nodes = explorer.getExplorerManager().getSelectedNodes();
        if (nodes.length == 0 || !(nodes[0].getParentNode() instanceof JmeNode parent)
                || parent.isReadOnly() || Arrays.stream(nodes).anyMatch(n -> !(n instanceof JmeGeometry g)
                        || g.isReadOnly() || n.getParentNode() != parent)) {
            error("Select editable geometries under the same parent.");
            return;
        }
        DataObject file = parent.getLookup().lookup(DataObject.class);
        var selected = Arrays.stream(nodes).map(n -> ((JmeGeometry) n).getGeometry()).toList();
        var application = SceneApplication.getApplication();
        if (this == MATCHING) {
            var siblings = Arrays.stream(parent.getChildren().getNodes()).filter(JmeGeometry.class::isInstance)
                    .map(JmeGeometry.class::cast).filter(n -> !n.isReadOnly()).toList();
            application.enqueue(() -> {
                var matches = siblings.stream().filter(n -> GroupSelection.matches(selected.getFirst(),
                        n.getGeometry(), true)).toArray(AbstractSceneExplorerNode[]::new);
                EventQueue.invokeLater(() -> {
                    if (matches.length < 2) {
                        error("No other compatible instances were found under this parent.");
                    } else {
                        explorer.setSelectedNode(matches);
                    }
                });
            });
            return;
        }
        var undo = Lookup.getDefault().lookup(SceneUndoRedoManager.class);
        if (file == null || undo == null) {
            error("Open a scene in Scene Composer to edit its geometries.");
            return;
        }
        Runnable refresh = () -> {
            file.setModified(true);
            parent.refresh(true);
            explorer.setSelectedNode(new AbstractSceneExplorerNode[]{parent});
        };
        // Validate before offering to add support code, then recheck after the dialog.
        var request = application.getCurrentSceneRequest();
        application.enqueue(() -> {
            try {
                new GroupSelection(selected, instances, refresh);
            } catch (IllegalArgumentException ex) {
                error(ex.getMessage());
                return;
            }
            EventQueue.invokeLater(() -> {
                if (request == null || application.getCurrentSceneRequest() != request
                        || !SceneGroupSupport.ensureInstalled(file)) {
                    return;
                }
                application.enqueue(() -> {
                    if (application.getCurrentSceneRequest() != request) {
                        return;
                    }
                    try {
                        var edit = new GroupSelection(selected, instances, refresh);
                        edit.sceneRedo();
                        undo.addEdit(this, edit);
                        EventQueue.invokeLater(refresh);
                    } catch (IllegalArgumentException ex) {
                        error(ex.getMessage());
                    }
                });
            });
        });
    }

    private static void error(String message) {
        DialogDisplayer.getDefault().notifyLater(
                new NotifyDescriptor.Message(message, NotifyDescriptor.INFORMATION_MESSAGE));
    }
}
