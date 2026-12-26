package com.jme3.gde.core.sceneexplorer.nodes.actions;

import com.jme3.gde.core.icons.IconList;
import com.jme3.gde.core.scene.SceneApplication;
import com.jme3.gde.core.scene.SceneRequest;
import com.jme3.gde.core.sceneexplorer.nodes.JmeAssetLinkNode;
import com.jme3.gde.core.undoredo.SceneUndoRedoManager;
import com.jme3.material.MatParamOverride;
import com.jme3.scene.AssetLinkNode;
import com.jme3.scene.Spatial;
import java.awt.EventQueue;
import java.awt.event.ActionEvent;
import java.util.List;
import java.util.Map;
import javax.swing.AbstractAction;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.util.Lookup;

public final class LinkedModelAction extends AbstractAction {
    private final JmeAssetLinkNode node;
    private final AssetLinkNode link;
    private final boolean reload;

    public LinkedModelAction(JmeAssetLinkNode node, AssetLinkNode link, boolean reload) {
        super(reload ? "Reload Linked Models" : "Instance Material…", IconList.link);
        this.node = node;
        this.link = link;
        this.reload = reload;
    }

    private boolean editable(SceneRequest request) {
        if (request == null || !request.isDisplayed() || request.getDataObject() == null
                || request != SceneApplication.getApplication().getCurrentSceneRequest() || node.isReadOnly()) {
            return false;
        }
        for (Spatial current = link; current != null; current = current.getParent()) {
            if (current == request.getRootNode()) {
                return true;
            }
        }
        return false;
    }

    @Override public void actionPerformed(ActionEvent event) {
        var app = SceneApplication.getApplication();
        var request = app.getCurrentSceneRequest();
        app.enqueue(() -> {
            if (!editable(request)) {
                return;
            }
            if (reload) {
                try {
                    LinkedModelEdit.reload(link, request.getManager());
                    EventQueue.invokeLater(() -> node.refresh(false));
                } catch (RuntimeException failure) {
                    message("Could not reload the linked models. " + failure.getMessage());
                }
                return;
            }
            var fields = LinkedMaterial.inspect(link);
            var title = "Instance Material · " + link.getName();
            EventQueue.invokeLater(() -> choose(request, title, fields));
        });
    }

    private void choose(SceneRequest request, String title, List<LinkedMaterial> fields) {
        if (fields.isEmpty()) {
            message("This model has no supported material parameters.");
            return;
        }
        var panel = new LinkedMaterialPanel(fields);
        var dialog = new NotifyDescriptor(panel, title, NotifyDescriptor.OK_CANCEL_OPTION,
                NotifyDescriptor.PLAIN_MESSAGE, null, NotifyDescriptor.OK_OPTION);
        while (DialogDisplayer.getDefault().notify(dialog) == NotifyDescriptor.OK_OPTION) {
            try {
                apply(request, fields, panel.changes());
                return;
            } catch (IllegalArgumentException ex) {
                DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(
                        ex.getMessage(), NotifyDescriptor.WARNING_MESSAGE));
            }
        }
    }

    private void apply(SceneRequest request, List<LinkedMaterial> fields, Map<String, MatParamOverride> changes) {
        var undo = Lookup.getDefault().lookup(SceneUndoRedoManager.class);
        if (undo == null || changes.isEmpty()) {
            return;
        }
        SceneApplication.getApplication().enqueue(() -> {
            if (!editable(request)) {
                return;
            }
            if (!LinkedMaterial.inspect(link).equals(fields)) {
                message("The linked material changed. Reopen Instance Material to review its values.");
                return;
            }
            Runnable changed = () -> request.getDataObject().setModified(true);
            var edit = new LinkedModelEdit(link, changes, changed);
            edit.sceneRedo();
            EventQueue.invokeLater(() -> {
                changed.run();
                undo.addEdit(this, edit);
            });
        });
    }

    private void message(String text) {
        DialogDisplayer.getDefault().notifyLater(new NotifyDescriptor.Message(text, NotifyDescriptor.WARNING_MESSAGE));
    }
}
