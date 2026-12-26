package com.jme3.gde.core.sceneexplorer.nodes.actions;

import com.jme3.material.MatParamOverride;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.AssetLinkNode;
import com.jme3.scene.Geometry;
import com.jme3.shader.VarType;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Detached values for the instance editor. Unchecked fields inherit separately on each geometry. */
record LinkedMaterial(String name, VarType type, Object initial, boolean overridden) {
    private static final List<String> COLORS = List.of("BaseColor", "Color", "Diffuse", "Ambient",
            "Specular", "Emissive", "GlowColor");
    private static final List<String> UNIT = List.of("Roughness", "Metallic", "Glossiness", "AlphaDiscardThreshold");
    private static final List<String> POSITIVE = List.of("Shininess", "EmissiveIntensity", "EmissivePower");
    private static final List<String> FLAGS = List.of("UseMaterialColors", "UseVertexColor");

    static List<LinkedMaterial> inspect(AssetLinkNode link) {
        var parameters = new LinkedHashMap<String, LinkedMaterial>();
        var conflicts = new HashSet<String>();
        link.depthFirstTraversal(spatial -> {
            if (!(spatial instanceof Geometry geometry) || geometry.getMaterial() == null) {
                return;
            }
            var material = geometry.getMaterial();
            for (var definition : material.getMaterialDef().getMaterialParams()) {
                var name = definition.getName();
                var type = definition.getVarType();
                var param = material.getParam(name);
                var value = param == null ? definition.getValue() : param.getValue();
                if (COLORS.contains(name) && type == VarType.Vector4) {
                    value = value == null ? ColorRGBA.White : value;
                } else if ((UNIT.contains(name) || POSITIVE.contains(name)) && type == VarType.Float) {
                    value = value == null ? 0f : value;
                } else if (FLAGS.contains(name) && type == VarType.Boolean) {
                    value = value == null ? false : value;
                } else {
                    conflicts.add(name);
                    continue;
                }
                if (valid(name, type, value)) {
                    parameters.putIfAbsent(name, new LinkedMaterial(name, type, copy(value), false));
                } else {
                    conflicts.add(name);
                }
            }
        });
        // Leave disabled, clearing and duplicate overrides under their original owner's control.
        for (var override : link.getLocalMatParamOverrides()) {
            var name = override.getName();
            var field = parameters.get(name);
            if (field == null || field.overridden || !override.isEnabled() || field.type != override.getVarType()
                    || !valid(name, field.type, override.getValue())) {
                conflicts.add(name);
            } else {
                parameters.put(name, new LinkedMaterial(name, field.type, copy(override.getValue()), true));
            }
        }
        parameters.keySet().removeAll(conflicts);
        var ordered = new ArrayList<LinkedMaterial>();
        for (var group : List.of(COLORS, UNIT, POSITIVE, FLAGS)) {
            for (var key : group) {
                if (parameters.containsKey(key)) {
                    ordered.add(parameters.get(key));
                }
            }
        }
        return List.copyOf(ordered);
    }

    private static Object copy(Object value) {
        return value instanceof ColorRGBA color ? color.clone() : value;
    }

    private static boolean valid(String name, VarType type, Object value) {
        return switch (type) {
            case Vector4 -> value instanceof ColorRGBA color && Float.isFinite(color.r)
                    && Float.isFinite(color.g) && Float.isFinite(color.b) && Float.isFinite(color.a);
            case Float -> value instanceof Float f && Float.isFinite(f) && f >= 0 && (!UNIT.contains(name) || f <= 1);
            case Boolean -> value instanceof Boolean;
            default -> false;
        };
    }

    void collect(Map<String, MatParamOverride> changes, boolean enabled, Object value) {
        if (!enabled) {
            if (overridden) {
                changes.put(name, null);
            }
            return;
        }
        if (!valid(name, type, value)) {
            throw new IllegalArgumentException(name + (UNIT.contains(name)
                    ? " must be between 0 and 1." : " must be a finite non-negative number."));
        }
        if (!overridden || !initial.equals(value)) {
            changes.put(name, new MatParamOverride(type, name, copy(value)));
        }
    }
}
