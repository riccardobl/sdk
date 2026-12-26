package com.jme3.gde.scenecomposer;

import com.jme3.scene.AssetLinkNode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ModelParentTest {
    @Test void noSelectionUsesTheSceneAndExplicitSelectionsAreRespected() {
        var scene = new Node("Scene");
        var group = new Node("Group");
        var linked = new AssetLinkNode();
        scene.attachChild(group);
        group.attachChild(linked);
        assertSame(scene, SceneEditorController.modelParent(null, scene));
        assertSame(group, SceneEditorController.modelParent(group, scene));
        assertSame(group, SceneEditorController.modelParent(linked, scene));
        assertNull(SceneEditorController.modelParent(new Geometry("Mesh"), scene));
        assertNull(SceneEditorController.modelParent(null, null));
    }
}
