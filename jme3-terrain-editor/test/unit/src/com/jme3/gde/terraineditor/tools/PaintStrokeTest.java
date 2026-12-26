package com.jme3.gde.terraineditor.tools;

import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector2f;
import com.jme3.texture.Image;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PaintStrokeTest {
    @Test void worldBrushUsesBothTerrainAxesAndSupportsHardAndSoftEdges() {
        var land = new com.jme3.terrain.geomipmap.TerrainQuad("Hill", 9, 33, new float[33 * 33]);
        land.setLocalScale(2, 1, 4);
        var dab = new PaintTerrainToolAction();
        var uv = dab.getPointPercentagePosition(land, new com.jme3.math.Vector3f(16, 0, -32));
        assertEquals(new Vector2f(0.75f, 0.75f), uv);
        for (float hardness : new float[]{0f, 1f}) {
            var image = new Image(Image.Format.RGBA8, 32, 32, BufferUtils.createByteBuffer(4096), ColorSpace.Linear);
            dab.setHardness(hardness);
            dab.paint(0, image, uv, .125f, .0625f, false, 1);
            var pixel = new ColorRGBA();
            dab.manipulatePixel(image, 27, 24, pixel, false);
            assertEquals(hardness == 0 ? 0.4375f : 1f, pixel.r, 0.005f);
            dab.manipulatePixel(image, 24, 27, pixel, false);
            assertEquals(0f, pixel.r);
        }
    }

    @Test void overlappingSaturatedDabsRestoreExactBytesAtTileEdges() {
        for (var format : new Image.Format[]{Image.Format.ABGR8, Image.Format.RGBA8}) {
            var black = ColorRGBA.Black.clone();
            byte[] original = new byte[43 * 59 * 4];
            Arrays.fill(original, (byte) 201);
            var pixels = BufferUtils.createByteBuffer(original);
            var image = new Image(format, 43, 59, pixels, ColorSpace.Linear);
            var stroke = new PaintStroke();
            for (int i = 0; i < 10; i++) {
                var dab = new PaintTerrainToolAction();
                dab.setStroke(stroke);
                dab.doPaintAction(2, image, new Vector2f(.74f, .89f), true, .3f, false, .6f);
            }
            byte[] painted = new byte[original.length];
            pixels.get(0, painted);
            assertFalse(Arrays.equals(original, painted));
            byte[] actual = new byte[original.length];
            stroke.swap();
            pixels.get(0, actual);
            assertArrayEquals(original, actual);
            stroke.swap();
            pixels.get(0, actual);
            assertArrayEquals(painted, actual);
            assertEquals(black, ColorRGBA.Black);
        }
    }
}
