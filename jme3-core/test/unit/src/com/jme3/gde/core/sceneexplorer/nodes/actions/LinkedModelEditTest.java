package com.jme3.gde.core.sceneexplorer.nodes.actions;

import com.jme3.asset.AssetNotFoundException;
import com.jme3.asset.DesktopAssetManager;
import com.jme3.asset.ModelKey;
import com.jme3.asset.plugins.FileLocator;
import com.jme3.export.binary.BinaryExporter;
import com.jme3.export.binary.BinaryImporter;
import com.jme3.material.MatParamOverride;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.AssetLinkNode;
import com.jme3.scene.Node;
import com.jme3.shader.VarType;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class LinkedModelEditTest {
    @Test void linkedSceneKeepsOverridesAcrossReloadUndoAndMissingSource(@TempDir Path assets) throws IOException {
        var manager = new DesktopAssetManager(true);
        manager.registerLocator(assets.toString(), FileLocator.class);
        var key = new ModelKey("Lamp.j3o");
        var source = assets.resolve(key.getName());
        var exporter = BinaryExporter.getInstance();
        exporter.save(new Node("Original"), source.toFile());
        var link = new AssetLinkNode(key);
        link.attachLinkedChildren(manager);
        link.setLocalTranslation(1, 2, 3);
        var roughness = new MatParamOverride(VarType.Float, "Roughness", 0.3f);
        link.addMatParamOverride(roughness);
        var color = new MatParamOverride(VarType.Vector4, "BaseColor", ColorRGBA.Blue.clone());
        var edit = new LinkedModelEdit(link, "BaseColor", color, () -> {});
        edit.sceneRedo();
        edit.sceneUndo();
        assertSame(roughness, link.getLocalMatParamOverrides().getFirst());
        assertEquals(1, link.getLocalMatParamOverrides().size());
        edit.sceneRedo();
        var out = new ByteArrayOutputStream();
        exporter.save(link, out);
        exporter.save(new Node("Revised"), source.toFile());
        LinkedModelEdit.reload(link, manager);
        assertEquals("Revised", link.getChild(0).getName());
        var importer = BinaryImporter.getInstance();
        importer.setAssetManager(manager);
        var restored = (AssetLinkNode) importer.load(out.toByteArray());
        assertEquals("Revised", restored.getChild(0).getName());
        assertEquals(new Vector3f(1, 2, 3), restored.getLocalTranslation());
        assertEquals(ColorRGBA.Blue, restored.getLocalMatParamOverrides().get(1).getValue());
        assertTrue(restored.getChild(0).getLocalMatParamOverrides().isEmpty());
        Files.delete(source);
        var previous = restored.getChild(0);
        assertThrows(AssetNotFoundException.class, () -> LinkedModelEdit.reload(restored, manager));
        assertSame(previous, restored.getChild(0));
    }

    @Test void pbrOverridesShareOneUndoAndLeaveTheSourceAlone() throws IOException {
        var assets = new DesktopAssetManager(true);
        var source = new com.jme3.material.Material(assets, "Common/MatDefs/Light/PBRLighting.j3md");
        source.setColor("BaseColor", new ColorRGBA(.5f, 1, 0, .45f));
        source.setFloat("Roughness", .25f);
        var mesh = new com.jme3.scene.Geometry("Shell", new com.jme3.scene.shape.Box(1, 1, 1));
        mesh.setMaterial(source);
        var link = new AssetLinkNode();
        link.attachChild(mesh);
        var old = new MatParamOverride(VarType.Float, "Metallic", .3f);
        var custom = new MatParamOverride(VarType.Float, "Wind", 4f);
        link.addMatParamOverride(old);
        link.addMatParamOverride(custom);
        var fields = LinkedMaterial.inspect(link).stream().collect(
                java.util.stream.Collectors.toMap(LinkedMaterial::name, java.util.function.Function.identity()));
        assertFalse(fields.containsKey("Wind"));
        assertTrue(fields.get("Metallic").overridden());
        var changes = new java.util.LinkedHashMap<String, MatParamOverride>();
        fields.get("Metallic").collect(changes, true, .3f);
        fields.get("Roughness").collect(changes, false, .25f);
        assertTrue(changes.isEmpty());
        fields.get("Metallic").collect(changes, false, null);
        fields.get("Roughness").collect(changes, true, .85f);
        fields.get("UseVertexColor").collect(changes, true, true);
        var color = ((ColorRGBA) fields.get("BaseColor").initial()).clone();
        color.g = .2f;
        fields.get("BaseColor").collect(changes, true, color);
        color.g = 0;
        var edit = new LinkedModelEdit(link, changes, () -> {});
        edit.sceneRedo();
        assertSame(custom, link.getLocalMatParamOverrides().getFirst());
        assertEquals(.25f, (float) source.getParamValue("Roughness"));
        assertEquals(1f, ((ColorRGBA) source.getParamValue("BaseColor")).g);
        assertFalse(link.getLocalMatParamOverrides().contains(old));
        edit.sceneUndo();
        assertEquals(java.util.List.of(old, custom), java.util.List.copyOf(link.getLocalMatParamOverrides()));
        edit.sceneRedo();
        var out = new ByteArrayOutputStream();
        BinaryExporter.getInstance().save(link, out);
        var importer = BinaryImporter.getInstance();
        importer.setAssetManager(assets);
        var saved = ((AssetLinkNode) importer.load(out.toByteArray())).getLocalMatParamOverrides();
        assertEquals(4, saved.size());
        assertEquals(.85f, saved.get(1).getValue());
        assertEquals(true, saved.get(2).getValue());
        assertEquals(new ColorRGBA(.5f, .2f, 0f, .45f), saved.get(3).getValue());
    }

    @Test void rejectInvalidValuesAndLeaveDisabledOverridesUntouched() {
        var field = new LinkedMaterial("Roughness", VarType.Float, .25f, false);
        for (Object invalid : new Object[]{2f, -.1f, Float.NaN, Float.POSITIVE_INFINITY, "1"}) {
            assertThrows(IllegalArgumentException.class, () -> field.collect(new java.util.HashMap<>(), true, invalid));
        }
        var link = new AssetLinkNode();
        var mesh = new com.jme3.scene.Geometry("Shell", new com.jme3.scene.shape.Box(1, 1, 1));
        mesh.setMaterial(new com.jme3.material.Material(new DesktopAssetManager(true),
                "Common/MatDefs/Light/PBRLighting.j3md"));
        link.attachChild(mesh);
        var disabled = new MatParamOverride(VarType.Float, "Roughness", .3f);
        disabled.setEnabled(false);
        link.addMatParamOverride(disabled);
        assertFalse(LinkedMaterial.inspect(link).stream().anyMatch(f -> f.name().equals("Roughness")));
        assertSame(disabled, link.getLocalMatParamOverrides().getFirst());
    }
}
