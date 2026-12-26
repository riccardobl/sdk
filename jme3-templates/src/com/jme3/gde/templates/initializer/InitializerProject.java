package com.jme3.gde.templates.initializer;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Comparator;
import java.util.zip.ZipInputStream;

/** Imports into a new directory only. Never run the supplied build or wrapper here. */
final class InitializerProject {
    static final int MAX_ARCHIVE = 32 * 1024 * 1024;
    private static final long MAX_CONTENTS = 128L * 1024 * 1024;
    private static final int MAX_ENTRIES = 4096;

    private InitializerProject() {}

    static boolean validName(String name) {
        return name != null && name.matches("[a-zA-Z][a-zA-Z0-9_-]{0,63}")
                && !name.matches("(?i)CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9]");
    }

    static Path extract(Path parent, String name, byte[] archive) throws IOException {
        if (!validName(name) || archive == null || archive.length > MAX_ARCHIVE) {
            throw new IOException("Invalid project folder name or archive size.");
        }
        Path target = parent.resolve(name);
        if (Files.exists(target)) {
            throw new IOException("Project folder already exists: " + target);
        }
        Path temp = Files.createTempDirectory(parent, ".jme-import-");
        try {
            unpack(temp, archive);
            for (String required : new String[]{"settings.gradle.kts", "build.gradle.kts", "app/build.gradle.kts"}) {
                if (!Files.isRegularFile(temp.resolve(required))) {
                    throw new IOException("Missing Initializer project file: " + required);
                }
            }
            Path wrapper = temp.resolve("gradlew");
            if (Files.isRegularFile(wrapper) && wrapper.getFileSystem().supportedFileAttributeViews().contains("posix")
                    && !wrapper.toFile().setExecutable(true, true)) {
                throw new IOException("Cannot make the Gradle wrapper executable.");
            }
            return Files.move(temp, target);
        } finally {
            if (Files.exists(temp)) {
                try (var files = Files.walk(temp)) {
                    for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
                        Files.delete(file);
                    }
                }
            }
        }
    }

    private static void unpack(Path temp, byte[] archive) throws IOException {
        long remaining = MAX_CONTENTS;
        int count = 0;
        byte[] buffer = new byte[16384];
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(archive))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                String name = entry.getName();
                if (name.isBlank() || name.contains("\\") || name.contains(":") || name.startsWith("/")
                        || name.contains("../") || name.endsWith("/..") || ++count > MAX_ENTRIES) {
                    throw new IOException("Invalid project archive entry.");
                }
                Path file = temp.resolve(name).normalize();
                if (!file.startsWith(temp) || file.equals(temp)) {
                    throw new IOException("Invalid project path.");
                }
                if (!entry.isDirectory()) {
                    Files.createDirectories(file.getParent());
                }
                try (var out = entry.isDirectory() ? java.io.OutputStream.nullOutputStream()
                        : Files.newOutputStream(file, StandardOpenOption.CREATE_NEW)) {
                    for (int n; (n = zip.read(buffer)) != -1;) {
                        remaining -= n;
                        if (remaining < 0) {
                            throw new IOException("Project exceeds the extraction limit.");
                        }
                        out.write(buffer, 0, n);
                    }
                }
            }
        }
    }
}
