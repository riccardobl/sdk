/*
 * Copyright (c) 2009-2011 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.gde.terraineditor.tools;

import com.jme3.gde.core.sceneexplorer.nodes.AbstractSceneExplorerNode;
import com.jme3.gde.core.undoredo.AbstractUndoableSceneEdit;
import com.jme3.gde.core.undoredo.SceneUndoRedoManager;
import com.jme3.gde.terraineditor.TerrainEditorController;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.texture.Texture;
import java.util.LinkedHashSet;
import java.util.Set;
import org.openide.loaders.DataObject;
import org.openide.util.Lookup;

/**
 * Paint or erase the textures on the terrain.
 * 
 * @author Brent Owens
 */
public class PaintTerrainTool extends TerrainTool {

    private PaintStroke stroke;
    private volatile float hardness;

    public void setHardness(float value) {
        hardness = Math.max(0, Math.min(1, value));
    }
    private final Set<Texture> painted = new LinkedHashSet<>();
    private final TerrainEditorController controller;

    public PaintTerrainTool(TerrainEditorController controller) {
        this.controller = controller;
    }
    
    @Override
    public void actionPrimary(Vector3f point, int textureIndex, AbstractSceneExplorerNode rootNode, DataObject dataObject) {
        setPrimary(true);
        action(point, textureIndex, rootNode, dataObject);
    }

    @Override
    public void actionSecondary(Vector3f point, int textureIndex, AbstractSceneExplorerNode rootNode, DataObject dataObject) {
        setPrimary(false);
        action(point, textureIndex, rootNode, dataObject);
    }
    
    private void action(Vector3f point, int textureIndex, AbstractSceneExplorerNode rootNode, DataObject dataObject) {
        if (radius == 0 || weight == 0)
            return;
        
        if (stroke == null) {
            stroke = new PaintStroke();
        }
        var action = new PaintTerrainToolAction(point, radius, isPrimary() ? weight : -weight, textureIndex);
        action.setHardness(hardness);
        action.setStroke(stroke);
        action.applyTool(rootNode);
        if (action.paintedTexture() != null) {
            painted.add(action.paintedTexture());
            controller.alphaLayerChanged(action.paintedTexture());
        }
    }

    @Override
    public void actionEnded(AbstractSceneExplorerNode rootNode, DataObject dataObject) {
        PaintStroke completed = stroke;
        stroke = null;
        if (painted.isEmpty()) {
            return;
        }
        var textures = Set.copyOf(painted);
        painted.clear();
        var manager = Lookup.getDefault().lookup(SceneUndoRedoManager.class);
        if (manager != null) {
            manager.addEdit(this, new AbstractUndoableSceneEdit() {
                private void exchange() {
                    completed.swap();
                    textures.forEach(controller::alphaLayerChanged);
                }

                @Override public String getPresentationName() { return "Paint terrain"; }
                @Override public void sceneUndo() { exchange(); }
                @Override public void sceneRedo() { exchange(); }
            });
        }
    }

    public boolean isPainting() {
        return stroke != null;
    }

    @Override
    public void addMarkerPrimary(Node parent) {
        super.addMarkerPrimary(parent);
        markerPrimary.getMaterial().setColor("Color", ColorRGBA.Cyan);
    }
}
