package com.jme3.gde.materials;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class MaterialBufferTest {
    private static final String SOURCE = """
            Material Sample : Custom.j3md {
                MaterialParameters {
                    Diffuse : 1 1 1 1 // keep this
                    Extension : 123
                }
            }
            """;

    @Test void updateOnlyTheSelectedValue() {
        String changed = EditableMaterialFile.updateEntry(SOURCE, false, "Diffuse", "0 1 0 1");
        assertEquals(SOURCE.replace("1 1 1 1", "0 1 0 1"), changed);
    }

    @Test void removeOnlyTheSelectedTexture() {
        String path = "Flip MinTrilinear \"Textures/Rock 01.png\"";
        String changed = EditableMaterialFile.updateEntry(SOURCE, false, "DiffuseMap", path);
        assertEquals(SOURCE.replace("    }", "        DiffuseMap : " + path + "\n    }"), changed);
        assertEquals(SOURCE, EditableMaterialFile.updateEntry(changed, false, "DiffuseMap", ""));
    }

    @Test void addRenderStateWithOriginalLineEndings() {
        String windows = SOURCE.replace("\n", "\r\n");
        String changed = EditableMaterialFile.updateEntry(windows, true, "Wireframe", "On");
        assertEquals(windows.substring(0, windows.lastIndexOf('}'))
                + "    AdditionalRenderState {\r\n        Wireframe On\r\n    }\r\n}\r\n", changed);
    }
}
