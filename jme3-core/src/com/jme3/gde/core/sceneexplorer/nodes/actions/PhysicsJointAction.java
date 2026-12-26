package com.jme3.gde.core.sceneexplorer.nodes.actions;

import com.jme3.bullet.control.RigidBodyControl;
import com.jme3.bullet.joints.Constraint;
import com.jme3.bullet.joints.HingeJoint;
import com.jme3.bullet.joints.SliderJoint;
import com.jme3.gde.core.icons.IconList;
import com.jme3.gde.core.scene.SceneApplication;
import com.jme3.gde.core.scene.SceneRequest;
import com.jme3.gde.core.sceneexplorer.SceneExplorerTopComponent;
import com.jme3.gde.core.sceneexplorer.nodes.AbstractSceneExplorerNode;
import com.jme3.gde.core.undoredo.SceneUndoRedoManager;
import com.jme3.math.Vector3f;
import com.jme3.scene.Spatial;
import java.awt.EventQueue;
import java.awt.event.ActionEvent;
import java.util.Arrays;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.JComboBox;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.nodes.Node;
import org.openide.util.Lookup;

/** Shared between geometries, nodes and their controls so mixed selections keep this menu entry. */
public final class PhysicsJointAction extends AbstractAction {
    public static final PhysicsJointAction INSTANCE = new PhysicsJointAction();

    private PhysicsJointAction() {
        super("Physics Joints…", IconList.physicsControl);
    }

    @Override public void actionPerformed(ActionEvent event) {
        Node[] nodes = SceneExplorerTopComponent.findInstance().getExplorerManager().getSelectedNodes();
        var app = SceneApplication.getApplication();
        var request = app.getCurrentSceneRequest();
        if (request == null || request.getDataObject() == null || nodes.length != 2
                || Arrays.stream(nodes).anyMatch(n -> !(n instanceof AbstractSceneExplorerNode node) || node.isReadOnly())) {
            error("Select two editable objects or rigid body controls in the same scene.");
            return;
        }
        var first = nodes[0].getLookup();
        var second = nodes[1].getLookup();
        app.enqueue(() -> {
            try {
                var a = body(first);
                var b = body(second);
                var links = JointEdit.between(a, b);
                if (!attached(request, a) || !attached(request, b)) {
                    return;
                }
                var pivot = a.getPhysicsLocation(null).interpolateLocal(b.getPhysicsLocation(null), 0.5f);
                var names = links.stream().map(PhysicsJointAction::describe).toArray(String[]::new);
                String left = a.getSpatial().getName();
                String right = b.getSpatial().getName();
                EventQueue.invokeLater(() -> show(request, a, b, left, right, pivot, links, names));
            } catch (IllegalArgumentException ex) {
                error(ex.getMessage());
            }
        });
    }

    private static RigidBodyControl body(Lookup lookup) {
        Spatial spatial = lookup.lookup(Spatial.class);
        return spatial == null ? lookup.lookup(RigidBodyControl.class) : spatial.getControl(RigidBodyControl.class);
    }

    private static boolean attached(SceneRequest request, RigidBodyControl body) {
        for (Spatial spatial = body.getSpatial(); spatial != null; spatial = spatial.getParent()) {
            if (spatial == request.getRootNode()) {
                return true;
            }
        }
        return false;
    }

    private static String describe(Constraint joint) {
        if (joint instanceof HingeJoint hinge) {
            return String.format("Hinge   %.1f° to %.1f°", Math.toDegrees(hinge.getLowerLimit()),
                    Math.toDegrees(hinge.getUpperLimit()));
        }
        if (joint instanceof SliderJoint slider) {
            return "Slider   " + slider.getLowerLinLimit() + " to " + slider.getUpperLinLimit();
        }
        return joint.getClass().getSimpleName();
    }

    private static void show(SceneRequest request, RigidBodyControl a, RigidBodyControl b,
            String left, String right, Vector3f pivot, List<Constraint> links, String[] names) {
        var app = SceneApplication.getApplication();
        var undo = Lookup.getDefault().lookup(SceneUndoRedoManager.class);
        if (request != app.getCurrentSceneRequest() || undo == null) {
            return;
        }
        Runnable changed = () -> request.getDataObject().setModified(true);
        JointEdit edit;
        if (links.isEmpty()) {
            var panel = new JointPanel(left, right, pivot);
            var prompt = new NotifyDescriptor.Confirmation(panel, "Add Physics Joint",
                    NotifyDescriptor.OK_CANCEL_OPTION, NotifyDescriptor.PLAIN_MESSAGE);
            while (true) {
                if (DialogDisplayer.getDefault().notify(prompt) != NotifyDescriptor.OK_OPTION) {
                    return;
                }
                try {
                    edit = new JointEdit(a, b, null, panel.settings(), changed);
                    break;
                } catch (IllegalArgumentException ex) {
                    DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(
                            ex.getMessage(), NotifyDescriptor.WARNING_MESSAGE));
                }
            }
        } else {
            var current = new JComboBox<>(names);
            String remove = "Remove joint";
            var prompt = new NotifyDescriptor(current, "Physics Joints · " + left + " / " + right,
                    NotifyDescriptor.DEFAULT_OPTION, NotifyDescriptor.PLAIN_MESSAGE,
                    new Object[]{remove, NotifyDescriptor.CANCEL_OPTION}, NotifyDescriptor.CANCEL_OPTION);
            if (!remove.equals(DialogDisplayer.getDefault().notify(prompt))) {
                return;
            }
            edit = new JointEdit(a, b, links.get(current.getSelectedIndex()), null, changed);
        }
        final JointEdit confirmed = edit;
        app.enqueue(() -> {
            if (app.getCurrentSceneRequest() != request || !attached(request, a) || !attached(request, b)) {
                return;
            }
            try {
                confirmed.sceneRedo();
                EventQueue.invokeLater(() -> {
                    changed.run();
                    undo.addEdit(INSTANCE, confirmed);
                });
            } catch (IllegalArgumentException ex) {
                error(ex.getMessage());
            }
        });
    }

    private static void error(String message) {
        DialogDisplayer.getDefault().notifyLater(new NotifyDescriptor.Message(message, NotifyDescriptor.INFORMATION_MESSAGE));
    }
}
