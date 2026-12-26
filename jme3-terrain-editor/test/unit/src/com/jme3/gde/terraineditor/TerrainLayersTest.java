package com.jme3.gde.terraineditor;

import com.jme3.asset.DesktopAssetManager;
import com.jme3.material.Material;
import com.jme3.texture.Texture2D;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TerrainLayersTest {
    @Test void materialKeysMatchEngineDefinitionsIncludingLayerZero() {
        var assets = new DesktopAssetManager(true);
        var path = "Common/MatDefs/Terrain/";
        for (String file : new String[]{"TerrainLighting", "PBRTerrain"}) {
            var material = new Material(assets, path + file + ".j3md");
            var layers = TerrainLayers.of(material);
            assertEquals(file.equals("PBRTerrain") ? TerrainLayers.PBR : TerrainLayers.LIGHTING, layers);
            for (int slot : new int[]{0, 3, 11}) {
                material.setTexture(layers.color(slot), new Texture2D(1, 1, com.jme3.texture.Image.Format.RGBA8));
                material.setTexture(layers.normal(slot), new Texture2D(1, 1, com.jme3.texture.Image.Format.RGBA8));
                material.setFloat(layers.scale(slot), 4f);
                if (layers == TerrainLayers.PBR) {
                    material.setFloat("Roughness_" + slot, 0.6f);
                    material.setFloat("Metallic_" + slot, 0.2f);
                }
            }
        }
        assertEquals(TerrainLayers.ADVANCED,
                TerrainLayers.of(new Material(assets, path + "AdvancedPBRTerrain.j3md")));
    }

    @Test void rejectInvalidSurfaceOrScaleEdits() {
        assertEquals(0.5f, TerrainLayers.parse("0.5", false));
        assertEquals(10, TerrainLayers.parse(10f, true));
        assertThrows(IllegalArgumentException.class, () -> TerrainLayers.parse(0, true));
        assertThrows(IllegalArgumentException.class, () -> TerrainLayers.parse(1.01f, false));
        assertThrows(IllegalArgumentException.class, () -> TerrainLayers.parse("NaN", true));
    }
}
