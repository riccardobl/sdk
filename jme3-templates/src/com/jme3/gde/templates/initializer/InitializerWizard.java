package com.jme3.gde.templates.initializer;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.LinkedHashSet;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.*;
import javax.swing.event.ChangeListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.project.ProjectManager;
import org.netbeans.api.project.ProjectUtils;
import org.netbeans.spi.project.ui.support.ProjectChooser;
import org.openide.WizardDescriptor;
import org.openide.WizardValidationException;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.util.ChangeSupport;
import org.openide.util.HelpCtx;
import org.openide.util.RequestProcessor;

/** Finish generates the ZIP in the local WebView before extracting it into a new project. */
public final class InitializerWizard implements WizardDescriptor.ProgressInstantiatingIterator<WizardDescriptor>,
        WizardDescriptor.ExtendedAsynchronousValidatingPanel<WizardDescriptor> {
    private static final Logger LOG = Logger.getLogger(InitializerWizard.class.getName());
    private final ChangeSupport changes = new ChangeSupport(this);
    private final JPanel root = new JPanel(new BorderLayout(0, 6));
    private final CardLayout cards = new CardLayout();
    private final JPanel body = new JPanel(cards);
    private final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 0));
    private final InitializerLoading loading = new InitializerLoading();
    private final JLabel notice = new JLabel("", SwingConstants.CENTER);
    private final JPanel browser = new JPanel(new BorderLayout());
    private final JLabel status = new JLabel();
    private final JLabel destination = new JLabel();
    private final JCheckBox setup = new JCheckBox("Trust and load Gradle", !Boolean.getBoolean("jme.initializer.offline"));
    private boolean runSetup;
    private File parent;
    private volatile String name;
    private volatile byte[] archive;
    private volatile InitializerRuntime.Session view;
    private boolean generating;
    private final Timer timeout = new Timer(60000, event -> fail("Initializer did not load. Reload or import a ZIP."));
    private int revision;

    public static InitializerWizard createIterator() {
        return new InitializerWizard();
    }

    private InitializerWizard() {
        root.setName("jMonkeyEngine Initializer");
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        root.setPreferredSize(new Dimension(Math.min(1100, screen.width - 320),
                Math.min(780, screen.height - 230)));
        browser.setBackground(new java.awt.Color(0x101014));
        timeout.setRepeats(false);
        body.setBackground(browser.getBackground());
        notice.setForeground(java.awt.Color.WHITE);
        body.add(loading, "loading");
        body.add(browser, "form");
        body.add(notice, "notice");
        root.add(body, BorderLayout.CENTER);
        JButton folder = new JButton("Location…");
        JButton reload = new JButton("Reload");
        JButton open = new JButton("Import ZIP…");
        buttons.add(folder);
        buttons.add(destination);
        buttons.add(reload);
        buttons.add(open);
        root.add(buttons, BorderLayout.NORTH);
        var footer = new JPanel(new BorderLayout(8, 0));
        setup.setToolTipText("Run the generated build scripts and download missing dependencies. Clear to import offline.");
        footer.add(status);
        footer.add(setup, BorderLayout.LINE_END);
        root.add(footer, BorderLayout.SOUTH);
        folder.addActionListener(event -> {
            JFileChooser chooser = new JFileChooser(parent);
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (chooser.showOpenDialog(root) == JFileChooser.APPROVE_OPTION) {
                parent = FileUtil.normalizeFile(chooser.getSelectedFile());
                update();
            }
        });
        reload.addActionListener(event -> load());
        open.addActionListener(event -> chooseArchive());
    }

    private void load() {
        disposeBrowser();
        receive(null, null);
        setup.setVisible(true);
        cards.show(body, "loading");
        status.setText(" ");
        int request = revision;
        EventQueue.invokeLater(() -> {
            if (request != revision) {
                return;
            }
            try {
                view = InitializerRuntime.open(browser, project -> {
                    if (revision == request) {
                        timeout.stop();
                        cards.show(body, "form");
                        name = project;
                        update();
                    }
                }, message -> {
                    if (revision == request) {
                        fail(message);
                    }
                });
                timeout.restart();
            } catch (Exception | LinkageError error) {
                LOG.log(Level.WARNING, "Cannot start the Initializer WebView", error);
                fail("WebView unavailable. Reload or import an existing project ZIP.");
            }
        });
    }

    private void fail(String message) {
        LOG.log(Level.WARNING, "Cannot load bundled Initializer: {0}", message);
        disposeBrowser();
        name = null;
        archive = null;
        notice.setText("Initializer unavailable");
        cards.show(body, "notice");
        status.setText(message);
        changes.fireChange();
    }

    private void chooseArchive() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Initializer project ZIP", "zip"));
        if (chooser.showOpenDialog(root) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        disposeBrowser();
        int request = revision;
        setup.setVisible(false);
        notice.setText(file.getName());
        cards.show(body, "notice");
        receive(null, null);
        status.setText("Reading project…");
        RequestProcessor.getDefault().post(() -> {
            try (var in = Files.newInputStream(file.toPath())) {
                byte[] contents = in.readNBytes(InitializerProject.MAX_ARCHIVE + 1);
                EventQueue.invokeLater(() -> {
                    if (revision == request) {
                        receive(file.getName().replaceFirst("(?i)\\.zip$", ""), contents);
                    }
                });
            } catch (IOException ex) {
                EventQueue.invokeLater(() -> {
                    if (revision == request) {
                        status.setText("Cannot read project: " + ex.getMessage());
                    }
                });
            }
        });
    }

    private void receive(String projectName, byte[] contents) {
        name = projectName;
        archive = contents;
        update();
    }

    private void update() {
        destination.setText(parent.getAbsolutePath());
        if (generating) {
            status.setText("Generating project…");
        } else if (name == null || name.isEmpty()) {
            status.setText("Enter valid project settings and select at least one platform.");
        } else if (!InitializerProject.validName(name) || archive != null && archive.length > InitializerProject.MAX_ARCHIVE) {
            status.setText("Invalid project name or size. Choose a different project.");
        } else if (!isValid()) {
            status.setText("Folder already exists or is unavailable. Change the project name or location.");
        } else {
            status.setText("Finish to import and open " + new File(parent, name));
        }
        changes.fireChange();
    }

    @Override public boolean isValid() {
        return (view != null || archive != null) && (archive == null || archive.length <= InitializerProject.MAX_ARCHIVE)
                && InitializerProject.validName(name) && parent != null && parent.isDirectory()
                && parent.canWrite() && !new File(parent, name).exists();
    }

    @Override public void prepareValidation() {
        generating = true;
        runSetup = view != null && setup.isSelected();
        setup.setEnabled(false);
        for (var button : buttons.getComponents()) {
            button.setEnabled(false);
        }
        update();
    }

    @Override public void validate() throws WizardValidationException {
        var current = view;
        try {
            if (current != null) {
                archive = null;
                var result = current.generate().call();
                if (current != view || !result.getKey().equals(name)) {
                    throw new IOException("Project settings changed. Review them and press Finish again.");
                }
                archive = result.getValue();
            }
            if (!isValid() || archive == null) {
                throw new IOException("Check the project name, archive and destination folder.");
            }
        } catch (Exception ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            var cause = ex instanceof java.util.concurrent.ExecutionException ? ex.getCause() : ex;
            String message = cause instanceof IOException ? cause.getMessage()
                    : "Could not generate the project. Check the form and try again.";
            throw new WizardValidationException(root, message, message);
        }
    }

    @Override public void finishValidation() {
        generating = false;
        setup.setEnabled(true);
        for (var button : buttons.getComponents()) {
            button.setEnabled(true);
        }
        update();
    }

    @Override public Set<FileObject> instantiate() throws IOException {
        return instantiate(null);
    }

    @Override public Set<FileObject> instantiate(ProgressHandle handle) throws IOException {
        if (handle != null) {
            handle.start();
        }
        try {
            return importProject(handle);
        } finally {
            if (handle != null) {
                handle.finish();
            }
        }
    }

    private Set<FileObject> importProject(ProgressHandle handle) throws IOException {
        var path = InitializerProject.extract(parent.toPath(), name, archive);
        File folder = FileUtil.normalizeFile(path.toRealPath().toFile());
        FileUtil.refreshFor(folder);
        FileObject directory = FileUtil.toFileObject(folder);
        if (directory == null) {
            throw new IOException("Cannot open the imported folder: " + path);
        }
        Set<FileObject> projects = new LinkedHashSet<>();
        projects.add(directory);
        ProjectChooser.setProjectsFolder(parent);
        // Never run build scripts from a manually selected ZIP. Offline imports
        // open the root and leave its subprojects available under Sub Projects.
        if (!runSetup || view == null) {
            return projects;
        }
        if (handle != null) {
            handle.progress("Loading Gradle projects and dependencies…");
        }
        var project = ProjectManager.getDefault().findProject(directory);
        var gradle = new InitializerGradle();
        if (!gradle.prepare(project)) {
            EventQueue.invokeLater(() -> org.openide.awt.StatusDisplayer.getDefault().setStatusText(
                    "Project created. Retry the Gradle priming build from Resolve Project Problems."));
            return projects;
        }
        for (var module : ProjectUtils.getContainedProjects(project, false)) {
            var child = module.getProjectDirectory();
            if (FileUtil.isParentOf(directory, child)) {
                if (handle != null) {
                    handle.progress("Loading Gradle module " + child.getNameExt() + "…");
                }
                // Each module can still require priming after the root has loaded.
                if (!gradle.prepare(module)) {
                    EventQueue.invokeLater(() -> org.openide.awt.StatusDisplayer.getDefault().setStatusText(
                            "Project created. Open remaining modules from Sub Projects after Gradle setup."));
                    break;
                }
                projects.add(child);
            }
        }
        return projects;
    }

    private void disposeBrowser() {
        timeout.stop();
        revision++;
        if (view != null) {
            try {
                view.close();
            } catch (Exception ex) {
                LOG.log(Level.FINE, "Closing WebView", ex);
            }
            view = null;
        }
        browser.removeAll();
        browser.revalidate();
        browser.repaint();
    }

    @Override public void initialize(WizardDescriptor wizard) {
        parent = ProjectChooser.getProjectsFolder();
        load();
    }

    @Override public void uninitialize(WizardDescriptor wizard) {
        disposeBrowser();
        archive = null;
    }

    @Override public JComponent getComponent() { return root; }
    @Override public HelpCtx getHelp() { return HelpCtx.DEFAULT_HELP; }
    @Override public String name() { return root.getName(); }
    @Override public WizardDescriptor.Panel<WizardDescriptor> current() { return this; }
    @Override public boolean hasNext() { return false; }
    @Override public boolean hasPrevious() { return false; }
    @Override public void nextPanel() { throw new NoSuchElementException(); }
    @Override public void previousPanel() { throw new NoSuchElementException(); }
    @Override public void readSettings(WizardDescriptor wizard) {}
    @Override public void storeSettings(WizardDescriptor wizard) {}
    @Override public void addChangeListener(ChangeListener listener) { changes.addChangeListener(listener); }
    @Override public void removeChangeListener(ChangeListener listener) { changes.removeChangeListener(listener); }
}
