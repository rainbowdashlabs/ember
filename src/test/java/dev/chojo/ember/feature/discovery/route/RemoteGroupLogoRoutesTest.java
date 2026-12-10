/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.discovery.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.discovery.service.RemoteGroupLogoService;
import dev.chojo.ember.feature.media.entity.MediaContent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.header;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The copy of the logo of a federation group another instance hosts, served without signing in and cached
 * like the copies of remote station logos.
 */
class RemoteGroupLogoRoutesTest {
    private static final UUID GROUP = UUID.fromString("5f0c1f5e-3f4c-4b6f-9a51-0d1e2f3a4b5c");
    private static final String FINGERPRINT = "0123456789abcdef0123456789abcdef";
    private static final String LOGO =
            PREFIX + "/public/discovery/remote/" + FINGERPRINT + "/groups/" + GROUP + "/logo";
    private static final byte[] PNG = "a kept group copy".getBytes(StandardCharsets.UTF_8);

    private RemoteGroupLogoService logos;
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        logos = mock(RemoteGroupLogoService.class);
        when(logos.read(any(), any(), anyInt())).thenReturn(Optional.empty());
        harness = RouteHarness.serving(new RemoteGroupLogoRoutes(logos));
    }

    @Test
    void theKeptCopyIsServedPubliclyCacheableAtTheSizeAskedFor() {
        when(logos.read(FINGERPRINT, GROUP, 128)).thenReturn(Optional.of(new MediaContent(PNG, "image/png")));

        var response = harness.request(client -> client.get(LOGO + "?size=128"));

        assertEquals(200, response.code());
        assertTrue(header(response, "Content-Type").startsWith("image/png"));
        assertEquals("public, max-age=3600", header(response, "Cache-Control"));
        assertEquals(new String(PNG, StandardCharsets.UTF_8), response.body().string());
    }

    @Test
    void aGroupWithoutAKeptCopyIsNotFound() {
        var response = harness.request(client -> client.get(LOGO));

        assertEquals(404, response.code());
        assertEquals(FederationRefusal.GROUP_LOGO_NOT_HERE, refusalOf(response));
    }

    @Test
    void anAddressNamingNoGroupIsRefused() {
        var response = harness.request(
                client -> client.get(PREFIX + "/public/discovery/remote/" + FINGERPRINT + "/groups/nope/logo"));

        assertEquals(GeneralRefusal.ADDRESS_NOT_AN_IDENTIFIER, refusalOf(response));
    }
}
