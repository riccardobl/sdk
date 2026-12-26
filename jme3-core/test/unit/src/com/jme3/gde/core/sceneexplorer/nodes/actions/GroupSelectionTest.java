package com.jme3.gde.core.sceneexplorer.nodes.actions;

import com.jme3.asset.DesktopAssetManager;
import com.jme3.material.Material;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.sdk.SceneGroup;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GroupSelectionTest {
    private final Material material = new Material(new DesktopAssetManager(true),
            "Common/MatDefs/Misc/Unshaded.j3md");

    private Geometry add(Node parent, float size) {
        Geometry geometry = new Geometry("Cube", new Box(size, 1, 1));
        geometry.setMaterial(material.clone());
        geometry.move(size, 1, 2);
        parent.attachChild(geometry);
        return geometry;
    }

    @Test void matchingCopiesShareResourcesAndUndoRestoresOrderAndIdentity() {
        var parent = new Node("Parent");
        parent.setLocalScale(2, 3, 4);
        parent.rotate(0, 0.6f, 0);
        var first = add(parent, 1);
        var other = add(parent, 3);
        var last = add(parent, 1);
        last.move(1, 0, 3);
        parent.updateGeometricState();
        var position = last.getWorldTranslation().clone();
        var originalMesh = last.getMesh();
        var originalMaterial = last.getMaterial();
        assertTrue(GroupSelection.matches(first, last, true));
        assertFalse(GroupSelection.matches(first, other, true));
        var edit = new GroupSelection(List.of(last, first), true, () -> {});
        for (int pass = 0; pass < 2; pass++) {
            edit.sceneRedo();
            parent.updateGeometricState();
            assertTrue(((SceneGroup) first.getParent()).isInstanced());
            assertEquals(position, last.getWorldTranslation());
            assertSame(first.getMesh(), last.getMesh());
            assertSame(first.getMaterial(), last.getMaterial());
            assertSame(parent, other.getParent());
            edit.sceneUndo();
            assertEquals(List.of(first, other, last), parent.getChildren());
            assertSame(originalMesh, last.getMesh());
            assertSame(originalMaterial, last.getMaterial());
        }
    }

    @Test void allowDifferentMeshesForBatchingButRejectMismatchesBeforeEditing() {
        var parent = new Node("Parent");
        var first = add(parent, 1);
        var last = add(parent, 2);
        assertThrows(IllegalArgumentException.class,
                () -> new GroupSelection(List.of(first, last), true, () -> {}));
        assertEquals(List.of(first, last), parent.getChildren());
        var edit = new GroupSelection(List.of(first, last), false, () -> {});
        edit.sceneRedo();
        assertFalse(((SceneGroup) first.getParent()).isInstanced());
        assertNotSame(first.getMesh(), last.getMesh());
        edit.sceneUndo();
        var other = add(new Node("Other"), 1);
        assertThrows(IllegalArgumentException.class,
                () -> new GroupSelection(List.of(first, other), false, () -> {}));
        assertEquals(List.of(first, last), parent.getChildren());
    }
}
