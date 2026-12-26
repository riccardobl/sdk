package com.jme3.gde.core.sceneexplorer.nodes.actions;

import com.jme3.asset.AssetManager;
import com.jme3.asset.ModelKey;
import com.jme3.gde.core.undoredo.AbstractUndoableSceneEdit;
import com.jme3.material.MatParamOverride;
import com.jme3.scene.AssetLinkNode;
import com.jme3.scene.Spatial;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Only the native link and its local overrides are exported into the scene. */
final class LinkedModelEdit extends AbstractUndoableSceneEdit {
    private final AssetLinkNode link;
    private final List<MatParamOverride> before;
    private final List<MatParamOverride> after;
    private final Runnable changed;

    LinkedModelEdit(AssetLinkNode link, String parameter, MatParamOverride replacement, Runnable changed) {
        this(link, java.util.Collections.singletonMap(parameter, replacement), changed);
    }

    LinkedModelEdit(AssetLinkNode link, Map<String, MatParamOverride> changes, Runnable changed) {
        this.link = link;
        this.changed = changed;
        before = List.copyOf(link.getLocalMatParamOverrides());
        after = new ArrayList<>(before);
        after.removeIf(value -> changes.containsKey(value.getName()));
        for (var replacement : changes.values()) {
            if (replacement != null) {
                after.add(replacement);
            }
        }
    }

    private void apply(List<MatParamOverride> values) {
        link.clearMatParamOverrides();
        values.forEach(link::addMatParamOverride);
    }

    @Override public String getPresentationName() { return "Edit linked material"; }
    @Override public void sceneUndo() { apply(before); }
    @Override public void sceneRedo() { apply(after); }
    @Override public void awtUndo() { changed.run(); }
    @Override public void awtRedo() { changed.run(); }

    /** Resolve every source first. A missing file must leave the visible model intact. */
    static void reload(AssetLinkNode link, AssetManager manager) {
        var keys = List.copyOf(link.getAssetLoaderKeys());
        if (keys.isEmpty() || link.getQuantity() > keys.size()) {
            throw new IllegalStateException("Check the linked sources before reloading this node.");
        }
        var children = new ArrayList<Spatial>();
        for (ModelKey key : keys) {
            manager.deleteFromCache(key);
            var child = manager.loadAsset(key);
            if (child == null || child.getParent() != null) {
                throw new IllegalStateException("Cannot reload " + key.getName());
            }
            children.add(child);
        }
        link.detachLinkedChildren();
        // Cloned links in jME may have children but an empty internal link map.
        link.detachAllChildren();
        for (int i = 0; i < keys.size(); i++) {
            link.attachLinkedChild(children.get(i), keys.get(i));
        }
    }
}
