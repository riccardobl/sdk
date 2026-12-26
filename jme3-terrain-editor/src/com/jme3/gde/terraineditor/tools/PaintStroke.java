package com.jme3.gde.terraineditor.tools;

import com.jme3.texture.Image;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/** Save each touched tile once per gesture, even if the pointer stays over it for many frames. */
final class PaintStroke {
    private static final int SIZE = 32;
    private final Map<Image, Map<Integer, byte[]>> tiles = new IdentityHashMap<>();

    void capture(Image image, int minX, int minY, int maxX, int maxY) {
        if (minX >= maxX || minY >= maxY) {
            return;
        }
        var snapshot = tiles.computeIfAbsent(image, key -> new HashMap<>());
        for (int y = minY / SIZE * SIZE; y < maxY; y += SIZE) {
            for (int x = minX / SIZE * SIZE; x < maxX; x += SIZE) {
                int start = y * image.getWidth() + x;
                snapshot.computeIfAbsent(start, offset -> exchange(image, offset, null));
            }
        }
    }

    /** Exchange rather than repaint. Saturation and byte rounding are not reversible. */
    void swap() {
        tiles.forEach((image, snapshot) -> {
            snapshot.replaceAll((start, bytes) -> exchange(image, start, bytes));
            image.setUpdateNeeded();
        });
    }

    private static byte[] exchange(Image image, int start, byte[] previous) {
        int w = image.getWidth();
        int width = Math.min(SIZE, w - start % w);
        int height = Math.min(SIZE, image.getHeight() - start / w);
        byte[] current = new byte[width * height * 4];
        var pixels = image.getData(0);
        for (int row = 0; row < height; row++) {
            int offset = (start + row * w) * 4;
            int dest = row * width * 4;
            pixels.get(offset, current, dest, width * 4);
            if (previous != null) {
                pixels.put(offset, previous, dest, width * 4);
            }
        }
        return current;
    }
}
