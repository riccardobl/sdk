package com.jme3.gde.templates.initializer;

import java.awt.EventQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.netbeans.api.project.Project;
import org.netbeans.spi.project.ActionProgress;
import org.netbeans.spi.project.ActionProvider;
import org.openide.filesystems.FileObject;
import org.openide.util.Lookup;
import org.openide.util.lookup.Lookups;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(10)
class InitializerGradleTest {
    private final AtomicInteger calls = new AtomicInteger();

    private Project root(boolean enabled, boolean success) {
        return new Project() {
            @Override public FileObject getProjectDirectory() { return null; }

            @Override public Lookup getLookup() {
                Project project = this;
                return Lookups.singleton(new ActionProvider() {
                    @Override public String[] getSupportedActions() { return new String[]{COMMAND_PRIME}; }

                    @Override public boolean isActionEnabled(String action, Lookup context) {
                        return enabled;
                    }

                    @Override public void invokeAction(String action, Lookup context) {
                        var progress = ActionProgress.start(context);
                        calls.incrementAndGet();
                        boolean valid = EventQueue.isDispatchThread() && COMMAND_PRIME.equals(action)
                                && context.lookup(Project.class) == project;
                        CompletableFuture.runAsync(() -> progress.finished(valid && success));
                    }
                });
            }
        };
    }

    @Test void waitsForTheRootActionToFinish() {
        assertTrue(new InitializerGradle().prepare(root(true, true)));
        assertEquals(1, calls.get());
    }

    @Test void aFailedBuildLeavesChildrenClosed() {
        assertFalse(new InitializerGradle().prepare(root(true, false)));
        assertEquals(1, calls.get());
    }

    @Test void skipsAnAlreadyLoadedBuild() {
        assertTrue(new InitializerGradle().prepare(root(false, false)));
        assertEquals(0, calls.get());
    }

    @Test void neverBlocksTheEventThread() throws Exception {
        EventQueue.invokeAndWait(() -> assertFalse(new InitializerGradle().prepare(root(true, true))));
        assertEquals(0, calls.get());
    }
}
