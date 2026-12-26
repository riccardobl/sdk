package com.jme3.gde.assetpack.project.wizards;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.netbeans.spi.project.ui.support.ProjectChooser;
import org.openide.WizardDescriptor;
import org.openide.filesystems.FileUtil;
import static org.junit.jupiter.api.Assertions.*;

class AssetPackFolderTest {
    @Test void creatingAPackPreservesTheGameProjectsFolder(@TempDir Path temp) throws Exception {
        var original = ProjectChooser.getProjectsFolder();
        var games = Files.createDirectory(temp.resolve("Games")).toRealPath().toFile();
        var pack = temp.resolve("assetpacks/Studio");
        try {
            ProjectChooser.setProjectsFolder(games);
            var template = FileUtil.createMemoryFileSystem().getRoot().createData("Pack.zip");
            try (var in = getClass().getResourceAsStream("/com/jme3/gde/assetpack/AssetPackProject.zip");
                    var out = template.getOutputStream()) {
                assertNotNull(in);
                in.transferTo(out);
            }
            var iterator = CreateProjectWizardIterator.createIterator();
            var wizard = new WizardDescriptor(iterator);
            iterator.initialize(wizard);
            wizard.putProperty("targetTemplate", template);
            wizard.putProperty("folder", pack.toString());
            for (String key : new String[]{"name", "version", "distributor", "description", "license"}) {
                wizard.putProperty(key, "Studio");
            }
            iterator.instantiate();
            assertTrue(Files.isRegularFile(pack.resolve("assetpack.xml")));
            assertEquals(games, ProjectChooser.getProjectsFolder());
        } finally {
            ProjectChooser.setProjectsFolder(original);
        }
    }
}
