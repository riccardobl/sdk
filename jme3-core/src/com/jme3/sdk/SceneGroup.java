package com.jme3.sdk;

import com.jme3.export.JmeExporter;
import com.jme3.export.JmeImporter;
import com.jme3.material.Material;
import com.jme3.scene.BatchNode;
import com.jme3.scene.Geometry;
import com.jme3.scene.GeometryGroupNode;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.control.AbstractControl;
import com.jme3.scene.instancing.InstancedGeometry;
import com.jme3.scene.instancing.InstancedNode;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;
import com.jme3.shader.VarType;
import com.jme3.util.SafeArrayList;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * An editable group in a jME scene. Keep this file in the game's Java sources.
 * The SDK reads the source objects, while the game builds the render group once
 * on its first logical update after loading. This class depends only on jme3-core.
 */
public final class SceneGroup extends Node {
    /** Editor asset managers keep the original scene hierarchy for picking and undo. */
    public interface Editor {}

    private boolean instanced;
    private GeometryGroupNode rendered;
    private boolean runtime;
    private boolean rebuilding;

    public SceneGroup() {
        // Used by the binary importer.
    }

    public SceneGroup(String name, boolean instanced) {
        super(name);
        this.instanced = instanced;
    }

    public boolean isInstanced() {
        return instanced;
    }

    @Override public void read(JmeImporter importer) throws IOException {
        super.read(importer);
        instanced = importer.getCapsule(this).readBoolean("instanced", false);
        runtime = !(importer.getAssetManager() instanceof Editor);
        if (!children.isEmpty()) {
            requestRefresh();
        }
    }

    /**
     * Schedule one rebuild on the next logical update. Direct additions and removals
     * request it automatically. Call it after changing a deeper subtree or a batch hint.
     * Always make scene changes on the application's update thread.
     */
    public void requestRefresh() {
        if (runtime && !rebuilding && getControl(Refresh.class) == null) {
            addControl(new Refresh());
        }
    }

    /**
     * Release generated geometry before a material, mesh or deep hierarchy edit.
     * Compatible objects are regrouped on the next logical update.
     */
    public void beginEdit() {
        if (runtime && !rebuilding) {
            rebuilding = true;
            try {
                release();
            } finally {
                rebuilding = false;
                requestRefresh();
            }
        }
    }

    @Override public int attachChildAt(Spatial child, int index) {
        boolean added = child != null && child.getParent() != this;
        int count = super.attachChildAt(child, index);
        if (added) {
            requestRefresh();
        }
        return count;
    }

    @Override public Spatial detachChildAt(int index) {
        Spatial child = super.detachChildAt(index);
        if (child == rendered) {
            rendered = null;
        }
        requestRefresh();
        return child;
    }

    @Override public int detachChild(Spatial child) {
        if (rendered != null && child != null && child.getParent() == rendered) {
            return rendered.detachChild(child);
        }
        return super.detachChild(child);
    }

    /** Removed immediately after handling a burst of edits. No per-frame polling. */
    public static final class Refresh extends AbstractControl {
        @Override protected void controlUpdate(float tpf) {
            SceneGroup group = (SceneGroup) spatial;
            group.removeControl(this);
            group.rebuilding = true;
            try {
                group.release();
                group.prepare();
            } finally {
                group.rebuilding = false;
            }
        }

        @Override protected void controlRender(RenderManager manager, ViewPort view) {}
    }

    private static void changed(Node child) {
        if (child.getParent() instanceof SceneGroup) {
            ((SceneGroup) child.getParent()).requestRefresh();
        }
    }

    private static final class Batches extends BatchNode {
        Batches(String name) { super(name); }

        @Override public int attachChildAt(Spatial child, int index) {
            int count = super.attachChildAt(child, index);
            changed(this);
            return count;
        }

        @Override public Spatial detachChildAt(int index) {
            Spatial child = super.detachChildAt(index);
            changed(this);
            return child;
        }
    }

    private static final class Instances extends InstancedNode {
        private Map<Material, Material> sources = new IdentityHashMap<>();

        Instances(String name) { super(name); }

        @Override public void cloneFields(com.jme3.util.clone.Cloner cloner, Object original) {
            super.cloneFields(cloner, original);
            Map<Material, Material> copies = new IdentityHashMap<>();
            sources.forEach((key, value) -> copies.put(cloner.clone(key), cloner.clone(value)));
            sources = copies;
        }

        void restore(Spatial object) {
            if (object instanceof Geometry) {
                Geometry geometry = (Geometry) object;
                Material original = sources.get(geometry.getMaterial());
                if (original != null) {
                    geometry.setMaterial(original);
                }
            } else if (object instanceof Node) {
                for (Spatial child : ((Node) object).getChildren()) {
                    restore(child);
                }
            }
        }

        @Override public int attachChildAt(Spatial child, int index) {
            int count = super.attachChildAt(child, index);
            if (!(child instanceof InstancedGeometry)) {
                changed(this);
            }
            return count;
        }

        @Override public Spatial detachChildAt(int index) {
            Spatial child = super.detachChildAt(index);
            if (!(child instanceof InstancedGeometry)) {
                restore(child);
                changed(this);
            }
            return child;
        }
    }

    private boolean generated(Spatial object) {
        return object instanceof InstancedGeometry
                || (rendered instanceof BatchNode && ((BatchNode) rendered).isBatch(object));
    }

    private void release() {
        if (rendered == null) {
            return;
        }
        GeometryGroupNode previous = rendered;
        int index = getChildIndex(previous);
        for (Spatial child : new ArrayList<>(previous.getChildren())) {
            if (!generated(child)) {
                attachChildAt(child, index++);
            }
        }
        previous.removeFromParent();
    }

    // InstancedNode requires the same mesh and material objects. BatchNode compares
    // material contents. A single compatible draw cannot benefit from grouping.
    private boolean findPairs(List<Geometry> source, Map<Material, Material> shared) {
        Map<Integer, List<Geometry>> buckets = new HashMap<>();
        boolean found = false;
        for (Geometry geometry : source) {
            Material material = geometry.getMaterial();
            int hash = material.contentHashCode();
            if (instanced) {
                hash = 31 * hash + System.identityHashCode(geometry.getMesh());
                hash = 31 * hash + geometry.getLodLevel();
            }
            List<Geometry> matches = buckets.computeIfAbsent(hash, key -> new ArrayList<>());
            boolean matched = false;
            for (Geometry other : matches) {
                if (instanced && (other.getMesh() != geometry.getMesh()
                        || other.getLodLevel() != geometry.getLodLevel()
                        || !java.util.Objects.equals(material.getAssetName(), other.getMaterial().getAssetName()))) {
                    continue;
                }
                if (material.contentEquals(other.getMaterial())) {
                    // Geometry.read may load separate copies of the same .j3m.
                    shared.put(material, other.getMaterial());
                    found = true;
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                matches.add(geometry);
            }
        }
        return found;
    }

    private void prepare() {
        List<Geometry> source = new ArrayList<>();
        for (Spatial child : children) {
            if (!collect(child, source)) {
                warn("incompatible geometry or nested render group");
                return;
            }
        }
        Map<Material, Material> shared = new IdentityHashMap<>();
        if (source.size() < 2 || !findPairs(source, shared)) {
            return;
        }

        // A shared material outside this group must not acquire UseInstancing.
        Map<Geometry, Material> originals = new IdentityHashMap<>();
        Map<Material, Material> copies = new IdentityHashMap<>();
        GeometryGroupNode group = instanced ? new Instances(name) : new Batches(name);
        Spatial[] originalChildren = children.getArray().clone();
        try {
            if (instanced) {
                for (Geometry geometry : source) {
                    Material original = geometry.getMaterial();
                    Material common = shared.getOrDefault(original, original);
                    originals.put(geometry, original);
                    geometry.setMaterial(copies.computeIfAbsent(common, material -> {
                        if (material.getParam("UseInstancing") != null
                                && Boolean.TRUE.equals(material.getParam("UseInstancing").getValue())) {
                            return material;
                        }
                        Material copy = material.clone();
                        copy.setBoolean("UseInstancing", true);
                        ((Instances) group).sources.put(copy, material);
                        return copy;
                    }));
                }
            }
            for (Spatial child : originalChildren) {
                group.attachChild(child);
            }
            attachChild(group);
            if (instanced) {
                ((InstancedNode) group).instance();
            } else {
                ((BatchNode) group).batch();
            }
            rendered = group;
        } catch (RuntimeException ex) {
            group.removeFromParent();
            for (Geometry geometry : source) {
                if (geometry.isGrouped()) {
                    geometry.unassociateFromGroupNode();
                }
            }
            originals.forEach(Geometry::setMaterial);
            for (Spatial child : originalChildren) {
                attachChild(child);
            }
            warn(ex.getMessage());
        }
    }

    private boolean collect(Spatial spatial, List<Geometry> source) {
        if (spatial instanceof SceneGroup || spatial instanceof GeometryGroupNode) {
            return false;
        }
        if (spatial instanceof Node) {
            for (Spatial child : ((Node) spatial).getChildren()) {
                if (!collect(child, source)) {
                    return false;
                }
            }
        } else if (spatial instanceof Geometry && spatial.getBatchHint() != BatchHint.Never) {
            Geometry geometry = (Geometry) spatial;
            Material material = geometry.getMaterial();
            if (geometry.isGrouped() || material == null || geometry.getMesh() == null
                    || geometry.getMesh().isAnimated() || geometry.getMesh().hasMorphTargets()) {
                return false;
            }
            if (instanced && (material.getMaterialDef().getMaterialParam("UseInstancing") == null
                    || material.getMaterialDef().getMaterialParam("UseInstancing").getVarType() != VarType.Boolean)) {
                return false;
            }
            source.add(geometry);
        }
        return true;
    }

    private void warn(String reason) {
        Logger.getLogger(SceneGroup.class.getName()).warning(
                "Rendering " + name + " without grouping: " + reason);
    }

    @Override public void cloneFields(com.jme3.util.clone.Cloner cloner, Object original) {
        super.cloneFields(cloner, original);
        rendered = cloner.clone(rendered);
    }

    @Override public void write(JmeExporter exporter) throws IOException {
        SafeArrayList<Spatial> saved = children;
        var savedControls = controls;
        List<Material> temporaryFlags = new ArrayList<>();
        try {
            if (rendered != null && rendered.getParent() == this) {
                // Generated buffers and native group controls are runtime-only.
                children = new SafeArrayList<>(Spatial.class);
                for (Spatial child : saved) {
                    if (child != rendered) {
                        children.add(child);
                    } else {
                        for (Spatial object : rendered.getChildren()) {
                            if (!generated(object)) {
                                children.add(object);
                            }
                        }
                    }
                }
            }
            if (getControl(Refresh.class) != null) {
                controls = new SafeArrayList<>(com.jme3.scene.control.Control.class, savedControls);
                controls.remove(getControl(Refresh.class));
            }
            if (rendered instanceof Instances) {
                for (Material material : ((Instances) rendered).sources.keySet()) {
                    material.clearParam("UseInstancing");
                    temporaryFlags.add(material);
                }
            }
            super.write(exporter);
            exporter.getCapsule(this).write(instanced, "instanced", false);
        } finally {
            children = saved;
            controls = savedControls;
            for (Material material : temporaryFlags) {
                material.setBoolean("UseInstancing", true);
            }
        }
    }
}
