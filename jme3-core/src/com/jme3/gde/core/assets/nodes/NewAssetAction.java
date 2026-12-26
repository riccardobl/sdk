package com.jme3.gde.core.assets.nodes;

import com.jme3.gde.core.icons.IconList;
import java.awt.EventQueue;
import java.awt.event.ActionEvent;
import java.io.IOException;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.Icon;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.awt.Actions;
import org.openide.cookies.OpenCookie;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;
import org.openide.util.ContextAwareAction;
import org.openide.util.RequestProcessor;
import org.openide.util.lookup.Lookups;

/** Shortcuts to the same templates that appear in File > New File. */
final class NewAssetAction extends AbstractAction {
    private final FileObject folder;
    private final String kind;
    private final String template;

    private NewAssetAction(FileObject folder, String kind, String template, Icon icon) {
        super("New " + kind + "…", icon);
        this.folder = folder;
        this.kind = kind;
        this.template = template;
    }

    static Action[] forFolder(DataObject object, Action[] original) {
        if (object == null || !object.getPrimaryFile().isFolder() || !object.getPrimaryFile().canWrite()) {
            return original;
        }
        FileObject folder = object.getPrimaryFile();
        Action[] result = new Action[original.length + 3];
        result[0] = new NewAssetAction(folder, "Scene", "Templates/Scene/Scene.j3o", IconList.node);
        result[1] = new NewAssetAction(folder, "Material", "Templates/Material/Material.j3m", IconList.material);
        System.arraycopy(original, 0, result, 3, original.length);
        return result;
    }

    @Override public void actionPerformed(ActionEvent event) {
        var input = new NotifyDescriptor.InputLine("Name in " + folder.getNameExt() + ":", "New " + kind);
        input.setInputText(kind);
        if (DialogDisplayer.getDefault().notify(input) != NotifyDescriptor.OK_OPTION) {
            return;
        }
        String name = input.getInputText().strip();
        RequestProcessor.getDefault().post(() -> {
            try {
                DataObject created = create(folder, FileUtil.getConfigFile(template), name);
                EventQueue.invokeLater(() -> open(created));
            } catch (IOException ex) {
                DialogDisplayer.getDefault().notifyLater(
                        new NotifyDescriptor.Message(ex.getMessage(), NotifyDescriptor.ERROR_MESSAGE));
            }
        });
    }

    static DataObject create(FileObject folder, FileObject source, String name) throws IOException {
        if (source == null) {
            throw new IOException("Asset template is unavailable. Check the installed editor modules.");
        }
        String ext = source.getExt();
        if (name.regionMatches(true, name.length() - ext.length() - 1, "." + ext, 0, ext.length() + 1)) {
            name = name.substring(0, name.length() - ext.length() - 1);
        }
        if (name.isBlank() || name.endsWith(".") || name.matches(".*[\\\\/:*?\"<>|\\p{Cntrl}].*")
                || name.matches("(?i)(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(\\..*)?")) {
            throw new IOException("Enter a valid file name without a path.");
        }
        if (folder.getFileObject(name, ext) != null) {
            throw new IOException(name + "." + ext + " already exists.");
        }
        // Only the asset contents belong in the project. Copying NetBeans file
        // attributes also copies the template flag and its display name.
        String base = name;
        folder.getFileSystem().runAtomicAction(() -> {
            FileObject target = folder.createData(base, ext);
            try (var in = source.getInputStream(); var out = target.getOutputStream()) {
                in.transferTo(out);
            } catch (IOException failure) {
                target.delete();
                throw failure;
            }
        });
        return DataObject.find(folder.getFileObject(base, ext));
    }

    private void open(DataObject created) {
        if ("Scene".equals(kind)) {
            Action action = Actions.forID("SceneComposer", "com.jme3.gde.scenecomposer.OpenSceneComposer");
            if (action instanceof ContextAwareAction contextual) {
                Action open = contextual.createContextAwareInstance(Lookups.singleton(created));
                if (open.isEnabled()) {
                    open.actionPerformed(new ActionEvent(created, ActionEvent.ACTION_PERFORMED, "open"));
                    return;
                }
            }
        }
        OpenCookie cookie = created.getLookup().lookup(OpenCookie.class);
        if (cookie != null) {
            cookie.open();
        }
    }
}
