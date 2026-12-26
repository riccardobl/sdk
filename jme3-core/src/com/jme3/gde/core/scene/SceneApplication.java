/*
 * Copyright (c) 2009-2026 jMonkeyEngine All rights reserved. <p/>
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * * Redistributions of source code must retain the above copyright notice,
 * this list of conditions and the following disclaimer. <p/> * Redistributions
 * in binary form must reproduce the above copyright notice, this list of
 * conditions and the following disclaimer in the documentation and/or other
 * materials provided with the distribution. <p/> * Neither the name of
 * 'jMonkeyEngine' nor the names of its contributors may be used to endorse or
 * promote products derived from this software without specific prior written
 * permission. <p/> THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND
 * CONTRIBUTORS "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT
 * NOT LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A
 * PARTICULAR PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS;
 * OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY,
 * WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR
 * OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF
 * ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.gde.core.scene;

import com.jme3.app.LegacyApplication;
import com.jme3.app.StatsView;
import com.jme3.asset.AssetManager;
import com.jme3.environment.EnvironmentCamera;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.gde.core.Installer;
import com.jme3.gde.core.assets.AssetDataObject;
import com.jme3.gde.core.scene.controller.AbstractCameraController;
import com.jme3.gde.core.scene.processors.WireProcessor;
import com.jme3.gde.core.scene.state.NormalViewState;
import com.jme3.gde.core.sceneexplorer.nodes.NodeUtility;
import com.jme3.gde.core.sceneviewer.SceneViewerTopComponent;
import com.jme3.gde.core.undoredo.SceneUndoRedoManager;
import com.jme3.gde.core.util.notify.MessageType;
import com.jme3.gde.core.util.notify.NotifyUtil;
import com.jme3.input.FlyByCamera;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.MouseAxisTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.light.LightProbe;
import com.jme3.light.PointLight;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.Spatial.CullHint;
import com.jme3.system.AppSettings;
import com.jme3.system.JmeCanvasContext;
import com.jme3.system.awt.AwtPanel;
import com.jme3.gde.core.baselibs.EditorPanelsContext;
import com.jme3.system.awt.PaintMode;
import com.jme3.util.SkyFactory;
import java.awt.Component;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.netbeans.spi.project.LookupProvider;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.NotifyDescriptor.Confirmation;
import org.openide.awt.HtmlBrowser;
import org.openide.loaders.DataObject;
import org.openide.util.Exceptions;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.NbPreferences;
import org.openide.util.lookup.Lookups;

/**
 *
 * @author normenhansen
 */
@SuppressWarnings({"unchecked", "rawtypes"})
public class SceneApplication extends LegacyApplication implements LookupProvider {

    private static final Logger logger = Logger.getLogger(SceneApplication.class.getName());
    private static boolean failMessageShown = false;
    private final ColorRGBA backgroundColor = new ColorRGBA().setAsSrgb(0.25f, 0.25f, 0.25f, 1.0f);
    private PointLight camLight;
    private static SceneApplication application;

    public static SceneApplication getApplication() {
        if (application == null) {
            application = new SceneApplication();
        }
        return application;
    }
    protected Node rootNode = new Node("Root Node") {
        @Override
        public boolean removeFromParent() {
            DialogDisplayer.getDefault().notifyLater(new NotifyDescriptor.Message("Trying to remove main RootNode!"));
            return false;
        }
    };
    protected Node guiNode = new Node("Gui Node");
    private Node statsGuiNode = new Node("Stats Gui Node");
    protected Node toolsNode = new Node("Tools Node");
    private SceneCameraController camController;
    private AbstractCameraController activeCamController = null;

    protected float secondCounter = 0.0f;
    protected BitmapText fpsText;
    protected StatsView statsView;
    protected FlyByCamera flyCam;
    protected boolean showSettings = true;
    private SceneRequest currentSceneRequest;
    private ConcurrentLinkedQueue<SceneListener> listeners = new ConcurrentLinkedQueue<>();
    private ScenePreviewProcessor previewProcessor;
    private ApplicationLogHandler logHandler = new ApplicationLogHandler();
    private WireProcessor wireProcessor;
    private String lastError = "";
    private boolean started = false;
    private boolean initFailed = false;
    private AwtPanel panel;
    private ViewPort overlayView;
    boolean useCanvas = false;
    private PhysicsPreview physicsPreview;
    private Thread thread;
    private NodeSyncAppState nodeSync;
    private FakeApplication fakeApp;
    private LightProbe pbrLightProbe;
    private Spatial pbrSky;

    public SceneApplication() {
        Logger.getLogger("com.jme3").addHandler(logHandler);
        useCanvas = !EditorPanelsContext.isMac() && "true".equals(NbPreferences.forModule(Installer.class).get("use_lwjgl_canvas", "false"));
        Logger.getLogger("com.jme3.renderer.opengl.TextureUtil").setLevel(Level.SEVERE);
        try {
            AppSettings newSetting = new AppSettings(true);
            newSetting.setFrameRate(30);
            newSetting.setGammaCorrection(true);
            if (!useCanvas) {
                newSetting.setCustomRenderer(EditorPanelsContext.class);
            }
            setSettings(newSetting);

            setPauseOnLostFocus(false);

            if (useCanvas) {
                createCanvas();
                startCanvas(true);
            }
            fakeApp = new FakeApplication(rootNode, guiNode, assetManager, cam);
            nodeSync = new NodeSyncAppState();
            stateManager.attach(nodeSync);
            if (!useCanvas) {
                start();
            }
        } catch (Exception | Error e) {
            showStartupErrorMessage(e);
        } finally {
        }
    }

    public boolean isUsingCanvas() {
        return useCanvas;
    }

    public Component getMainPanel() {
        if (useCanvas) {
            return ((JmeCanvasContext) getContext()).getCanvas();
        } else {
            if (panel == null) {
                panel = new AwtPanel(PaintMode.Accelerated, true);
                enqueue(() -> ((EditorPanelsContext) getContext()).attachMainPanel(
                        panel, viewPort, overlayView, guiViewPort));
            }
            return panel;
        }
    }

    public ViewPort getOverlayView() {
        return overlayView;
    }

    private void loadFPSText() {
        BitmapFont font = assetManager.loadFont("Interface/Fonts/Default.fnt");

        fpsText = new BitmapText(font);
        fpsText.setSize(font.getCharSet().getRenderedSize());
        fpsText.setLocalTranslation(0, fpsText.getLineHeight(), 0);
        fpsText.setText("Frames per second");
        statsGuiNode.attachChild(fpsText);
    }

    public void loadStatsView() {
        statsView = new StatsView("Statistics View", assetManager, renderer.getStatistics());
        // move it up so it appears above fps text
        statsView.setLocalTranslation(0, fpsText.getLineHeight(), 0);
        statsGuiNode.attachChild(statsView);
    }

    @Override
    public void initialize() {
        if (!initFailed) {
            try {
                super.initialize();
                thread = Thread.currentThread();
                fakeApp.setAudioRenderer(audioRenderer);
                fakeApp.startFakeApp();
                {
                    overlayView = getRenderManager().createMainView("Overlay", cam);
                    overlayView.setClearFlags(false, true, false);
                    guiViewPort.setClearFlags(false, false, false);
                }
                
                viewPort.setBackgroundColor(backgroundColor);
                //create camera controller
                camController = new SceneCameraController(cam, inputManager);
                //create preview view

                previewProcessor = new ScenePreviewProcessor();
                previewProcessor.setupPreviewView();

                camLight = new PointLight();
                camLight.setColor(ColorRGBA.White);
                guiNode.setQueueBucket(Bucket.Gui);
                guiNode.setCullHint(CullHint.Never);
                loadFPSText();
                loadStatsView();
                viewPort.attachScene(rootNode);
                viewPort.attachScene(toolsNode);
                guiViewPort.attachScene(guiNode);
                cam.setLocation(new Vector3f(0, 0, 10));
                getStateManager().attach(new EnvironmentCamera());

                wireProcessor = new WireProcessor(assetManager);

                inputManager.addMapping("MouseAxisX", new MouseAxisTrigger(MouseInput.AXIS_X, false));
                inputManager.addMapping("MouseAxisY", new MouseAxisTrigger(MouseInput.AXIS_Y, false));
                inputManager.addMapping("MouseAxisX-", new MouseAxisTrigger(MouseInput.AXIS_X, true));
                inputManager.addMapping("MouseAxisY-", new MouseAxisTrigger(MouseInput.AXIS_Y, true));
                inputManager.addMapping("MouseWheel", new MouseAxisTrigger(MouseInput.AXIS_WHEEL, false));
                inputManager.addMapping("MouseWheel-", new MouseAxisTrigger(MouseInput.AXIS_WHEEL, true));
                inputManager.addMapping("MouseButtonLeft", new MouseButtonTrigger(0));
                inputManager.addMapping("MouseButtonMiddle", new MouseButtonTrigger(2));
                inputManager.addMapping("MouseButtonRight", new MouseButtonTrigger(1));
                started = true;
            } catch (Throwable e) {
                showStartupErrorMessage(e);
                initFailed = true;
                if (fakeApp != null) {
                    fakeApp.stopFakeApp();
                }
            } finally {
            }
        }
    }

    @Override
    public void destroy() {
        fakeApp.stopFakeApp();
        initFailed = false;
        super.destroy();
    }

    @Override
    public void update() {
        if (!started) {
            try {
                runQueuedTasks();
                getStateManager().update(0);
            } catch (Exception e) {
                logger.log(Level.INFO, "Exception calling Tasks:", e);
            }
        } else {
            try {
                super.update();
                FakeApplication fakap = fakeApp;
                if (fakap != null) {
                    fakap.runQueuedFake();
                }
                float tpf = timer.getTimePerFrame();
                camLight.setPosition(cam.getLocation());
                secondCounter += tpf;
                int fps = (int) timer.getFrameRate();
                if (secondCounter >= 1.0f) {
                    fpsText.setText("Frames per second: " + fps);
                    secondCounter = 0.0f;
                }
                getStateManager().update(tpf);
                toolsNode.updateLogicalState(tpf);
                if (fakap != null) {
                    fakap.updateFake(tpf);
                    fakap.updateExternalLogicalState(rootNode, tpf);
                    fakap.updateExternalLogicalState(guiNode, tpf);
                    fakap.updateExternalGeometricState(rootNode);
                    fakap.updateExternalGeometricState(guiNode);
                } else {
                    rootNode.updateLogicalState(tpf);
                    guiNode.updateLogicalState(tpf);
                    rootNode.updateGeometricState();
                    guiNode.updateGeometricState();
                }
                toolsNode.updateGeometricState();
                if (fakap != null) {
                    fakap.renderFake();
                }
                getStateManager().render(renderManager);
                renderManager.render(tpf, context.isRenderable());
                getStateManager().postRender();
            } catch (NullPointerException e) {
                handleError("NullPointerException: " + e.getMessage(), e);
            } catch (Exception | Error e) {
                handleError(e.getMessage(), e);
            }
        }
    }

    //TODO: Lookup for Application
    @Override
    public Lookup createAdditionalLookup(Lookup baseContext) {
        return Lookups.fixed(getApplication());
    }

    //TODO: replace with Lookup functionality
    public void addSceneListener(SceneListener listener) {
        listeners.add(listener);
    }

    public void removeSceneListener(SceneListener listener) {
        listeners.remove(listener);
    }

    private void notifyOpen(final SceneRequest opened) {
        for (SceneListener sceneViewerListener : listeners) {
            sceneViewerListener.sceneOpened(opened);
        }
    }

    private void notifyClose(final SceneRequest closed) {
        for (SceneListener sceneViewerListener : listeners) {
            sceneViewerListener.sceneClosed(closed);
        }
    }

    public void notifyPreview(final PreviewRequest request) {
        java.awt.EventQueue.invokeLater(() -> {
            for (SceneListener sceneViewerListener : listeners) {
                sceneViewerListener.previewCreated(request);
            }
        });
    }

    public void createPreview(final PreviewRequest request) {
        previewProcessor.addRequest(request);
    }

    /**
     * method to display the node tree of a plugin (threadsafe)
     *
     * @param request
     */
    public void openScene(final SceneRequest request) {
        if (!started) {
            NotifyUtil.show("OpenGL context not started!", "Click here to go to troubleshooting web page.", MessageType.WARNING, lst, 0);
            return;
        }
        java.awt.EventQueue.invokeLater(() -> {
            if (!closeSceneOnEdt(currentSceneRequest, request) || request == null) {
                return;
            }
            currentSceneRequest = request;
            if (request.getDataNode() != null) {
                setCurrentFileNode(request.getDataNode());
            } else {
                setCurrentFileNode(null);
            }
            //TODO: handle this differently (no opened file)
            if (request.getRootNode() == null && request.getJmeNode() == null) {
                DataObject dobj = request.getDataObject();
                if (dobj != null) {
                    request.setJmeNode(NodeUtility.createNode(rootNode, dobj));
                } else {
                    request.setJmeNode(NodeUtility.createNode(rootNode, false));
                }
            }
            setHelpContext(request.getHelpCtx());
            setWindowTitle(request.getWindowTitle());
            if (request.getRequester() instanceof SceneApplication) {
                camController.enable();
            } else {
                camController.disable();
            }
            final AssetManager manager = request.getManager();
            request.setFakeApp(fakeApp);
            fakeApp.newAssetManager(manager);
            enqueue(() -> {
                if (manager != null) {
                    assetManager = manager;
                }
                Spatial model = request.getRootNode();
                //TODO: use FakeApp internal root node, don't handle model vs clean scene here
                if (model != null && model != rootNode) {
                    rootNode.attachChild(model);
                }
                if (request.getToolNode() != null) {
                    toolsNode.attachChild(request.getToolNode());
                }
                request.setDisplayed(true);
                return null;
            });
            notifyOpen(request);
        });
    }

    /**
     * method to close a scene displayed by a scene request (threadsafe)
     *
     * @param request
     */
    public void closeScene(final SceneRequest request) {
        java.awt.EventQueue.invokeLater(() -> closeSceneOnEdt(request, null));
    }

    private boolean closeSceneOnEdt(SceneRequest oldRequest, SceneRequest newRequest) {
        if (oldRequest == null || oldRequest != currentSceneRequest) {
            return true;
        }
        boolean leavingAsset = newRequest == null || newRequest.getDataObject() != oldRequest.getDataObject();
        if (leavingAsset && !checkSave(oldRequest)) {
            return false;
        }
        notifyClose(oldRequest);
        currentSceneRequest = null;
        if (leavingAsset) {
            if (oldRequest.getDataObject() instanceof AssetDataObject asset) {
                asset.closeAsset();
            }
            SceneUndoRedoManager manager = Lookup.getDefault().lookup(SceneUndoRedoManager.class);
            if (manager != null) {
                manager.discardAllEdits();
            }
        }
        if (newRequest == null) {
            setCurrentFileNode(null);
            setWindowTitle("OpenGL Window");
            setHelpContext(null);
        }
        if (oldRequest.getRequester() instanceof SceneApplication) {
            camController.disable();
        }
        enableCamLight(false);
        viewPort.setBackgroundColor(backgroundColor);
        //TODO: state list is not thread safe..
        fakeApp.removeCurrentStates();
        enqueue(() -> {
            stopPhysicsPreview();
            //TODO: possibly dangerous (new var is created in EDT
            if (fakeApp != null) {
                fakeApp.cleanupFakeApp();
            }
            toolsNode.detachAllChildren();
            rootNode.detachAllChildren();
            // resetCam();
            lastError = "";
            oldRequest.setDisplayed(false);
            return null;
        });
        return true;
    }

    private boolean checkSave(SceneRequest request) {
        DataObject file = request.getDataObject();
        if (file == null || !file.isModified()) {
            return true;
        }
        Confirmation prompt = new NotifyDescriptor.Confirmation(
                "Save changes to " + file.getName() + "?", "Unsaved Scene",
                NotifyDescriptor.YES_NO_CANCEL_OPTION);
        Object answer = DialogDisplayer.getDefault().notify(prompt);
        if (answer == Confirmation.NO_OPTION) {
            file.setModified(false);
            return true;
        }
        if (answer != Confirmation.YES_OPTION) {
            return false;
        }
        try {
            var save = file.getLookup().lookup(org.openide.cookies.SaveCookie.class);
            if (save == null) {
                throw new IOException("No save action is available for " + file.getName());
            }
            save.save();
            return !file.isModified();
        } catch (IOException failure) {
            DialogDisplayer.getDefault().notifyLater(new NotifyDescriptor.Message(
                    "The scene is still open. " + failure.getMessage(), NotifyDescriptor.ERROR_MESSAGE));
            return false;
        }
    }

    private void setWindowTitle(final String string) {
        SceneViewerTopComponent.findInstance().setDisplayName(string);
    }

    private void setCurrentFileNode(final org.openide.nodes.Node node) {
        if (node == null) {
            SceneViewerTopComponent.findInstance().setActivatedNodes(new org.openide.nodes.Node[]{});
            SceneViewerTopComponent.findInstance().close();
        } else {
            SceneViewerTopComponent.findInstance().setActivatedNodes(new org.openide.nodes.Node[]{node});
            SceneViewerTopComponent.findInstance().open();
            SceneViewerTopComponent.findInstance().requestVisible();
        }
    }

    private void setHelpContext(final HelpCtx helpContext) {
        if (helpContext == null) {
            SceneViewerTopComponent.findInstance().setHelpContext(new HelpCtx("com.jme3.gde.core.sceneviewer"));
        } else {
            SceneViewerTopComponent.findInstance().setHelpContext(helpContext);
        }
    }

    public void enableCamLight(final boolean enabled) {
        enqueue(() -> {
            if (enabled) {
                rootNode.removeLight(camLight);
                rootNode.addLight(camLight);
                
            } else {
                rootNode.removeLight(camLight);
            }
            enablePBRProbe(enabled);
            return null;
        });
    }

    public void enableStats(final boolean enabled) {
        enqueue(() -> {
            if (enabled) {
                guiNode.attachChild(statsGuiNode);
            } else {
                guiNode.detachChild(statsGuiNode);
            }
            return null;
        });
    }

    public void enableWireFrame(final boolean selected) {
        enqueue(() -> {
            if (selected) {
                viewPort.addProcessor(wireProcessor);
            } else {
                viewPort.removeProcessor(wireProcessor);
            }
            return null;
        });
    }
    
    private void createPbrLightProbe(final Node activeNode) {
        new Thread() {
            @Override
            public void run() {
                Spatial s = assetManager.loadModel("com/jme3/gde/core/sceneviewer/pbrenv.j3o");
                pbrLightProbe = (LightProbe)s.getLocalLightList().get(0);
                s.getLocalLightList().clear();

                enqueue(() -> {
                    activeNode.addLight(pbrLightProbe);
                    return null;
                });
            }

        }.start();
    }
    
    private void togglePbrProbe(final boolean enabled, final Node activeNode) {
        if (pbrLightProbe == null) {
            createPbrLightProbe(activeNode);
        } else {
            enqueue(() -> {
                if (enabled) {
                    activeNode.addLight(pbrLightProbe);
                } else {
                    activeNode.removeLight(pbrLightProbe);
                }
                return null;
            });
        }
    }
    

    public void enablePBRProbe(final boolean selected) {
        if (pbrLightProbe == null) {
            createPbrLightProbe(rootNode);
        } else {
            togglePbrProbe(selected, rootNode);
        }
    }
    
    private void createPbrSkyBox(final Node activeNode) {
        new Thread() {
                @Override
                public void run() {
                    pbrSky = SkyFactory.createSky(assetManager, "Textures/Sky/Path.hdr", SkyFactory.EnvMapType.EquirectMap);

                    enqueue(() -> {
                        activeNode.attachChild(pbrSky);
                        return null;
                    });
                }

            }.start();
    }
    
    private void togglePbrSkybox(final boolean selected, final Node activeNode) {
        enqueue(() -> {
            if (selected) {
                activeNode.attachChild(pbrSky);
            } else {
                pbrSky.removeFromParent();
            }
            return null;
        });
    }

    public void enablePBRSkybox(final boolean selected) {
        if (pbrSky == null) {
            createPbrSkyBox(rootNode);
        } else {
            togglePbrSkybox(selected, rootNode);
        }
    }
    
    public void enablePreviewLighting(final boolean selected) {
        if (pbrLightProbe == null) {
            createPbrLightProbe(previewProcessor.previewNode);
        } else {
            togglePbrProbe(selected, previewProcessor.previewNode);
        }
    }

    public void setPhysicsDebugVisible(boolean visible) {
        enqueue(() -> {
            if (physicsPreview != null) {
                physicsPreview.setDebugVisible(visible);
            }
        });
    }

    public void setPhysicsEnabled(boolean enabled) {
        SceneRequest request = currentSceneRequest;
        enqueue(() -> {
            if (request == null || request != currentSceneRequest || !request.isDisplayed()) {
                return;
            }
            if (!enabled) {
                stopPhysicsPreview();
            } else if (physicsPreview == null && request.getRootNode() != null
                    && request.getRootNode().getParent() == rootNode) {
                try {
                    physicsPreview = new PhysicsPreview(getStateManager(), request.getRootNode());
                } catch (RuntimeException | LinkageError failure) {
                    logger.log(Level.WARNING, "Cannot start physics preview", failure);
                    DialogDisplayer.getDefault().notifyLater(new NotifyDescriptor.Message(
                            "Cannot start physics preview. " + failure.getMessage(), NotifyDescriptor.ERROR_MESSAGE));
                }
            }
        });
    }

    private void stopPhysicsPreview() {
        if (physicsPreview != null) {
            PhysicsPreview preview = physicsPreview;
            physicsPreview = null;
            preview.close();
        }
    }

    /**
     * @return the currentSceneRequest
     */
    public SceneRequest getCurrentSceneRequest() {
        return currentSceneRequest;
    }

    @Override
    public void handleError(String msg, Throwable t) {
        if (msg == null) {
            msg = t.getMessage();
        }
        if (!started) {
            showStartupErrorMessage(t);
        } else if (lastError != null && !lastError.equals(msg)) {
            logger.log(Level.SEVERE, msg, t);
            lastError = msg;
        }
    }

    public static void showStartupErrorMessage(Throwable exception) {
        if (failMessageShown) {
            logger.log(Level.INFO, exception.getMessage(), exception);
            return;
        }
        failMessageShown = true;
        NotifyUtil.show("Error starting OpenGL context!", "Click here to go to troubleshooting web page.", MessageType.EXCEPTION, lst, 0);
        logger.log(Level.INFO, exception.getMessage(), exception);
    }

    private static final ActionListener lst = (ActionEvent e) -> {
        try {
            HtmlBrowser.URLDisplayer.getDefault().showURL(
                    URI.create("https://wiki.jmonkeyengine.org/docs/3.4/sdk/troubleshooting.html#troubleshooting-jmonkeyengine3-sdk").toURL());
        } catch (MalformedURLException ex) {
            Exceptions.printStackTrace(ex);
        }
    };

    @Override
    public RenderManager getRenderManager() {
        return renderManager;
    }

    @Override
    public ViewPort getViewPort() {
        return viewPort;
    }

    @Override
    public ViewPort getGuiViewPort() {
        return guiViewPort;
    }

    public Node getGuiNode() {
        return guiNode;
    }

    /**
     * Gets the RootNode of this Application.
     * Warning: With great Power comes great responsibility ;)
     * You shouldn't use this unless you exactly know about it's implications.
     * Adding Spatials here won't make them Serialize into the .j3o file...
     * @return
     */
    public Node getRootNode() {
        return rootNode;
    }

    public AbstractCameraController getActiveCameraController() {
        return activeCamController;
    }

    public void setActiveCameraController(AbstractCameraController activeCamController) {
        this.activeCamController = activeCamController;
    }

    public boolean isOgl() {
        return Thread.currentThread() == thread;
    }

    public boolean isAwt() {
        return java.awt.EventQueue.isDispatchThread();
    }

    public void enableNormalView(boolean selected) {
        if(selected) {
            stateManager.attach(new NormalViewState());
        } else if(stateManager.getState(NormalViewState.class) != null) {
            stateManager.detach(stateManager.getState(NormalViewState.class));
        }
    }
}
