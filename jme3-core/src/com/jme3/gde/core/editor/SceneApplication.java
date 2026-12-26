package com.jme3.gde.core.editor;

import com.jme3.app.SimpleApplication;
import com.jme3.app.StatsAppState;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Node;
import com.jme3.system.AppSettings;
import com.jme3.system.awt.AwtPanel;
import com.jme3.gde.core.baselibs.EditorPanelsContext;
import com.jme3.system.awt.PaintMode;

/**
 *
 * @author normenhansen
 */
@SuppressWarnings({"unchecked", "rawtypes"})
public class SceneApplication extends SimpleApplication {

    private AwtPanel panel;
    private ViewPort overlayView;

    public SceneApplication() {
        super(new StatsAppState());
        AppSettings newSetting = new AppSettings(true);
        newSetting.setFrameRate(30);
        newSetting.setCustomRenderer(EditorPanelsContext.class);
        setSettings(newSetting);
        setPauseOnLostFocus(false);
        setShowSettings(false);
    }

    public AwtPanel getPanel() {
        if (panel == null) {
            panel = new AwtPanel(PaintMode.Accelerated);
            enqueue(() -> ((EditorPanelsContext) getContext()).attachMainPanel(panel, viewPort, guiViewPort));
        }
        return panel;
    }

    @Override
    public Node getRootNode() {
        return super.getRootNode();
    }
    
    @Override
    public void simpleInitApp() {
        overlayView = getRenderManager().createMainView("Overlay", cam);
        overlayView.setClearFlags(false, true, false);
    }

}
