/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import com.sun.net.httpserver.HttpServer;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Demo;
import dev.chojo.ember.conf.file.elements.Federation;
import dev.chojo.ember.feature.federation.service.OutboundHttp;
import dev.chojo.ember.feature.federation.service.RefusedDestinationException;
import dev.chojo.ember.feature.federation.service.RemoteUrlValidator;
import dev.chojo.ember.lifecycle.TaskScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Fetching a calendar from a server that answers well, elsewhere, wrongly or never to the end. */
class BreakCalendarFetcherTest {
    private static final String CALENDAR = """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            UID:herbst
            SUMMARY:Herbstferien
            DTSTART;VALUE=DATE:20261019
            DTEND;VALUE=DATE:20261101
            END:VEVENT
            END:VCALENDAR
            """;

    private final TaskScheduler scheduler = new TaskScheduler();
    private final CountDownLatch done = new CountDownLatch(1);
    private HttpServer server;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
    }

    @AfterEach
    void stop() {
        done.countDown();
        server.stop(0);
        scheduler.stop(Duration.ZERO);
    }

    private static OutboundHttp outbound(boolean privateHosts) {
        var federation = new Federation() {
            @Override
            public boolean allowPrivateHosts() {
                return privateHosts;
            }
        };
        return new OutboundHttp(new RemoteUrlValidator(federation, new Demo()));
    }

    private void answers(String path, int status, String body) {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        server.createContext(path, exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
    }

    private void redirects(String path, String target) {
        server.createContext(path, exchange -> {
            try (exchange) {
                exchange.getResponseHeaders().add("Location", target);
                exchange.sendResponseHeaders(308, -1);
            }
        });
    }

    private String at(String path) {
        return "http://127.0.0.1:" + server.getAddress().getPort() + path;
    }

    private void assertRefused(EventRefusal refusal, String address) {
        var fetcher = new BreakCalendarFetcher(outbound(true), scheduler);
        assertEquals(
                refusal,
                assertThrows(RefusalResponse.class, () -> fetcher.fetch(address))
                        .refusal());
    }

    @Test
    void followsARedirectToTheCalendar() {
        answers("/ferien.ics", 200, CALENDAR);
        redirects("/alt", "/ferien.ics");

        var breaks = new BreakCalendarFetcher(outbound(true), scheduler).fetch(at("/alt"));

        assertEquals("Herbstferien", breaks.entries().getFirst().name());
    }

    @Test
    void stopsFollowingRedirectsWithoutEnd() {
        redirects("/kreis", "/kreis");

        assertRefused(EventRefusal.BREAK_CALENDAR_UNREACHABLE, at("/kreis"));
    }

    @Test
    void asksTheGuardedClientForTheTargetOfARedirectToo() throws Exception {
        HttpResponse<InputStream> redirect = mock();
        when(redirect.statusCode()).thenReturn(302);
        when(redirect.body()).thenReturn(InputStream.nullInputStream());
        when(redirect.headers())
                .thenReturn(HttpHeaders.of(Map.of("Location", List.of("https://10.0.0.1/intern")), (a, b) -> true));
        OutboundHttp guarded = mock();
        when(guarded.<InputStream>send(any(), any()))
                .thenReturn(redirect)
                .thenThrow(new RefusedDestinationException(
                        RefusedDestinationException.Reason.NOT_PUBLIC, "not a public address"));
        var fetcher = new BreakCalendarFetcher(guarded, scheduler);

        assertEquals(
                EventRefusal.BREAK_CALENDAR_ADDRESS_REFUSED,
                assertThrows(RefusalResponse.class, () -> fetcher.fetch("https://ferien.example/a.ics"))
                        .refusal());
        var asked = ArgumentCaptor.forClass(HttpRequest.class);
        verify(guarded, times(2)).send(asked.capture(), any());
        assertEquals(URI.create("https://10.0.0.1/intern"), asked.getValue().uri());
    }

    @Test
    void refusesACalendarThatIsTooLarge() {
        answers("/gross", 200, CALENDAR + "X".repeat(BreakCalendarReader.MAX_BYTES));

        assertRefused(EventRefusal.BREAK_CALENDAR_TOO_LARGE, at("/gross"));
    }

    @Test
    void distinguishesWhyThereIsNoCalendar() {
        answers("/fehlt", 404, "");
        answers("/seite", 200, "<html></html>");
        answers("/leer", 200, "BEGIN:VCALENDAR\r\nVERSION:2.0\r\nEND:VCALENDAR\r\n");

        assertRefused(EventRefusal.BREAK_CALENDAR_UNREACHABLE, at("/fehlt"));
        assertRefused(EventRefusal.BREAK_CALENDAR_UNREADABLE, at("/seite"));
        assertRefused(EventRefusal.BREAK_CALENDAR_EMPTY, at("/leer"));
        assertRefused(EventRefusal.BREAK_CALENDAR_ADDRESS_REFUSED, "file:///etc/passwd");
        assertRefused(EventRefusal.BREAK_CALENDAR_ADDRESS_REFUSED, "keine adresse");
    }

    @Test
    void refusesAnAddressInsideThePrivateNetwork() {
        var fetcher = new BreakCalendarFetcher(outbound(false), scheduler);

        for (String address : new String[] {"https://127.0.0.1/ferien.ics", at("/ferien.ics")}) {
            assertEquals(
                    EventRefusal.BREAK_CALENDAR_ADDRESS_REFUSED,
                    assertThrows(RefusalResponse.class, () -> fetcher.fetch(address))
                            .refusal());
        }
    }

    @Test
    void givesUpOnAServerThatNeverFinishesItsAnswer() {
        server.createContext("/endlos", exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(200, 0);
                exchange.getResponseBody().write("BEGIN:VCALENDAR\r\n".getBytes(StandardCharsets.UTF_8));
                exchange.getResponseBody().flush();
                done.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        var fetcher = new BreakCalendarFetcher(outbound(true), scheduler, Duration.ofMillis(500));

        assertEquals(
                EventRefusal.BREAK_CALENDAR_UNREACHABLE,
                assertThrows(RefusalResponse.class, () -> fetcher.fetch(at("/endlos")))
                        .refusal());
    }
}
