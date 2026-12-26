package com.jme3.gde.core.undoredo;

import org.junit.jupiter.api.Test;
import org.openide.awt.UndoRedo;
import org.openide.util.lookup.Lookups;
import static org.junit.jupiter.api.Assertions.*;

class SceneUndoRedoManagerTest {
    @Test void sceneEditsCanResolveTheSharedManagerBeforeAnyWindowRequestsUndo() {
        var services = Lookups.metaInfServices(SceneUndoRedoManager.class.getClassLoader());
        var edits = services.lookup(SceneUndoRedoManager.class);
        assertNotNull(edits);
        assertSame(edits, services.lookup(UndoRedo.class));
    }
}
