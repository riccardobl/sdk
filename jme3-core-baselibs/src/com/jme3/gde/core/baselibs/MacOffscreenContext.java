package com.jme3.gde.core.baselibs;

import com.jme3.system.AppSettings;
import com.jme3.system.lwjgl.LwjglContext;
import com.jme3.system.NanoTimer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;
import org.lwjgl.opengl.GL;
import static org.lwjgl.opengl.CGL.*;
import org.lwjgl.system.MemoryStack;

/**
 * Cocoa's event loop already belongs to AWT. A windowless CGL context can run
 * on the render thread without starting a second event loop or an SDL window.
 * jME renders into the AwtPanel framebuffer, never into a native window.
 */
public final class MacOffscreenContext extends LwjglContext implements Runnable {
    private final AtomicBoolean stopping = new AtomicBoolean();
    private final CountDownLatch ready = new CountDownLatch(1);
    private final CountDownLatch stopped = new CountDownLatch(1);
    private final Thread worker = new Thread(this, "SDK OpenGL");

    @Override
    public void create(boolean waitFor) {
        worker.start();
        if (waitFor) {
            await(ready);
        }
    }

    private static void await(CountDownLatch signal) {
        try {
            signal.await();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void destroy(boolean waitFor) {
        stopping.set(true);
        LockSupport.unpark(worker);
        if (waitFor && Thread.currentThread() != worker) {
            await(stopped);
        }
    }

    private static void check(int result) {
        if (result != 0) {
            throw new IllegalStateException(CGLErrorString(result));
        }
    }

    private static long createContext() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var format = stack.mallocPointer(1);
            var context = stack.mallocPointer(1);
            check(CGLChoosePixelFormat(stack.ints(kCGLPFAOpenGLProfile, kCGLOGLPVersion_3_2_Core,
                    kCGLPFAAccelerated, kCGLPFAColorSize, 24, 0), format, stack.mallocInt(1)));
            if (format.get(0) == 0) {
                throw new IllegalStateException("No accelerated OpenGL core profile available");
            }
            try {
                check(CGLCreateContext(format.get(0), 0, context));
                return context.get(0);
            } finally {
                CGLReleasePixelFormat(format.get(0));
            }
        }
    }

    @Override
    public void run() {
        long context = 0;
        try {
            context = createContext();
            check(CGLSetCurrentContext(context));
            settings.setRenderer(AppSettings.LWJGL_OPENGL32);
            timer = new NanoTimer();
            printContextInitInfo();
            internalCreate();
            listener.initialize();
            ready.countDown();
            try {
                while (!stopping.get()) {
                    long start = System.nanoTime();
                    listener.update();
                    renderer.postFrame();
                    int limit = settings.getFrameRate();
                    if (limit > 0) {
                        LockSupport.parkNanos(1_000_000_000L / limit - (System.nanoTime() - start));
                    }
                }
            } finally {
                listener.destroy();
            }
        } catch (RuntimeException | LinkageError error) {
            listener.handleError("macOS offscreen rendering failed", error);
        } finally {
            ready.countDown();
            try {
                if (isCreated()) {
                    internalDestroy();
                }
            } finally {
                if (context != 0) {
                    GL.setCapabilities(null);
                    CGLSetCurrentContext(0);
                    CGLReleaseContext(context);
                }
                stopped.countDown();
            }
        }
    }

    @Override protected String getCurrentVideoDriver() { return "CGL"; }
    @Override public Type getType() { return Type.OffscreenSurface; }
    @Override public int getFramebufferWidth() { return settings.getWidth(); }
    @Override public int getFramebufferHeight() { return settings.getHeight(); }
    @Override public int getWindowXPosition() { return 0; }
    @Override public int getWindowYPosition() { return 0; }
    @Override public com.jme3.system.Displays getDisplays() { return new com.jme3.system.Displays(); }
    @Override public int getPrimaryDisplay() { return 0; }
    @Override public com.jme3.input.MouseInput getMouseInput() { return null; }
    @Override public com.jme3.input.KeyInput getKeyInput() { return null; }
    @Override public com.jme3.input.JoyInput getJoyInput() { return null; }
    @Override public com.jme3.input.TouchInput getTouchInput() { return null; }
    @Override public void setTitle(String title) { }
    @Override public void setAutoFlushFrames(boolean enabled) { }
    @Override public void restart() { }
}
