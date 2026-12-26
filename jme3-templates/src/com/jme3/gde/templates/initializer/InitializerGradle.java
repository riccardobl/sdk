package com.jme3.gde.templates.initializer;

import java.awt.EventQueue;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.netbeans.api.project.Project;
import org.netbeans.spi.project.ActionProgress;
import org.netbeans.spi.project.ActionProvider;
import org.openide.util.lookup.Lookups;

/** Use the native NetBeans priming action for a generated Gradle project. */
final class InitializerGradle {
    private static final Logger LOG = Logger.getLogger(InitializerGradle.class.getName());

    // Keep a single time budget for the root and all modules. On a cold cache
    // Gradle may need to download the distribution and compile Kotlin scripts.
    private final long deadline = System.nanoTime() + TimeUnit.MINUTES.toNanos(15);

    boolean prepare(Project project) {
        long remaining = deadline - System.nanoTime();
        if (project == null || remaining <= 0 || EventQueue.isDispatchThread()) {
            return false;
        }
        var result = new CompletableFuture<Boolean>();
        var progress = new ActionProgress() {
            @Override protected void started() {}
            @Override public void finished(boolean success) { result.complete(success); }
        };
        EventQueue.invokeLater(() -> {
            if (result.isDone()) {
                return;
            }
            try {
                var provider = project.getLookup().lookup(ActionProvider.class);
                var context = Lookups.fixed(project, progress);
                if (provider == null || !Arrays.asList(provider.getSupportedActions()).contains(ActionProvider.COMMAND_PRIME)) {
                    result.complete(false);
                } else if (provider.isActionEnabled(ActionProvider.COMMAND_PRIME, context)) {
                    provider.invokeAction(ActionProvider.COMMAND_PRIME, context);
                } else {
                    result.complete(true);
                }
            } catch (RuntimeException ex) {
                result.completeExceptionally(ex);
            }
        });
        try {
            return result.get(remaining, TimeUnit.NANOSECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException ex) {
            LOG.log(Level.INFO, "Gradle setup did not complete", ex);
        }
        result.cancel(false);
        return false;
    }
}
