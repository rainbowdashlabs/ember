/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.ProductList;
import dev.chojo.ember.feature.lending.service.GuestRentalService;
import dev.chojo.ember.feature.lending.service.PublicCatalogService;
import dev.chojo.ember.feature.lending.service.PublicRentalRateLimiter;
import dev.chojo.ember.feature.lending.service.PublicRentalService;
import dev.chojo.ember.feature.lending.service.RentalAgreements;
import dev.chojo.ember.feature.lending.service.RentalAgreements.GuestAgreementView;
import dev.chojo.ember.feature.lending.service.RentalAgreements.GuestSigning;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PublicRentalRoutesTest {

    /**
     * The rental answers anyone without a login, for an open station only, and holds back a caller who asks for
     * availability too often.
     */
    @Test
    void theRentalAnswersWithoutALoginForAnOpenStationOnly() {
        var catalog = mock(PublicCatalogService.class);
        when(catalog.openStation("verein")).thenReturn(3);
        when(catalog.openStation("closed")).thenThrow(FederationRefusal.LENDING_RENTAL_NOT_OPEN.raise());
        when(catalog.products(eq(3), any(), any(), any())).thenReturn(new ProductList(List.of(), null));
        when(catalog.availability(eq(3), any(), any(), anyString())).thenReturn(List.of());
        var limiter = mock(PublicRentalRateLimiter.class);
        when(limiter.tryAvailability(anyString())).thenReturn(Optional.empty(), Optional.of(30L));
        var harness = RouteHarness.serving(new PublicRentalRoutes(
                catalog,
                limiter,
                mock(PublicRentalService.class),
                mock(GuestRentalService.class),
                mock(RentalAgreements.class)));

        harness.run((server, client) -> {
            assertEquals(
                    200,
                    client.get(PREFIX + "/public/station/verein/rental/products")
                            .code());
            var closed = client.get(PREFIX + "/public/station/closed/rental/products");
            assertEquals(404, closed.code());
            assertEquals(FederationRefusal.LENDING_RENTAL_NOT_OPEN, refusalOf(closed));
            assertEquals(
                    FederationRefusal.LENDING_RENTAL_NOT_OPEN,
                    refusalOf(client.get(PREFIX + "/public/station/closed/rental/products/4")));

            String availability =
                    PREFIX + "/public/station/verein/rental/availability?from=2030-06-01&to=2030-06-02&lines=art-1:1";
            assertEquals(200, client.get(availability).code());
            var limited = client.get(availability);
            assertEquals(429, limited.code());
            assertEquals(GeneralRefusal.REQUESTS_TOO_OFTEN, refusalOf(limited));
        });
        verify(catalog, never()).products(eq(4), any(), any(), any());
    }

    /** The page server reads the allowlist of an open station; a closed one answers as unknown. */
    @Test
    void theEmbedAllowlistIsReadForAnOpenStationOnly() {
        var catalog = mock(PublicCatalogService.class);
        when(catalog.openStation("verein")).thenReturn(3);
        when(catalog.openStation("closed")).thenThrow(FederationRefusal.LENDING_RENTAL_NOT_OPEN.raise());
        when(catalog.embedOrigins(3)).thenReturn(List.of("https://verein.example"));
        var harness = RouteHarness.serving(new PublicRentalRoutes(
                catalog,
                mock(PublicRentalRateLimiter.class),
                mock(PublicRentalService.class),
                mock(GuestRentalService.class),
                mock(RentalAgreements.class)));

        harness.run((server, client) -> {
            var open = client.get(PREFIX + "/public/station/verein/rental/embed-origins");
            assertEquals(200, open.code());
            assertEquals(
                    "https://verein.example", json(open).path("origins").get(0).asString());
            var closed = client.get(PREFIX + "/public/station/closed/rental/embed-origins");
            assertEquals(404, closed.code());
            assertEquals(FederationRefusal.LENDING_RENTAL_NOT_OPEN, refusalOf(closed));
        });
    }

    /**
     * A guest's request is taken without a login and answered with 202 whatever was kept; the confirmation goes by
     * the link's token alone, and a caller confirming too often is held back.
     */
    @Test
    void aRequestIsTakenAndConfirmedWithoutALogin() {
        var catalog = mock(PublicCatalogService.class);
        when(catalog.openStation("verein")).thenReturn(3);
        var requests = mock(PublicRentalService.class);
        var limiter = mock(PublicRentalRateLimiter.class);
        when(limiter.tryRequest(anyString(), anyInt())).thenReturn(Optional.empty());
        when(limiter.tryConfirm(anyString())).thenReturn(Optional.empty(), Optional.of(60L));
        var harness = RouteHarness.serving(new PublicRentalRoutes(
                catalog, limiter, requests, mock(GuestRentalService.class), mock(RentalAgreements.class)));

        harness.run((server, client) -> {
            var sent = client.post(
                    PREFIX + "/public/station/verein/rental/requests",
                    body("{\"name\": \"Erika\", \"lines\": [{\"target\": \"art-1\", \"quantity\": 2}]}"));
            assertEquals(202, sent.code());
            assertEquals(
                    204,
                    client.post(PREFIX + "/public/rental/abc/confirmed", body("{}"))
                            .code());
            assertEquals(
                    429,
                    client.post(PREFIX + "/public/rental/abc/confirmed", body("{}"))
                            .code());
        });
        verify(requests).request(eq(3), any(), anyString());
        verify(requests).confirm("abc");
    }

    /** The real limiter admits a first availability read, so the route does not refuse by default. */
    @Test
    void theLimiterAdmitsAFirstRead() {
        assertEquals(
                Optional.empty(),
                new PublicRentalRateLimiter(Clock.systemUTC(), false).tryAvailability("198.51.100.7"));
    }

    /**
     * The guest reads and signs the rental agreement by the link's token alone; the signature goes to the loan the
     * token belongs to with the caller's network address, and a caller signing too often is held back.
     */
    @Test
    void theGuestSignsTheAgreementByTheLink() {
        var guests = mock(GuestRentalService.class);
        var loan = mock(LendingRequest.class);
        when(guests.loanOf("abc")).thenReturn(loan);
        var agreements = mock(RentalAgreements.class);
        when(agreements.forGuest(loan))
                .thenReturn(new GuestAgreementView(12, "Mietvertrag", "Ich stimme zu.", null, null, true, true));
        var limiter = mock(PublicRentalRateLimiter.class);
        when(limiter.tryManage(anyString())).thenReturn(Optional.empty());
        when(limiter.tryConfirm(anyString())).thenReturn(Optional.empty(), Optional.of(60L));
        var harness = RouteHarness.serving(new PublicRentalRoutes(
                mock(PublicCatalogService.class), limiter, mock(PublicRentalService.class), guests, agreements));
        String signing =
                "{\"documentId\": 12, \"signerName\": \"Erika\", \"confirmed\": true, \"picture\": \"aGFsbG8=\"}";

        harness.run((server, client) -> {
            var read = client.get(PREFIX + "/public/rental/abc/agreement");
            assertEquals(200, read.code());
            assertEquals(
                    "Mietvertrag", json(read).path("agreement").path("title").asString());
            assertEquals(
                    204,
                    client.post(PREFIX + "/public/rental/abc/agreement/signature", body(signing))
                            .code());
            assertEquals(
                    429,
                    client.post(PREFIX + "/public/rental/abc/agreement/signature", body(signing))
                            .code());
        });
        verify(agreements).signAsGuest(eq(loan), eq(new GuestSigning(12, "Erika", true, "aGFsbG8=")), anyString());
    }
}
