package com.jme3.gde.assetbrowser;

import java.util.Locale;

/** Match all path terms and optional type and extension selectors. */
final class AssetQuery {
    private final String[] terms;

    AssetQuery(String text) {
        terms = text.strip().toLowerCase(Locale.ROOT).split("\\s+");
    }

    boolean matches(String type, String path) {
        String name = path.toLowerCase(Locale.ROOT);
        String kind = type.toLowerCase(Locale.ROOT);
        for (String term : terms) {
            if (term.startsWith("type:")) {
                String value = term.substring(5);
                if (!kind.equals(value) && !kind.equals(value + "s")) {
                    return false;
                }
            } else if (term.startsWith("ext:")) {
                if (!name.endsWith("." + term.substring(4))) {
                    return false;
                }
            } else if (!name.contains(term)) {
                return false;
            }
        }
        return true;
    }

    static int columns(int count, int rows) {
        return Math.max(1, Math.ceilDiv(count, Math.max(1, rows)));
    }
}
