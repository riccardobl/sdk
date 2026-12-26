package com.jme3.gde.terraineditor;

import com.jme3.asset.TextureKey;
import com.jme3.texture.Texture;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import javax.imageio.ImageIO;
import jme3tools.converters.ImageToAwt;

/** Store the edited channels in the same orientation as the original texture. */
final class TerrainAlphaMap {
    private TerrainAlphaMap() {}

    static void write(Path folder, Texture texture) throws IOException {
        if (!(texture.getKey() instanceof TextureKey key) || key.getName() == null
                || !key.getName().toLowerCase(Locale.ROOT).endsWith(".png")) {
            throw new IOException("Terrain painting requires an alpha map backed by a PNG asset.");
        }
        Path base = folder.toRealPath();
        String name = key.getName().replaceFirst("^/+", "");
        Path file = base.resolve(name).normalize();
        if (!file.startsWith(base) || !file.getParent().toRealPath().startsWith(base) || Files.isSymbolicLink(file)) {
            throw new IOException("The alpha map must be inside the asset folder. " + key.getName());
        }
        BufferedImage image = ImageToAwt.convert(texture.getImage(), false, true, 0);
        if (key.isFlipY()) {
            int w = image.getWidth();
            int h = image.getHeight();
            int[] row = new int[w];
            int[] opposite = new int[w];
            for (int y = 0; y < h / 2; y++) {
                image.getRGB(0, y, w, 1, row, 0, w);
                image.getRGB(0, h - 1 - y, w, 1, opposite, 0, w);
                image.setRGB(0, h - 1 - y, w, 1, row, 0, w);
                image.setRGB(0, y, w, 1, opposite, 0, w);
            }
        }
        Path temp = Files.createTempFile(file.getParent(), ".terrain-", ".tmp");
        try {
            if (!ImageIO.write(image, "png", temp.toFile())) {
                throw new IOException("Cannot encode terrain alpha map " + key.getName());
            }
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
