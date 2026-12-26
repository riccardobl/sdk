package com.jme3.gde.templates.initializer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class InitializerProjectTest {
    @TempDir Path parent;

    private static byte[] zip(String... entries) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            for (String path : entries) {
                zip.putNextEntry(new ZipEntry(path));
                zip.write(42);
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    @Test void openProjectWithoutOverwritingExistingFiles() throws IOException {
        byte[] archive = zip("app/build.gradle.kts", "build.gradle.kts", "settings.gradle.kts",
                "gradlew", "game-assets/src/main/assets/example.txt");
        Path result = InitializerProject.extract(parent, "MyGame", archive);
        assertTrue(Files.isRegularFile(result.resolve("game-assets/src/main/assets/example.txt")));
        Files.writeString(result.resolve("settings.gradle.kts"), "saved");
        assertThrows(IOException.class, () -> InitializerProject.extract(parent, "MyGame", archive));
        assertEquals("saved", Files.readString(result.resolve("settings.gradle.kts")));
    }

    @Test void rejectInvalidArchivesAndCleanTemporaryFiles() throws IOException {
        for (String entry : new String[]{"../outside", "C:/file", "app\\file", "app/missing.gradle"}) {
            byte[] archive = zip(entry);
            assertThrows(IOException.class, () -> InitializerProject.extract(parent, "Game", archive));
        }
        try (var files = Files.list(parent)) {
            assertEquals(0, files.count());
        }
        assertFalse(InitializerProject.validName("../Game"));
        assertFalse(InitializerProject.validName("NUL"));
        assertTrue(InitializerProject.validName("Game_3-Desktop"));
    }
}
