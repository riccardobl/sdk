/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package com.jme3.gde.scenecomposer.tools.shortcuts;

import com.jme3.asset.AssetManager;
import com.jme3.gde.core.sceneexplorer.nodes.JmeNode;
import com.jme3.gde.scenecomposer.tools.SelectionTransform;
import com.jme3.gde.scenecomposer.SceneComposerToolController;
import com.jme3.gde.scenecomposer.tools.PickManager;
import com.jme3.input.KeyInput;
import com.jme3.input.event.KeyInputEvent;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import org.openide.loaders.DataObject;
import org.openide.util.Lookup;

/**
 *
 * @author dokthar
 */
public class ScaleShortcut extends ShortcutTool {

    private Vector3f currentAxis;
    private StringBuilder numberBuilder;
    private Spatial spatial;
    private SelectionTransform transform;
    private PickManager pickManager;
    private boolean pickEnabled;
    private Vector3f startScale;

    @Override

    public boolean isActivableBy(KeyInputEvent kie) {
        ShortcutManager scm = Lookup.getDefault().lookup(ShortcutManager.class);
        return kie.getKeyCode() == KeyInput.KEY_S && !scm.isCtrlDown();
    }

    @Override
    public void cancel() {
        transform.sceneUndo();
        terminate();
    }

    private void apply() {
        if (transform.changed()) {
            transform.sceneRedo();
            actionPerformed(transform);
        }
        terminate();
    }

    private void init(Spatial selectedSpatial) {
        spatial = selectedSpatial;
        transform = toolController.beginTransform();
        startScale = spatial.getLocalScale().clone();
        currentAxis = Vector3f.UNIT_XYZ;
        pickManager = Lookup.getDefault().lookup(PickManager.class);
        pickEnabled = false;
    }

    @Override
    public void activate(AssetManager manager, Node toolNode, Node onTopToolNode, Spatial selectedSpatial, SceneComposerToolController toolController) {
        super.activate(manager, toolNode, onTopToolNode, selectedSpatial, toolController); //To change body of generated methods, choose Tools | Templates.
        hideMarker();
        numberBuilder = new StringBuilder();
        if (selectedSpatial == null) {
            terminate();
        } else {
            init(selectedSpatial);
        }
    }

    @Override
    public void keyPressed(KeyInputEvent kie) {
        if (kie.isPressed()) {
            Lookup.getDefault().lookup(ShortcutManager.class).setActiveShortcut(this);

            boolean axisChanged = ShortcutManager.isAxisKey(kie);
            if (axisChanged) {
                currentAxis = ShortcutManager.getAxisKey(kie);
            }
            boolean numberChanged = ShortcutManager.isNumberKey(kie);
            if(numberChanged){
                ShortcutManager.setNumberKey(kie, numberBuilder);
            }
            boolean enterHit = ShortcutManager.isEnterKey(kie);
            boolean escHit = ShortcutManager.isEscKey(kie);

            if (escHit) {
                cancel();
            } else if (enterHit) {
                apply();
            } else if (axisChanged || numberChanged) {
                pickEnabled = false;
                transform.sceneUndo();
                if (numberBuilder.length() > 0) {
                    float number = ShortcutManager.getNumberKey(numberBuilder);
                    var factors = currentAxis.mult(number - 1).addLocal(Vector3f.UNIT_XYZ);
                    transform.scale(startScale.mult(factors), 0);
                }
            }

        }
    }

    @Override
    public void actionPrimary(Vector2f screenCoord, boolean pressed, JmeNode rootNode, DataObject dataObject) {
        if (pressed) {
            apply();
        }
    }

    @Override
    public void actionSecondary(Vector2f screenCoord, boolean pressed, JmeNode rootNode, DataObject dataObject) {
        if (pressed) {
            cancel();
        }
    }

    @Override
    public void mouseMoved(Vector2f screenCoord, JmeNode rootNode, DataObject dataObject) {

        if (numberBuilder.length() > 0) {
            return;
        }
        if (!pickEnabled) {
            if (currentAxis.equals(Vector3f.UNIT_XYZ)) {
                pickManager.initiatePick(toolController.getSelectedSpatial(), camera.getRotation(), SceneComposerToolController.TransformationType.camera, camera, screenCoord);
                pickEnabled = true;
            } else if (currentAxis.equals(Vector3f.UNIT_X)) {
                pickManager.initiatePick(toolController.getSelectedSpatial(), PickManager.PLANE_XY, getTransformType(), camera, screenCoord);
                pickEnabled = true;
            } else if (currentAxis.equals(Vector3f.UNIT_Y)) {
                pickManager.initiatePick(toolController.getSelectedSpatial(), PickManager.PLANE_YZ, getTransformType(), camera, screenCoord);
                pickEnabled = true;
            } else if (currentAxis.equals(Vector3f.UNIT_Z)) {
                pickManager.initiatePick(toolController.getSelectedSpatial(), PickManager.PLANE_XZ, getTransformType(), camera, screenCoord);
                pickEnabled = true;
            } else {
                return;
            }
        }

        if (pickManager.updatePick(camera, screenCoord)) {
            Vector3f scale = startScale;
            if (currentAxis.equals(Vector3f.UNIT_XYZ)) {
                Vector3f constraintAxis = pickManager.getStartOffset().normalize();
                float diff = pickManager.getLocalTranslation(constraintAxis).dot(constraintAxis);
                diff += 1f;
                scale = startScale.mult(diff);
            } else {
                // Get the translation in the spatial Space
                Quaternion worldToSpatial = toolController.getSelectedSpatial().getWorldRotation().inverse();
                Vector3f diff = pickManager.getTranslation(worldToSpatial.mult(currentAxis));
                diff.multLocal(0.5f);
                scale = startScale.add(diff);
            }
            transform.scale(scale, toolController.scaleSnap());
            updateToolsTransformation();
        }
    }

    @Override
    public void draggedPrimary(Vector2f screenCoord, boolean pressed, JmeNode rootNode, DataObject currentDataObject) {
        if (pressed) {
            apply();
        }
    }

    @Override
    public void draggedSecondary(Vector2f screenCoord, boolean pressed, JmeNode rootNode, DataObject currentDataObject) {
        if (pressed) {
            cancel();
        }
    }

}
