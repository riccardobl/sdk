/*
 *  Copyright (c) 2009-2023 jMonkeyEngine
 *  All rights reserved.
 * 
 *  Redistribution and use in source and binary forms, with or without
 *  modification, are permitted provided that the following conditions are
 *  met:
 * 
 *  * Redistributions of source code must retain the above copyright
 *    notice, this list of conditions and the following disclaimer.
 * 
 *  * Redistributions in binary form must reproduce the above copyright
 *    notice, this list of conditions and the following disclaimer in the
 *    documentation and/or other materials provided with the distribution.
 * 
 *  * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *    may be used to endorse or promote products derived from this software
 *    without specific prior written permission.
 * 
 *  THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 *  "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 *  TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 *  PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 *  CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 *  EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 *  PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 *  PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 *  LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 *  NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 *  SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.gde.materials.dnd;

import com.jme3.gde.core.dnd.AssetNameHolder;
import com.jme3.gde.core.dnd.TextureDataFlavor;
import java.awt.Cursor;
import java.awt.datatransfer.Transferable;
import java.awt.dnd.DropTargetDragEvent;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.dnd.DropTargetEvent;
import java.awt.dnd.DropTargetListener;

/**
 *
 * @author rickard
 */
public class TextureDropTargetListener implements DropTargetListener {

    private static final Cursor droppableCursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR);
    private static final Cursor notDroppableCursor = Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR);

    private final TextureDropTarget rootPanel;

    public TextureDropTargetListener(TextureDropTarget rootPanel) {
        this.rootPanel = rootPanel;
    }

    @Override
    public void dragEnter(DropTargetDragEvent dtde) {
    }

    @Override
    public void dragOver(DropTargetDragEvent dtde) {
        if (!this.rootPanel.getCursor().equals(droppableCursor)) {
            this.rootPanel.setCursor(droppableCursor);
        }
    }

    @Override
    public void dropActionChanged(DropTargetDragEvent dtde) {
    }

    @Override
    public void dragExit(DropTargetEvent dte) {
        this.rootPanel.setCursor(notDroppableCursor);
    }

    @Override
    public void drop(DropTargetDropEvent dtde) {
        this.rootPanel.setCursor(Cursor.getDefaultCursor());

        if ((dtde.getSourceActions() & java.awt.dnd.DnDConstants.ACTION_COPY) == 0) {
            dtde.rejectDrop();
            return;
        }
        dtde.acceptDrop(java.awt.dnd.DnDConstants.ACTION_COPY);
        boolean success = false;
        try {
            String name = textureName(dtde.getTransferable());
            if (name != null) {
                rootPanel.setTexture("\"" + name + "\"");
                success = true;
            }
        } catch (java.awt.datatransfer.UnsupportedFlavorException | java.io.IOException ex) {
            java.util.logging.Logger.getLogger(getClass().getName()).log(java.util.logging.Level.FINE, "Texture drop", ex);
        } finally {
            dtde.dropComplete(success);
        }
    }

    static String textureName(Transferable source)
            throws java.awt.datatransfer.UnsupportedFlavorException, java.io.IOException {
        if (source.isDataFlavorSupported(TextureDataFlavor.instance)
                && source.getTransferData(TextureDataFlavor.instance) instanceof AssetNameHolder asset) {
            return asset.getAssetName();
        }
        // Both the Files and Projects views can offer a NetBeans node first.
        for (var flavor : source.getTransferDataFlavors()) {
            if (flavor.isMimeTypeEqual(java.awt.datatransfer.DataFlavor.javaJVMLocalObjectMimeType) || org.openide.nodes.Node.class.isAssignableFrom(flavor.getRepresentationClass())
                    || AssetNameHolder.class.isAssignableFrom(flavor.getRepresentationClass())) {
                if (source.getTransferData(flavor) instanceof AssetNameHolder asset) {
                    String name = asset.getAssetName();
                    if (name != null && name.matches("(?i).+\\.(png|jpe?g|bmp|tga|dds|hdr|gif|pfm|ktx2?)")) {
                        return name;
                    }
                }
            }
        }
        return null;
    }

    public interface TextureDropTarget {

        void setTexture(String texture);

        void setCursor(Cursor cursor);

        Cursor getCursor();
    }
}
