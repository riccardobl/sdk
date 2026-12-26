package com.jme3.gde.initializer;

import java.awt.BorderLayout;
import java.awt.EventQueue;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javax.swing.JPanel;
import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.embed.swing.JFXPanel;
import javafx.scene.Scene;
import javafx.scene.paint.Color;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;

/** Hosts the bundled form. No Java object is exposed to page scripts. */
public final class InitializerView implements AutoCloseable, Callable<Map.Entry<String, byte[]>> {
    private static final int MAX_BYTES = 32 * 1024 * 1024;
    private final JFXPanel panel = new JFXPanel();
    private final Consumer<String> form;
    private final Consumer<String> failure;
    private InitializerSite site;
    private WebEngine engine;
    private CompletableFuture<Map.Entry<String, byte[]>> pending;
    private volatile boolean closed;

    public InitializerView(JPanel host, Consumer<String> form, Consumer<String> failure) {
        this.form = form;
        this.failure = failure;
        host.add(panel, BorderLayout.CENTER);
        host.revalidate();
        Platform.setImplicitExit(false);
        Platform.runLater(this::open);
    }

    private void open() {
        if (closed) {
            return;
        }
        try (var in = InitializerView.class.getResourceAsStream("import.js")) {
            String hook = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            site = new InitializerSite();
            WebView web = new WebView();
            Color background = Color.web("#101014");
            web.setPageFill(background);
            panel.setScene(new Scene(web, background));
            engine = web.getEngine();
            engine.setCreatePopupHandler(config -> null);
            engine.setOnStatusChanged(event -> {
                if (!closed && site.page().equals(engine.getLocation())) {
                    handle(event.getData());
                }
            });
            engine.getLoadWorker().stateProperty().addListener((observable, old, state) -> {
                if (closed) {
                    return;
                }
                if (state == Worker.State.SUCCEEDED && site.page().equals(engine.getLocation())) {
                    try {
                        engine.executeScript(hook);
                    } catch (RuntimeException ex) {
                        unavailable(ex.getMessage());
                    }
                } else if (state == Worker.State.FAILED || state == Worker.State.SUCCEEDED) {
                    unavailable("Reload or import an existing project ZIP.");
                }
            });
            engine.load(site.page());
        } catch (IOException | RuntimeException | LinkageError ex) {
            unavailable(ex.getMessage());
        }
    }

    private void unavailable(String message) {
        if (pending != null) {
            pending.completeExceptionally(new IOException(message));
        }
        EventQueue.invokeLater(() -> {
            if (!closed) {
                failure.accept("Initializer unavailable. " + message);
            }
        });
    }

    private void handle(String signal) {
        if (signal == null) {
            return;
        }
        if (signal.startsWith("jme:form:")) {
            EventQueue.invokeLater(() -> {
                if (!closed) {
                    form.accept(signal.substring("jme:form:".length()));
                }
            });
        } else if ("jme:failed".equals(signal)) {
            unavailable("Cannot read the bundled configuration.");
        } else if (pending != null && "jme:error".equals(signal)) {
            String message = (String) engine.executeScript("document.querySelector('.error-message')?.innerText || 'Cannot generate this project.'");
            pending.completeExceptionally(new IOException(message));
        } else if (pending != null && "jme:ready".equals(signal)) {
            try {
                String name = (String) engine.executeScript("window.jmeProjectName");
                String data = (String) engine.executeScript("window.jmeProjectData");
                engine.executeScript("delete window.jmeProjectData");
                if (data == null || data.length() > MAX_BYTES * 4 / 3 + 4) {
                    throw new IllegalArgumentException();
                }
                pending.complete(Map.entry(name, Base64.getDecoder().decode(data)));
            } catch (RuntimeException ex) {
                pending.completeExceptionally(new IOException("Unable to read the generated ZIP.", ex));
            }
        }
    }

    /** Called by asynchronous wizard validation, never by Swing or JavaFX. */
    @Override public Map.Entry<String, byte[]> call() throws Exception {
        var result = new CompletableFuture<Map.Entry<String, byte[]>>();
        Platform.runLater(() -> {
            if (closed || pending != null || !site.page().equals(engine.getLocation())) {
                result.completeExceptionally(new IOException("Reload the Initializer and try again."));
                return;
            }
            pending = result;
            try {
                if (!Boolean.TRUE.equals(engine.executeScript("window.jmeFinish()"))) {
                    result.completeExceptionally(new IOException("Check the project settings."));
                }
            } catch (RuntimeException ex) {
                result.completeExceptionally(ex);
            }
        });
        try {
            return result.get(60, TimeUnit.SECONDS);
        } finally {
            Platform.runLater(() -> {
                if (!closed && pending == result) {
                    pending = null;
                    engine.executeScript("window.jmeReset()");
                }
            });
        }
    }

    @Override public void close() {
        closed = true;
        Platform.runLater(() -> {
            if (pending != null) {
                pending.cancel(false);
                pending = null;
            }
            if (engine != null) {
                engine.setOnStatusChanged(null);
                engine.load(null);
                engine = null;
            }
            if (site != null) {
                site.close();
            }
            panel.setScene(null);
        });
    }
}
