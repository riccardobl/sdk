package com.jme3.gde.assetbrowser;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class AssetQueryTest {
    @Test void combineTermsAndSelectorsAcrossFolders() {
        var query = new AssetQuery(" TYPE:model   ship ext:GLB fleet ");
        assertTrue(query.matches("Models", "Fleet/Ship.v2.glb"));
        assertFalse(query.matches("Models", "Fleet/Ship.v2.j3o"));
        assertFalse(query.matches("Textures", "Fleet/Ship.v2.glb"));
        assertFalse(query.matches("Models", "Fleet/Island.glb"));
        assertTrue(new AssetQuery("").matches("Materials", "Mat/Light.j3m"));
        assertTrue(new AssetQuery("type:material").matches("Materials", "Mat/Light.j3m"));
    }

    @Test void keepPartialRowsAndHandleCollapsedPanels() {
        assertEquals(1, AssetQuery.columns(0, 0));
        assertEquals(3, AssetQuery.columns(3, 0));
        assertEquals(2, AssetQuery.columns(4, 2));
        assertEquals(3, AssetQuery.columns(5, 2));
    }
}
