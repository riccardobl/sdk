/*
 * Copyright (c) 2009-2023 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.gde.templates.utils.mavensearch;

import java.io.StringReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.xml.sax.InputSource;

/** Reads the metadata Maven Central publishes with each artifact. */
public class MavenApiVersionChecker implements MavenVersionChecker {

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build();

    @Override
    public CompletableFuture<List<String>> getAllVersions(String groupId, String artifactId) {
        return fetch(groupId, artifactId).thenApply(Metadata::versions);
    }

    @Override
    public CompletableFuture<String> getLatestVersion(String groupId, String artifactId) {
        return fetch(groupId, artifactId).thenApply(Metadata::release);
    }

    private CompletableFuture<Metadata> fetch(String groupId, String artifactId) {
        URI uri = URI.create("https://repo.maven.apache.org/maven2/"
                + groupId.replace('.', '/') + "/" + artifactId + "/maven-metadata.xml");
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10)).build();
        return CLIENT.sendAsync(request, BodyHandlers.ofString()).thenApply(response -> {
            if (response.statusCode() != 200) {
                throw new MavenVersionCheckException(uri + " returned HTTP " + response.statusCode());
            }
            return parse(response.body());
        });
    }

    record Metadata(List<String> versions, String release) {}

    static Metadata parse(String xml) {
        try {
            // NetBeans can supply an XML provider that rejects the JDK access restrictions.
            var factory = DocumentBuilderFactory.newDefaultInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            var doc = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
            var versions = new ArrayList<String>();
            var nodes = doc.getElementsByTagName("version");
            for (int i = 0; i < nodes.getLength(); i++) {
                String value = nodes.item(i).getTextContent().strip();
                if (!value.isEmpty()) {
                    versions.add(value);
                }
            }
            Collections.reverse(versions);
            var release = doc.getElementsByTagName("release").item(0);
            String latest = release == null ? null : release.getTextContent().strip();
            if (latest == null || latest.isBlank()) {
                latest = versions.isEmpty() ? null : versions.getFirst();
            }
            return new Metadata(List.copyOf(versions), latest);
        } catch (Exception ex) {
            throw new MavenVersionCheckException("Invalid Maven metadata", ex);
        }
    }
}
