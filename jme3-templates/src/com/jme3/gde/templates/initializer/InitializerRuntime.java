package com.jme3.gde.templates.initializer;

import java.io.File;
import java.io.IOException;
import java.lang.module.ModuleFinder;
import java.lang.reflect.Constructor;
import java.util.Locale;
import java.util.Set;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.JPanel;
import org.openide.modules.InstalledFileLocator;
import org.openide.util.Utilities;

/** Resolve the bundled JavaFX modules only when opening the wizard. */
final class InitializerRuntime {
    private static final String MODULE = "com.jme3.gde.initializer";
    private static Constructor<?> view;

    private InitializerRuntime() {}

    record Session(AutoCloseable view, Callable<Map.Entry<String, byte[]>> generate) implements AutoCloseable {
        @Override public void close() throws Exception {
            view.close();
        }
    }

    @SuppressWarnings("unchecked")
    static synchronized Session open(JPanel container, Consumer<String> project,
            Consumer<String> status) throws ReflectiveOperationException, IOException {
        if (view == null) {
            String platform = Utilities.isMac() ? "mac" : Utilities.isWindows() ? "win" : "linux";
            String arch = System.getProperty("os.arch").toLowerCase(Locale.ROOT);
            if ("aarch64".equals(arch) || "arm64".equals(arch)) {
                platform += "-aarch64";
            }
            File bridge = InstalledFileLocator.getDefault().locate(
                    "initializer/bridge.jar", "com.jme3.gde.templates", false);
            if (bridge == null || !new File(bridge.getParentFile(), platform).isDirectory()) {
                throw new IOException("No WebView runtime for " + platform);
            }
            var finder = ModuleFinder.of(bridge.toPath(), bridge.toPath().resolveSibling(platform));
            var boot = ModuleLayer.boot();
            var config = boot.configuration().resolve(finder, ModuleFinder.of(), Set.of(MODULE));
            var layer = boot.defineModulesWithOneLoader(config, ClassLoader.getPlatformClassLoader());
            view = layer.findLoader(MODULE).loadClass(MODULE + ".InitializerView")
                    .getConstructor(JPanel.class, Consumer.class, Consumer.class);
        }
        Object instance = view.newInstance(container, project, status);
        return new Session((AutoCloseable) instance, (Callable<Map.Entry<String, byte[]>>) instance);
    }
}
