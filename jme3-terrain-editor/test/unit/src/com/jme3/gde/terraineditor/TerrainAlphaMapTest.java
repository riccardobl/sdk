package com.jme3.gde.terraineditor;

import com.jme3.asset.TextureKey;
import com.jme3.texture.Image;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class TerrainAlphaMapTest {
    @TempDir Path assets;

    private Texture2D texture(String name, boolean flipped) {
        var pixels = BufferUtils.createByteBuffer(8);
        pixels.order(java.nio.ByteOrder.BIG_ENDIAN).putInt(0x12345678).putInt(0x9abcdef0).flip();
        var texture = new Texture2D(new Image(Image.Format.RGBA8, 1, 2, pixels, ColorSpace.Linear));
        texture.setKey(new TextureKey(name, flipped));
        return texture;
    }

    @Test void saveSingleMapInItsOriginalOrientation() throws IOException {
        Files.createDirectory(assets.resolve("Textures"));
        for (boolean flip : new boolean[]{true, false}) {
            String name = "Textures/alpha.png";
            var map = texture(flip ? "/" + name : name, flip);
            TerrainAlphaMap.write(assets, map);
            var png = ImageIO.read(assets.resolve(name).toFile());
            assertEquals(0x78123456, png.getRGB(0, flip ? 1 : 0));
            assertEquals(0xf09abcde, png.getRGB(0, flip ? 0 : 1));
        }
    }

    @Test void reportWriteFailureAndLeaveUnrelatedFilesAlone() throws IOException {
        var other = Files.writeString(assets.resolve("other.jpg"), "keep");
        assertThrows(IOException.class, () -> TerrainAlphaMap.write(assets, texture("other.jpg", false)));
        assertThrows(IOException.class, () -> TerrainAlphaMap.write(assets, texture("missing/file.png", false)));
        assertThrows(IOException.class, () -> TerrainAlphaMap.write(assets, texture("../outside.png", false)));
        assertEquals("keep", Files.readString(other));
    }
}
