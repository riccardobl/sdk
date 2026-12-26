package com.jme3.gde.terraineditor.tools;

import com.jme3.gde.core.sceneexplorer.nodes.JmeNode;
import com.jme3.gde.core.sceneexplorer.nodes.JmeSpatialChildren;
import com.jme3.math.Vector2f;
import com.jme3.terrain.geomipmap.TerrainQuad;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TerrainBrushTest {
    @Test void redoUsesTheSameVertexOnAnOffsetTerrain() {
        var terrain = new TerrainQuad("Hill", 9, 33, new float[33 * 33]);
        terrain.setLocalTranslation(6, 2, 4);
        var root = new JmeNode(terrain, new JmeSpatialChildren(terrain));
        var brush = new RaiseTerrainToolAction(terrain.getWorldTranslation(), 2, 1, TerrainTool.Meshes.Sphere);
        for (int repeat = 0; repeat < 3; repeat++) {
            brush.applyTool(root);
            assertEquals(1, terrain.getHeightmapHeight(new Vector2f()));
            assertEquals(0, terrain.getHeightmapHeight(new Vector2f(-6, -4)));
            brush.doUndoTool(root, terrain);
            assertEquals(0, terrain.getHeightmapHeight(new Vector2f()));
        }
    }
}
