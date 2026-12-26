package com.jme3.sdk;

import com.jme3.asset.DesktopAssetManager;
import com.jme3.asset.plugins.FileLocator;
import com.jme3.export.binary.BinaryExporter;
import com.jme3.material.Material;
import com.jme3.scene.BatchNode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.instancing.InstancedGeometry;
import com.jme3.scene.instancing.InstancedNode;
import com.jme3.scene.shape.Box;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SceneGroupTest {
    @TempDir Path path;

    private static class EditorManager extends DesktopAssetManager implements SceneGroup.Editor {
        EditorManager() { super(true); }
    }

    @Test void instanceSharedObjectsOnDemand() throws IOException { checkGroup(true); }
    @Test void batchSharedObjectsOnDemand() throws IOException { checkGroup(false); }

    @Test void externalMaterialCopiesShareOneInstancedDraw() throws IOException {
        var assets = new DesktopAssetManager(true);
        assets.registerLocator(path.toString(), FileLocator.class);
        java.nio.file.Files.writeString(path.resolve("Lamp.j3m"), """
                Material Lamp : Common/MatDefs/Misc/Unshaded.j3md {
                    MaterialParameters {
                    }
                }
                """);
        var group = new SceneGroup("Lanterns", true);
        var mesh = new Box(1, 1, 1);
        for (int i = 0; i < 3; i++) {
            var lamp = new Geometry("Lamp" + i, mesh);
            lamp.setMaterial(assets.loadMaterial("Lamp.j3m"));
            group.attachChild(lamp);
        }
        BinaryExporter.getInstance().save(group, path.resolve("lamps.j3o").toFile());
        var loaded = (Node) assets.loadModel("lamps.j3o");
        loaded.updateLogicalState(0);
        var nativeGroup = assertInstanceOf(InstancedNode.class, loaded.getChild(0));
        assertEquals(4, nativeGroup.getQuantity());
        assertEquals(3, ((InstancedGeometry) nativeGroup.getChild(3)).getNumInstances());
        assertNull(assets.loadMaterial("Lamp.j3m").getParam("UseInstancing"));
    }

    private void checkGroup(boolean instanced) throws IOException {
        var assets = new DesktopAssetManager(true);
        assets.registerLocator(path.toString(), FileLocator.class);
        var scene = new Node("Scene");
        var group = new SceneGroup("Group", instanced);
        var mesh = new Box(1, 1, 1);
        var material = new Material(assets, "Common/MatDefs/Misc/Unshaded.j3md");
        scene.attachChild(group);
        var outside = new Geometry("Outside", mesh);
        outside.setMaterial(material);
        scene.attachChild(outside);
        for (int i = 0; i < 3; i++) {
            var object = new Geometry("Cube" + i, mesh);
            object.move(3 * i, 0, 0);
            object.setMaterial(material);
            group.attachChild(object);
        }
        var file = path.resolve("group.j3o").toFile();
        BinaryExporter.getInstance().save(scene, file);
        for (int pass = 0; pass < 2; pass++) {
            var loaded = (Node) assets.loadModel(file.getName());
            var parent = (SceneGroup) loaded.getChild("Group");
            assertNotNull(parent.getControl(SceneGroup.Refresh.class));
            loaded.updateLogicalState(0);
            loaded.updateGeometricState();
            var generated = (Node) parent.getChild(0);
            if (instanced) {
                assertInstanceOf(InstancedNode.class, generated);
                assertEquals(3, ((InstancedGeometry) generated.getChild(3)).getNumInstances());
            } else {
                assertInstanceOf(BatchNode.class, generated);
                assertTrue(((BatchNode) generated).isBatch(generated.getChild(3)));
            }
            assertNull(((Geometry) loaded.getChild("Outside")).getMaterial().getParam("UseInstancing"));
            for (int frame = 0; frame < 300; frame++) {
                parent.move(1, 0, 0);
                parent.rotate(0, 0.01f, 0);
                loaded.updateLogicalState(1f / 60);
                loaded.updateGeometricState();
                assertSame(generated, parent.getChild(0));
                assertNull(parent.getControl(SceneGroup.Refresh.class));
            }
            BinaryExporter.getInstance().save(loaded, file);
            var editor = new EditorManager();
            editor.registerLocator(path.toString(), FileLocator.class);
            var reopened = (Node) editor.loadModel(file.getName());
            reopened.updateLogicalState(0);
            var editable = (SceneGroup) reopened.getChild("Group");
            assertEquals(3, editable.getQuantity());
            assertFalse(((Geometry) editable.getChild(0)).isGrouped());
            assertNull(((Geometry) editable.getChild(0)).getMaterial().getParam("UseInstancing"));

            var removed = (Geometry) parent.getChild("Cube0");
            removed.removeFromParent();
            assertFalse(removed.isGrouped());
            assertNull(removed.getMaterial().getParam("UseInstancing"));
            var refresh = parent.getControl(SceneGroup.Refresh.class);
            assertNotNull(refresh);
            parent.attachChild(removed);
            for (int i = 0; i < 100; i++) {
                parent.requestRefresh();
            }
            assertSame(refresh, parent.getControl(SceneGroup.Refresh.class));
            assertEquals(1, parent.getNumControls());
            loaded.updateLogicalState(0);
            assertEquals(0, parent.getNumControls());
            assertNotSame(generated, parent.getChild(0));
            assertEquals(4, ((Node) parent.getChild(0)).getQuantity());
            parent.beginEdit();
            parent.detachChildAt(0);
            parent.detachChildAt(0);
            loaded.updateLogicalState(0);
            assertEquals(1, parent.getQuantity());
            assertFalse(((Geometry) parent.getChild(0)).isGrouped());
            assertNull(((Geometry) parent.getChild(0)).getMaterial().getParam("UseInstancing"));
            assertNull(parent.getControl(SceneGroup.Refresh.class));
        }
    }
}
