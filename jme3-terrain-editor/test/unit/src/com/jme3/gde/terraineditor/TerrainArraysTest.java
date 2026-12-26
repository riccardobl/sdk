package com.jme3.gde.terraineditor;

import com.jme3.asset.DesktopAssetManager;
import com.jme3.export.binary.BinaryExporter;
import com.jme3.export.binary.BinaryImporter;
import com.jme3.material.Material;
import com.jme3.texture.Image;
import com.jme3.texture.TextureArray;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.io.ByteArrayOutputStream;
import java.util.List;
import org.junit.jupiter.api.Test;
import static com.jme3.gde.terraineditor.TerrainArrays.Channel.*;
import static org.junit.jupiter.api.Assertions.*;

class TerrainArraysTest {
    private final DesktopAssetManager assets = new DesktopAssetManager(true);

    private Material ground() {
        var material = new Material(assets, "Common/MatDefs/Terrain/AdvancedPBRTerrain.j3md");
        var red = new Image(Image.Format.RGBA8, 1, 1, BufferUtils.createByteBuffer(
                new byte[]{-1, 0, 0, -1}), ColorSpace.sRGB);
        var blue = new Image(Image.Format.RGBA8, 1, 1, BufferUtils.createByteBuffer(
                new byte[]{0, 0, -1, -1}), ColorSpace.sRGB);
        material.setTexture("AlbedoTextureArray", new TextureArray(List.of(red, blue)));
        var flat = new Image(Image.Format.RGBA8, 1, 1, BufferUtils.createByteBuffer(
                new byte[]{-128, -128, -1, -1}), ColorSpace.Linear);
        material.setTexture("NormalParallaxTextureArray", new TextureArray(List.of(flat)));
        material.setTexture("MetallicRoughnessAoEiTextureArray", new TextureArray(List.of(flat)));
        material.setInt("AlbedoMap_0", 0);
        material.setInt("AlbedoMap_8", 1);
        return material;
    }

    @Test void sparseSlotsUseIndependentArraysAndSurviveBinarySave() throws Exception {
        var material = ground();
        var initial = TerrainArrays.snapshot(material);
        assertEquals(2, initial.rows().size());
        assertEquals(0xffff0000, initial.rows().getFirst().albedo().thumbnail().getRGB(0, 0));
        assertEquals(0xff0000ff, initial.rows().getLast().albedo().thumbnail().getRGB(0, 0));
        TerrainArrays.setSlice(material, 8, NORMAL, 0);
        TerrainArrays.setSlice(material, 8, PACKED, 0);
        TerrainArrays.setSlice(material, 8, ALBEDO, 0);
        material.setFloat(TerrainLayers.ADVANCED.scale(8), 3f);
        material.setFloat("Roughness_8", 0.62f);
        material.setBoolean("UseTriPlanarMapping_8", true);
        var bytes = new ByteArrayOutputStream();
        BinaryExporter.getInstance().save(material, bytes);
        var importer = BinaryImporter.getInstance();
        importer.setAssetManager(assets);
        var restored = (Material) importer.load(bytes.toByteArray());
        var result = TerrainArrays.snapshot(restored);
        var row = result.rows().getLast();
        assertEquals(8, row.slot());
        assertEquals(0, row.albedo().index());
        assertEquals(0, row.packed().index());
        assertEquals(0, row.normal().index());
        assertTrue(row.triplanar());
        assertEquals(3f, row.scale());
        assertEquals(.62f, row.roughness());
        assertEquals(-1, result.rows().getFirst().normal().index());
        assertEquals(2, result.albedos());
    }

    @Test void rejectOutOfBoundsAndClearOnlyOptionalMaps() {
        var material = ground();
        assertThrows(IllegalArgumentException.class, () -> TerrainArrays.setSlice(material, 8, NORMAL, 1));
        assertThrows(IllegalArgumentException.class, () -> TerrainArrays.setSlice(material, 8, ALBEDO, -1));
        assertEquals(1, ALBEDO.index(material, 8));
        TerrainArrays.setSlice(material, 8, NORMAL, 0);
        TerrainArrays.setSlice(material, 8, NORMAL, -1);
        assertNull(material.getParam("NormalMap_8"));
        assertEquals(1, NORMAL.count(material));
        material.setInt("AlbedoMap_8", 50);
        assertNull(TerrainArrays.snapshot(material).rows().getLast().albedo().thumbnail());
    }
}
