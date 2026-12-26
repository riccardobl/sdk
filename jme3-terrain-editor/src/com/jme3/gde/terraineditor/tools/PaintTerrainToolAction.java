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
import com.jme3.material.MatParam;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.terrain.Terrain;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import java.nio.ByteBuffer;

/**
 * Paint or erase the texture at the specified location.
 * 
 * @author Brent Owens
 */
public class PaintTerrainToolAction extends AbstractTerrainToolAction {
    
    private Vector3f worldLoc;
    private float radius;
    private float hardness;

    void setHardness(float hardness) {
        this.hardness = hardness;
    }
    private float weight;
    private int selectedTextureIndex;
    private Texture painted;
    private PaintStroke stroke = new PaintStroke();

    void setStroke(PaintStroke stroke) {
        this.stroke = stroke;
    }


    Texture paintedTexture() {
        return painted;
    }
    
    public PaintTerrainToolAction() {}
    
    public PaintTerrainToolAction(Vector3f markerLocation, float radius, float weight, int selectedTextureIndex) {
        this.worldLoc = markerLocation.clone();
        this.radius = radius;
        this.weight = weight;
        this.selectedTextureIndex = selectedTextureIndex;
        name = "Paint terrain";
    }
    
    public Object applyTool(AbstractSceneExplorerNode rootNode) {
        return doApplyTool(rootNode);
    }
    
    @Override
    protected Object doApplyTool(AbstractSceneExplorerNode rootNode) {
        Terrain terrain = getTerrain(rootNode.getLookup().lookup(Node.class));
        if (terrain == null)
            return null;
        Node terrainNode = getTerrainNode(rootNode.getLookup().lookup(Node.class));
        paintTexture(terrain, worldLoc.subtract(terrainNode.getWorldTranslation()), radius, weight, selectedTextureIndex);
        return terrain;
    }
    
    @Override
    protected void doUndoTool(AbstractSceneExplorerNode rootNode, Object undoObject) {
        if (undoObject == null)
            return;
        stroke.swap();
    }
    
    public void paintTexture(Terrain terrain, Vector3f markerLocation, float toolRadius, float toolWeight, int selectedTextureIndex) {
        if (selectedTextureIndex < 0 || markerLocation == null)
            return;
        
        int alphaIdx = selectedTextureIndex/4; // 4 = rgba = 4 textures
        Texture tex = getAlphaTexture(terrain, alphaIdx);
        if (tex == null || tex.getImage() == null) {
            return;
        }
        var scale = ((Node) terrain).getWorldScale();
        if (scale.x == 0 || scale.z == 0 || toolRadius <= 0 || toolWeight == 0) {
            return;
        }
        painted = tex;
        float size = terrain.getTerrainSize() - 1;
        var uv = getPointPercentagePosition(terrain, markerLocation);
        paint(selectedTextureIndex % 4, tex.getImage(), uv, toolRadius / (size * Math.abs(scale.x)),
                toolRadius / (size * Math.abs(scale.z)), toolWeight < 0, Math.abs(toolWeight));
        tex.getImage().setUpdateNeeded();
    }

    /** The input is a world-space offset from the center of the terrain. */
    public Vector2f getPointPercentagePosition(Terrain terrain, Vector3f worldLoc) {
        var node = (Node) terrain;
        var local = node.getWorldRotation().inverse().mult(worldLoc).divideLocal(node.getWorldScale());
        float size = terrain.getTerrainSize() - 1;
        return new Vector2f(0.5f + local.x / size, 0.5f - local.z / size);
    }

    private Texture getAlphaTexture(Terrain terrain, int alphaLayer) {
        if (terrain == null)
            return null;
        MatParam matParam = null;
        if (alphaLayer == 0)
            matParam = terrain.getMaterial(null).getParam("AlphaMap");
        else if(alphaLayer == 1)
            matParam = terrain.getMaterial(null).getParam("AlphaMap_1");
        else if(alphaLayer == 2)
            matParam = terrain.getMaterial(null).getParam("AlphaMap_2");
        
        if (matParam == null || matParam.getValue() == null) {
            return null;
        }
        Texture tex = (Texture) matParam.getValue();
        return tex;
    }
    
    protected void doPaintAction(int channel, Image image, Vector2f uv, boolean dragged, float radius,
            boolean erase, float weight) {
        paint(channel, image, uv, radius, radius, erase, weight);
    }

    void paint(int texIndex, Image image, Vector2f uv, float radiusX, float radiusY, boolean erase, float weight) {
        ColorRGBA color = new ColorRGBA();
        int width = image.getWidth();
        int height = image.getHeight();
        int minx = Math.max(0, (int) ((uv.x - radiusX) * width));
        int maxx = Math.min(width, (int) Math.ceil((uv.x + radiusX) * width));
        int miny = Math.max(0, (int) ((uv.y - radiusY) * height));
        int maxy = Math.min(height, (int) Math.ceil((uv.y + radiusY) * height));
        if (minx >= maxx || miny >= maxy) {
            return;
        }
        if (image.getFormat() != Image.Format.ABGR8 && image.getFormat() != Image.Format.RGBA8) {
            throw new IllegalArgumentException("Painting requires an ABGR8 or RGBA8 alpha map.");
        }
        stroke.capture(image, minx, miny, maxx, maxy);
        float core = hardness * hardness;
        for (int y = miny; y < maxy; y++) {
            float dy = ((float) y / height - uv.y) / radiusY;
            for (int x = minx; x < maxx; x++) {
                float dx = ((float) x / width - uv.x) / radiusX;
                float distance = dx * dx + dy * dy;
                if (distance < 1f) {
                    manipulatePixel(image, x, y, color, false);
                    float intensity = distance <= core ? weight : weight * (1f - distance) / (1f - core);
                    if (erase) {
                        switch (texIndex) {
                            case 0:
                                color.r -= intensity; break;
                            case 1:
                                color.g -= intensity; break;
                            case 2:
                                color.b -= intensity; break;
                            case 3:
                                color.a -= intensity; break;
                        }
                    } else {
                        switch (texIndex) {
                            case 0:
                                color.r += intensity; break;
                            case 1:
                                color.g += intensity; break;
                            case 2:
                                color.b += intensity; break;
                            case 3:
                                color.a += intensity; break;
                        }
                    }
                    color.clamp();

                    manipulatePixel(image, x, y, color, true); // set the new color
                }

            }
        }

        image.getData(0).rewind();
    }
    
    /**
     * We are only using RGBA8 images for alpha textures right now.
     * @param image to get/set the color on
     * @param x location
     * @param y location
     * @param color color to get/set
     * @param write to write the color or not
     */
    public void manipulatePixel(Image image, int x, int y, ColorRGBA color, boolean write){
        ByteBuffer buf = image.getData(0);
        int width = image.getWidth();

        int position = (y * width + x) * 4;

        if ( position> buf.capacity()-1 || position<0 )
            return;
        
        if (write) {
            switch (image.getFormat()){
                case RGBA8:
                    buf.position( position );
                    buf.put(float2byte(color.r))
                       .put(float2byte(color.g))
                       .put(float2byte(color.b))
                       .put(float2byte(color.a));
                    return;
                 case ABGR8:
                    buf.position( position );
                    buf.put(float2byte(color.a))
                       .put(float2byte(color.b))
                       .put(float2byte(color.g))
                       .put(float2byte(color.r));
                    return;
                default:
                    throw new UnsupportedOperationException("Image format: "+image.getFormat());
            }
        } else {
            switch (image.getFormat()){
                case RGBA8:
                    buf.position( position );
                    color.set(byte2float(buf.get()), byte2float(buf.get()), byte2float(buf.get()), byte2float(buf.get()));
                    return;
                case ABGR8:
                    buf.position( position );
                    float a = byte2float(buf.get());
                    float b = byte2float(buf.get());
                    float g = byte2float(buf.get());
                    float r = byte2float(buf.get());
                    color.set(r,g,b,a);
                    return;
                default:
                    throw new UnsupportedOperationException("Image format: "+image.getFormat());
            }
        }
        
    }

    private float byte2float(byte b){
        return ((float)(b & 0xFF)) / 255f;
    }

    private byte float2byte(float f){
        return (byte) (f * 255f);
    }
}
