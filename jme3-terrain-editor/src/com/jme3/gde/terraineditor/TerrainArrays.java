package com.jme3.gde.terraineditor;

import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.texture.Image;
import com.jme3.texture.TextureArray;
import com.jme3.texture.image.ImageRaster;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** AdvancedPBRTerrain stores three independent array indices per paint channel. */
final class TerrainArrays {
    enum Channel {
        ALBEDO("AlbedoMap", "AlbedoTextureArray"),
        NORMAL("NormalMap", "NormalParallaxTextureArray"),
        PACKED("MetallicRoughnessMap", "MetallicRoughnessAoEiTextureArray");

        private final String prefix;
        private final String array;

        Channel(String prefix, String array) {
            this.prefix = prefix;
            this.array = array;
        }

        String key(int slot) { return prefix + "_" + slot; }

        int index(Material material, int slot) {
            Integer value = material.getParamValue(key(slot));
            return value == null ? -1 : value;
        }

        private Image image(Material material) {
            TextureArray texture = material.getParamValue(array);
            return texture == null ? null : texture.getImage();
        }

        int count(Material material) {
            var image = image(material);
            return image == null || image.getData() == null ? 0 : image.getData().size();
        }

        void validate(Material material, int index) {
            if (index == -1 && this != ALBEDO) {
                return;
            }
            if (index < 0 || index >= count(material)) {
                throw new IllegalArgumentException("Select an existing slice of " + array + ".");
            }
        }

        BufferedImage thumbnail(Material material, int index) {
            if (index < 0 || index >= count(material)) {
                return null;
            }
            var image = image(material);
            if (image.getData(index) == null || image.getFormat().isCompressed()) {
                return null;
            }
            try {
                var raster = ImageRaster.create(image, index);
                var result = new BufferedImage(48, 48, BufferedImage.TYPE_INT_RGB);
                var pixel = new ColorRGBA();
                for (int y = 0; y < 48; y++) {
                    int sy = (47 - y) * image.getHeight() / 48;
                    for (int x = 0; x < 48; x++) {
                        raster.getPixel(x * image.getWidth() / 48, sy, pixel);
                        result.setRGB(x, y, pixel.asIntARGB());
                    }
                }
                return result;
            } catch (UnsupportedOperationException | IllegalArgumentException unavailable) {
                // Some GPU-only formats have no CPU raster. Their indices are still editable.
                return null;
            }
        }
    }

    record Slice(int index, BufferedImage thumbnail) {
        @Override public String toString() { return index == -1 ? "None" : Integer.toString(index); }
    }

    record Row(int slot, Slice albedo, Slice normal, float scale, float roughness,
            float metallic, Slice packed, boolean triplanar) {}

    record Snapshot(List<Row> rows, int albedos, int normals, int packed) {}

    static Snapshot snapshot(Material material) {
        var rows = new ArrayList<Row>();
        for (int slot = 0; slot < 12; slot++) {
            if (material.getParam(Channel.ALBEDO.key(slot)) == null) {
                continue;
            }
            rows.add(new Row(slot, slice(material, slot, Channel.ALBEDO), slice(material, slot, Channel.NORMAL),
                    number(material, TerrainLayers.ADVANCED.scale(slot), 1f),
                    number(material, "Roughness_" + slot, 0), number(material, "Metallic_" + slot, 0),
                    slice(material, slot, Channel.PACKED),
                    Boolean.TRUE.equals(material.getParamValue("UseTriPlanarMapping_" + slot))));
        }
        return new Snapshot(List.copyOf(rows), Channel.ALBEDO.count(material),
                Channel.NORMAL.count(material), Channel.PACKED.count(material));
    }

    private static Slice slice(Material material, int slot, Channel channel) {
        var index = channel.index(material, slot);
        return new Slice(index, channel.thumbnail(material, index));
    }

    private static float number(Material material, String key, float fallback) {
        Float value = material.getParamValue(key);
        return value == null ? fallback : value;
    }

    static Channel channel(int column) {
        return switch (column) {
            case 1 -> Channel.ALBEDO;
            case 2 -> Channel.NORMAL;
            case 6 -> Channel.PACKED;
            default -> throw new IllegalArgumentException("Unknown array column.");
        };
    }

    static void setSlice(Material material, int slot, Channel channel, int index) {
        channel.validate(material, index);
        if (index < 0) {
            material.clearParam(channel.key(slot));
        } else {
            material.setInt(channel.key(slot), index);
        }
    }
}
