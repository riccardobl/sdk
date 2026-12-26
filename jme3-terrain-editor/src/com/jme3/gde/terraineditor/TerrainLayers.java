package com.jme3.gde.terraineditor;

import com.jme3.material.Material;
import com.jme3.shader.VarType;

/** The shader slot determines both the texture parameters and the painted alpha channel. */
enum TerrainLayers {
    LIGHTING, PBR, ADVANCED, UNSUPPORTED;

    static TerrainLayers of(Material material) {
        if (material == null) {
            return UNSUPPORTED;
        }
        var def = material.getMaterialDef();
        var albedo = def.getMaterialParam("AlbedoMap_0");
        var array = def.getMaterialParam("AlbedoTextureArray");
        if (albedo != null && albedo.getVarType() == VarType.Int && array != null
                && array.getVarType() == VarType.TextureArray && def.getMaterialParam("UseTriPlanarMapping_0") != null) {
            return ADVANCED;
        }
        if (albedo != null && albedo.getVarType() == VarType.Texture2D
                && def.getMaterialParam("Roughness_0") != null && def.getMaterialParam("Metallic_0") != null) {
            return PBR;
        }
        return def.getMaterialParam("DiffuseMap_0_scale") != null ? LIGHTING : UNSUPPORTED;
    }

    String color(int slot) {
        return this == PBR || this == ADVANCED ? "AlbedoMap_" + slot : slot == 0 ? "DiffuseMap" : "DiffuseMap_" + slot;
    }

    String normal(int slot) {
        return slot == 0 && this == LIGHTING ? "NormalMap" : "NormalMap_" + slot;
    }

    String scale(int slot) {
        return (this == PBR || this == ADVANCED ? "AlbedoMap_" : "DiffuseMap_") + slot + "_scale";
    }

    static float parse(Object value, boolean scale) {
        float number = Float.parseFloat(String.valueOf(value));
        if (!Float.isFinite(number) || (scale ? number <= 0 : number < 0 || number > 1)) {
            throw new IllegalArgumentException();
        }
        return number;
    }
}
