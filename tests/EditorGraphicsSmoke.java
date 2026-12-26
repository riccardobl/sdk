import com.jme3.app.SimpleApplication;
import com.jme3.gde.core.baselibs.EditorPanelsContext;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Geometry;
import com.jme3.scene.shape.Box;
import com.jme3.system.AppSettings;
import com.jme3.system.awt.AwtPanel;
import com.jme3.system.awt.PaintMode;
import com.jme3.util.BufferUtils;
import java.awt.EventQueue;
import java.nio.ByteBuffer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.JFrame;

/** Standalone desktop acceptance test. Requires a visible graphics session. */
public final class EditorGraphicsSmoke extends SimpleApplication {
    private final CountDownLatch initialized = new CountDownLatch(1);
    private final CountDownLatch resized = new CountDownLatch(1);
    private final CountDownLatch finished = new CountDownLatch(1);
    private JFrame window;
    private Material material;
    private int frames;
    private boolean changed;

    private EditorGraphicsSmoke() {
        super(new com.jme3.app.state.AppState[0]);
        AppSettings config = new AppSettings(true);
        config.setCustomRenderer(EditorPanelsContext.class);
        config.setFrameRate(30);
        config.setAudioRenderer(null);
        setSettings(config);
        setShowSettings(false);
        setPauseOnLostFocus(false);
    }

    @Override public void simpleInitApp() {
        material = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        material.setColor("Color", ColorRGBA.Red);
        Geometry box = new Geometry("Box", new Box(1, 1, 1));
        box.setMaterial(material);
        rootNode.attachChild(box);
        cam.setLocation(new com.jme3.math.Vector3f(0, 0, 5));
        cam.lookAt(com.jme3.math.Vector3f.ZERO, com.jme3.math.Vector3f.UNIT_Y);
        initialized.countDown();
    }

    private void open() {
        EditorPanelsContext panels = (EditorPanelsContext) getContext();
        AwtPanel panel = new AwtPanel(PaintMode.Accelerated, true);
        window = new JFrame("SDK rendering test");
        window.add(panel);
        window.setUndecorated(true);
        window.setSize(400, 300);
        window.setVisible(true);
        enqueue(() -> panels.attachMainPanel(panel, viewPort, guiViewPort));
    }

    @Override public void simpleRender(com.jme3.renderer.RenderManager manager) {
        int w = cam.getWidth(), h = cam.getHeight();
        if (w != (changed ? 600 : 400) || h != (changed ? 400 : 300) || ++frames < 5) {
            return;
        }
        ByteBuffer pixels = BufferUtils.createByteBuffer(w * h * 4);
        renderer.readFrameBuffer(null, pixels);
        int center = (w * (h / 2) + w / 2) * 4;
        int red = pixels.get(center) & 255;
        int green = pixels.get(center + 1) & 255;
        System.out.println("FRAME " + w + "x" + h + " red=" + red + " green=" + green);
        if (!changed && red > 230 && green < 20) {
            changed = true;
            frames = 0;
            material.setColor("Color", ColorRGBA.Green);
            EventQueue.invokeLater(() -> window.setSize(600, 400));
        } else if (changed && green > 230 && red < 20) {
            resized.countDown();
        }
    }

    @Override public void handleError(String message, Throwable failure) {
        System.err.println(message);
        failure.printStackTrace();
        System.exit(2);
    }

    @Override public void destroy() {
        super.destroy();
        finished.countDown();
    }

    public static void main(String[] args) throws Exception {
        EditorGraphicsSmoke app = new EditorGraphicsSmoke();
        app.start();
        try {
            if (!app.initialized.await(40, TimeUnit.SECONDS)) {
                throw new AssertionError("Context startup timed out");
            }
            EventQueue.invokeAndWait(app::open);
            if (!app.resized.await(25, TimeUnit.SECONDS)) {
                throw new AssertionError("Incorrect framebuffer or resize");
            }
        } finally {
            app.stop();
            EventQueue.invokeAndWait(() -> {
                if (app.window != null) {
                    app.window.dispose();
                }
            });
        }
        if (!app.finished.await(15, TimeUnit.SECONDS)) {
            throw new AssertionError("Context did not shut down");
        }
        System.out.println("EDITOR_GRAPHICS_OK");
        System.exit(0);
    }
}
