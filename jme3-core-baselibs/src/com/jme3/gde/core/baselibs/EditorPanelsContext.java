package com.jme3.gde.core.baselibs;

import com.jme3.renderer.ViewPort;
import com.jme3.system.awt.AwtPanel;
import com.jme3.system.AppSettings;
import com.jme3.system.SystemListener;
import com.jme3.system.awt.AwtPanelsContext;
import com.jme3.system.lwjgl.LwjglOffscreenBuffer;

/** AWT owns the visible viewport and its size. Only the GL surface varies by OS. */
public final class EditorPanelsContext extends AwtPanelsContext {
    public static boolean isMac() {
        return System.getProperty("os.name", "").startsWith("Mac");
    }

    @Override
    public void setSettings(AppSettings source) {
        super.setSettings(source);
        // AwtPanelsContext creates its offscreen surface through JmeDesktopSystem.
        settings.setCustomRenderer(isMac() ? MacOffscreenContext.class : OffscreenContext.class);
    }

    /**
     * Register the panel during an application update on the render thread.
     * AwtPanelsContext visits every registered panel at the end of each frame.
     * Registering on the EDT can expose a visible panel before its framebuffer
     * has been initialized, or modify the panel list while it is being read.
     */
    public void attachMainPanel(AwtPanel panel, ViewPort... views) {
        panel.attachTo(true, views);
        panels.add(panel);
        setInputSource(panel);
    }

    /** The hidden SDL window reports its own size during startup. The visible
     * AwtPanel handles component resizes, including all attached processors. */
    public static final class OffscreenContext extends LwjglOffscreenBuffer {
        @Override
        public void setSettings(AppSettings source) {
            super.setSettings(source);
            settings.setRenderer(AppSettings.LWJGL_OPENGL32);
        }

        @Override
        public void setSystemListener(SystemListener target) {
            super.setSystemListener(new SystemListener() {
                @Override public void initialize() { target.initialize(); }
                @Override public void update() { target.update(); }
                @Override public void destroy() { target.destroy(); }
                @Override public void handleError(String message, Throwable error) {
                    target.handleError(message, error);
                }
                @Override public void requestClose(boolean esc) { }
                @Override public void gainFocus() { }
                @Override public void loseFocus() { }
            });
        }
    }
}
