/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.events.entity.CalendarBreaks;
import dev.chojo.ember.feature.federation.service.OutboundHttp;
import dev.chojo.ember.feature.federation.service.RefusedDestinationException;
import dev.chojo.ember.lifecycle.TaskScheduler;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Fetches a calendar of breaks from the address a station entered.
 *
 * <p>The address is somebody's word, so every request goes through {@link OutboundHttp}, those a redirect leads to
 * included. The whole fetch ends after a fixed time whatever the other side does: the time limit of a request covers
 * only the answer's beginning, and a server that sends its body one byte at a time would hold it for ever.
 */
@Singleton
public class BreakCalendarFetcher {
    static final int MAX_REDIRECTS = 3;

    private static final Duration ANSWER_WITHIN = Duration.ofSeconds(10);
    private static final Duration DONE_WITHIN = Duration.ofSeconds(30);
    private static final int TEMPORARY_REDIRECT = 307;
    private static final int PERMANENT_REDIRECT = 308;
    private static final Set<Integer> REDIRECTS = Set.of(
            HttpURLConnection.HTTP_MOVED_PERM,
            HttpURLConnection.HTTP_MOVED_TEMP,
            HttpURLConnection.HTTP_SEE_OTHER,
            TEMPORARY_REDIRECT,
            PERMANENT_REDIRECT);

    private final OutboundHttp outbound;
    private final TaskScheduler scheduler;
    private final Duration doneWithin;

    @Inject
    public BreakCalendarFetcher(OutboundHttp outbound, TaskScheduler scheduler) {
        this(outbound, scheduler, DONE_WITHIN);
    }

    BreakCalendarFetcher(OutboundHttp outbound, TaskScheduler scheduler, Duration doneWithin) {
        this.outbound = outbound;
        this.scheduler = scheduler;
        this.doneWithin = doneWithin;
    }

    /**
     * Fetches and reads a calendar.
     *
     * @param address where it is
     * @return its breaks, at least one
     * @throws RefusalResponse where the address may not be called, does not answer with a calendar, or the calendar
     *                         holds no break
     */
    public CalendarBreaks fetch(String address) {
        var task = new FutureTask<>(() -> read(address));
        scheduler.executor().execute(task);
        CalendarBreaks breaks;
        try {
            breaks = task.get(doneWithin.toMillis(), TimeUnit.MILLISECONDS);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof RefusalResponse refused) throw refused;
            throw EventRefusal.BREAK_CALENDAR_UNREACHABLE.raise();
        } catch (TimeoutException e) {
            throw EventRefusal.BREAK_CALENDAR_UNREACHABLE.raise();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw EventRefusal.BREAK_CALENDAR_UNREACHABLE.raise();
        } finally {
            task.cancel(true);
        }
        if (breaks.entries().isEmpty()) throw EventRefusal.BREAK_CALENDAR_EMPTY.raise();
        return breaks;
    }

    private CalendarBreaks read(String address) throws IOException, InterruptedException {
        try {
            URI uri = URI.create(address);
            for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
                var request = HttpRequest.newBuilder(uri)
                        .timeout(ANSWER_WITHIN)
                        .header("Accept", "text/calendar, */*;q=0.1")
                        .header("User-Agent", "Ember")
                        .GET()
                        .build();
                var response = outbound.send(request, HttpResponse.BodyHandlers.ofInputStream());
                try (InputStream body = response.body()) {
                    if (response.statusCode() == HttpURLConnection.HTTP_OK) return BreakCalendarReader.read(body);
                }
                var location = response.headers().firstValue("Location");
                if (!REDIRECTS.contains(response.statusCode()) || location.isEmpty()) break;
                uri = uri.resolve(location.get());
            }
        } catch (RefusedDestinationException e) {
            if (e.reason() != RefusedDestinationException.Reason.UNRESOLVABLE) {
                throw EventRefusal.BREAK_CALENDAR_ADDRESS_REFUSED.raise();
            }
        } catch (IllegalArgumentException e) {
            throw EventRefusal.BREAK_CALENDAR_ADDRESS_REFUSED.raise();
        }
        throw EventRefusal.BREAK_CALENDAR_UNREACHABLE.raise();
    }
}
