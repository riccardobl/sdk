package com.jme3.gde.core.sceneexplorer.nodes.actions;

import com.jme3.gde.core.assets.ProjectAssetManager;
import com.jme3.sdk.SceneGroup;
import java.io.IOException;
import java.util.Arrays;
import javax.swing.JFileChooser;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;

/** Installs the jme3-core-only runtime source once, with explicit project consent. */
final class SceneGroupSupport {
    private static final String SOURCE = "com/jme3/sdk/SceneGroup.java";

    private SceneGroupSupport() {}

    static boolean ensureInstalled(DataObject scene) {
        ProjectAssetManager manager = scene == null ? null : scene.getLookup().lookup(ProjectAssetManager.class);
        if (manager == null) {
            return error("Open a scene in a game project before adding a render group.");
        }
        FileObject project = manager.getProject().getProjectDirectory();
        if (project.getNameExt().equals("assets") && project.getParent() != null) {
            project = project.getParent();
        }
        FileObject sourceRoot = null;
        for (String folder : new String[]{"app/src/main/java", "src/main/java", "src"}) {
            FileObject candidate = project.getFileObject(folder);
            if (candidate != null && candidate.isFolder()) {
                sourceRoot = candidate;
                break;
            }
        }
        if (sourceRoot == null) {
            JFileChooser chooser = new JFileChooser(FileUtil.toFile(project));
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            chooser.setDialogTitle("Choose the game's Java source folder");
            if (chooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) {
                return false;
            }
            sourceRoot = FileUtil.toFileObject(FileUtil.normalizeFile(chooser.getSelectedFile()));
        }
        if (sourceRoot == null) {
            return error("The selected Java source folder is unavailable.");
        }
        try (var in = SceneGroup.class.getResourceAsStream("SceneGroup.template")) {
            if (in == null) {
                return error("The SceneGroup source is missing from this SDK installation.");
            }
            byte[] source = in.readAllBytes();
            FileObject existing = sourceRoot.getFileObject(SOURCE);
            if (existing != null) {
                if (Arrays.equals(existing.asBytes(), source)) {
                    return true;
                }
                return error("SceneGroup.java already exists with different content. No files were changed.");
            }
            String message = "This scene needs a Java class to build render groups when the game loads it.\n"
                    + "Add " + sourceRoot.getPath() + "/" + SOURCE + "?\n"
                    + "Keep this source in projects that use the scene. It only requires jme3-core.";
            if (DialogDisplayer.getDefault().notify(new NotifyDescriptor.Confirmation(message,
                    "Add scene group support", NotifyDescriptor.YES_NO_OPTION)) != NotifyDescriptor.YES_OPTION) {
                return false;
            }
            FileObject folder = FileUtil.createFolder(sourceRoot, "com/jme3/sdk");
            FileObject file = folder.createData("SceneGroup.java");
            try (var out = file.getOutputStream()) {
                out.write(source);
            }
            return true;
        } catch (IOException ex) {
            return error("Cannot install scene group support: " + ex.getMessage());
        }
    }

    private static boolean error(String message) {
        DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(message, NotifyDescriptor.ERROR_MESSAGE));
        return false;
    }
}
