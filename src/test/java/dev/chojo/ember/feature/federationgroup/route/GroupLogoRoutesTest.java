/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.federationgroup.service.GroupLogoService;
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
 * The logo of a federation group hosted here, served without signing in and cached like station logos.
 */
class GroupLogoRoutesTest {
    private static final UUID GROUP = UUID.fromString("4f0c1f5e-3f4c-4b6f-9a51-0d1e2f3a4b5c");
    private static final String LOGO = PREFIX + "/public/federation-groups/" + GROUP + "/logo";
    private static final byte[] PNG = "a group logo".getBytes(StandardCharsets.UTF_8);

    private GroupLogoService logos;
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        logos = mock(GroupLogoService.class);
        when(logos.read(any(), anyInt())).thenReturn(Optional.empty());
        harness = RouteHarness.serving(new GroupLogoRoutes(logos));
    }

    @Test
    void theLogoIsServedPubliclyCacheableAtTheSizeAskedFor() {
        when(logos.read(GROUP, 64)).thenReturn(Optional.of(new MediaContent(PNG, "image/png")));

        var response = harness.request(client -> client.get(LOGO + "?size=64"));

        assertEquals(200, response.code());
        assertTrue(header(response, "Content-Type").startsWith("image/png"));
        assertEquals("public, max-age=3600", header(response, "Cache-Control"));
        assertEquals(new String(PNG, StandardCharsets.UTF_8), response.body().string());
    }

    @Test
    void aGroupWithoutALogoToShowIsNotFound() {
        var response = harness.request(client -> client.get(LOGO));

        assertEquals(404, response.code());
        assertEquals(FederationRefusal.GROUP_LOGO_NOT_HERE, refusalOf(response));
    }

    @Test
    void anAddressNamingNoGroupIsRefused() {
        var response = harness.request(client -> client.get(PREFIX + "/public/federation-groups/nope/logo"));

        assertEquals(GeneralRefusal.ADDRESS_NOT_AN_IDENTIFIER, refusalOf(response));
    }
}
