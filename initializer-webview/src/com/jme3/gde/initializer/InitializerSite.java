package com.jme3.gde.initializer;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Give WebKit a local origin for ES modules and fetch. Only bundled, named assets are served. */
final class InitializerSite implements AutoCloseable {
    private static final Map<String, String> TYPES = Map.of(
            "js", "text/javascript", "css", "text/css", "html", "text/html; charset=utf-8",
            "png", "image/png", "webp", "image/webp", "zip", "application/zip", "json", "application/json");
    private final Map<String, byte[]> files = new HashMap<>();
    private final HttpServer server;
    private final String base = "/" + UUID.randomUUID() + "/";

    InitializerSite() throws IOException {
        for (String line : new String(read("initializer.sha256"), StandardCharsets.UTF_8).lines().toList()) {
            String name = line.split("\\s+", 2)[1];
            byte[] data = read("site/" + name);
            if ("index.html".equals(name)) {
                String html = new String(data, StandardCharsets.UTF_8);
                // Do not request remote fonts or the website favicon at startup.
                html = html.replaceAll("(?i)<link[^>]*https://[^>]*>", "")
                        .replace("</head>", "<style>html,body{background:#101014} "
                                + "#project-form button[type=submit],.success-message{display:none!important}</style></head>");
                data = html.getBytes(StandardCharsets.UTF_8);
            }
            files.put(base + name, data);
        }
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::serve);
        server.start();
    }

    private static byte[] read(String path) throws IOException {
        try (var stream = InitializerSite.class.getResourceAsStream(path)) {
            if (stream == null) {
                throw new IOException("Missing bundled Initializer file " + path);
            }
            return stream.readAllBytes();
        }
    }

    String page() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + base + "index.html?embed=1";
    }

    private void serve(HttpExchange exchange) throws IOException {
        try (exchange) {
            var path = exchange.getRequestURI().getRawPath();
            byte[] bytes = files.get(path);
            if (!"GET".equals(exchange.getRequestMethod()) || bytes == null) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }
            var headers = exchange.getResponseHeaders();
            headers.set("Content-Type", TYPES.get(path.substring(path.lastIndexOf('.') + 1)));
            headers.set("Cache-Control", "no-store");
            headers.set("Referrer-Policy", "no-referrer");
            String catalog = Boolean.getBoolean("jme.initializer.offline") ? "" : " https://bknd01.jmonkeyengine.org";
            headers.set("Content-Security-Policy", "default-src 'self'; style-src 'self' 'unsafe-inline'; "
                    + "img-src 'self' blob: data: https:; connect-src 'self'" + catalog
                    + "; object-src 'none'; frame-ancestors 'none'; base-uri 'none'");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }

    @Override public void close() {
        server.stop(0);
    }
}
