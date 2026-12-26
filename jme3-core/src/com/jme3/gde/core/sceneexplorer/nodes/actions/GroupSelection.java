package com.jme3.gde.core.sceneexplorer.nodes.actions;

import com.jme3.gde.core.undoredo.AbstractUndoableSceneEdit;
import com.jme3.material.Material;
import com.jme3.scene.Geometry;
import com.jme3.scene.GeometryGroupNode;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.VertexBuffer;
import com.jme3.sdk.SceneGroup;
import com.jme3.shader.VarType;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Groups siblings under an identity transform, preserving their original child order for undo. */
final class GroupSelection extends AbstractUndoableSceneEdit {
    private record Member(Geometry geometry, int index, Mesh mesh, Material material) {}
    private final Node parent;
    private final SceneGroup group;
    private final List<Member> members;
    private final Runnable refresh;

    GroupSelection(List<Geometry> selection, boolean instances, Runnable refresh) {
        if (selection.size() < 2 || selection.stream().distinct().count() != selection.size()) {
            throw new IllegalArgumentException("Select at least two geometries in the same folder.");
        }
        Geometry first = selection.getFirst();
        parent = first.getParent();
        for (Node ancestor = parent; ancestor != null; ancestor = ancestor.getParent()) {
            if (ancestor instanceof SceneGroup || ancestor instanceof GeometryGroupNode) {
                throw new IllegalArgumentException("Move objects out of their current group before grouping them.");
            }
        }
        if (parent == null || selection.stream().anyMatch(g -> g.getParent() != parent)) {
            throw new IllegalArgumentException("Select geometries with the same parent to preserve their transforms.");
        }
        for (Geometry geometry : selection) {
            if (!matches(first, geometry, instances)) {
                throw new IllegalArgumentException(instances
                        ? "Instances need equal static meshes and the same material with UseInstancing support."
                        : "Batching needs compatible static meshes with a common material and buffer layout.");
            }
        }
        String base = instances ? "InstancedNode" : "BatchNode";
        String name = base;
        for (int i = 2; parent.getChild(name) != null; i++) {
            name = base + i;
        }
        group = new SceneGroup(name, instances);
        members = selection.stream().map(g -> new Member(g, parent.getChildIndex(g), g.getMesh(), g.getMaterial()))
                .sorted(Comparator.comparingInt(Member::index)).toList();
        this.refresh = refresh;
    }

    static boolean matches(Geometry first, Geometry other, boolean instances) {
        Mesh a = first.getMesh(), b = other.getMesh();
        Material material = first.getMaterial();
        if (material == null || other.getMaterial() == null || a == null || b == null
                || first.isGrouped() || other.isGrouped() || first.getParent() != other.getParent()
                || first.getBatchHint() == Spatial.BatchHint.Never || other.getBatchHint() == Spatial.BatchHint.Never
                || a.isAnimated() || b.isAnimated() || a.hasMorphTargets() || b.hasMorphTargets()
                || first.getQueueBucket() != other.getQueueBucket() || first.getShadowMode() != other.getShadowMode()
                || !Objects.equals(material.getAssetName(), other.getMaterial().getAssetName())
                || !material.contentEquals(other.getMaterial()) || a.getMode() != b.getMode()) {
            return false;
        }
        if (instances) {
            var param = material.getMaterialDef().getMaterialParam("UseInstancing");
            if (param == null || param.getVarType() != VarType.Boolean
                    || first.getLodLevel() != other.getLodLevel()) {
                return false;
            }
        } else if (a.getMode() != Mesh.Mode.Triangles || a.getNumLodLevels() != 0 || b.getNumLodLevels() != 0) {
            return false;
        }
        if (a == b) {
            return true;
        }
        if (a.getNumLodLevels() != 0 || b.getNumLodLevels() != 0
                || a.getBufferList().size() != b.getBufferList().size()) {
            return false;
        }
        // Clipboard copies may have different Mesh objects with identical buffer data.
        for (VertexBuffer left : a.getBufferList()) {
            VertexBuffer right = b.getBuffer(left.getBufferType());
            if (right == null || left.getFormat() != right.getFormat()
                    || left.getNumComponents() != right.getNumComponents()
                    || left.getStride() != 0 || right.getStride() != 0
                    || left.getOffset() != right.getOffset() || left.isNormalized() != right.isNormalized()
                    || left.getInstanceSpan() != 0 || right.getInstanceSpan() != 0
                    || left.getData() == null || right.getData() == null
                    || (instances && !left.getDataReadOnly().rewind().equals(right.getDataReadOnly().rewind()))) {
                return false;
            }
        }
        return true;
    }

    @Override public String getPresentationName() {
        return group.isInstanced() ? "Group as instances" : "Group as batch";
    }

    @Override public void sceneRedo() {
        Member first = members.getFirst();
        for (Member member : members) {
            Geometry geometry = member.geometry();
            if (group.isInstanced()) {
                geometry.setMesh(first.mesh());
                geometry.setMaterial(first.material());
            }
            group.attachChild(geometry);
        }
        parent.attachChildAt(group, first.index());
    }

    @Override public void sceneUndo() {
        group.removeFromParent();
        for (Member member : members) {
            Geometry geometry = member.geometry();
            if (group.isInstanced()) {
                geometry.setMesh(member.mesh());
                geometry.setMaterial(member.material());
            }
            parent.attachChildAt(geometry, member.index());
        }
    }

    @Override public void awtUndo() { refresh.run(); }
    @Override public void awtRedo() { refresh.run(); }
}
