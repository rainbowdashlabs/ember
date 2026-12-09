/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.conf.file.elements.Metrics;
import dev.chojo.ember.lifecycle.TaskScheduler;
import io.javalin.Javalin;
import io.javalin.http.sse.SseClient;
import io.javalin.http.sse.SseHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * A request is recorded under the route it matched, so a token in its path never reaches the log,
 * the buffer drops rather than grows or blocks once it is full, and an event stream is left out.
 */
class ApiRequestLoggerTest {

    private static final String FEED_TOKEN = "hgEV4EC3kq9ZrT0bXa7LmN2pQ8sUvWy1";

    private final TaskScheduler scheduler = new TaskScheduler();
    private Javalin app;

    @AfterEach
    void stop() {
        if (app != null) app.stop();
        scheduler.stop(Duration.ofSeconds(1));
    }

    @Test
    void aTokenPathIsRecordedAsItsTemplate() throws Exception {
        var logger = new ApiRequestLogger(new Metrics(), scheduler, 10);
        serveFeed(logger);

        request("/api/v1/public/feed/" + FEED_TOKEN + "/events.ics");

        assertEquals(
                List.of(new ApiRequestLogger.RequestEntry("GET", "/api/v1/public/feed/{token}/events.ics", 200, 0)),
                logger.pending());
    }

    @Test
    void aPathThatMatchedNoRouteIsRecordedUnderTheMarker() throws Exception {
        var logger = new ApiRequestLogger(new Metrics(), scheduler, 10);
        serveFeed(logger);

        request("/api/v1/public/shared/" + FEED_TOKEN);

        assertEquals(
                List.of(new ApiRequestLogger.RequestEntry("GET", ApiRequestLogger.UNMATCHED, 404, 0)),
                logger.pending());
    }

    @Test
    void aFullBufferDropsWithoutBlocking() {
        var logger = new ApiRequestLogger(new Metrics(), scheduler, 3);

        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> {
            for (int i = 0; i < 10; i++) {
                logger.record("GET", "/api/v1/things/{id}", 200, 1);
            }
        });

        assertEquals(3, logger.pending().size());
        assertEquals(7, logger.droppedSinceFlush());
    }

    @Test
    void aMissingTemplateIsRecordedUnderTheMarker() {
        var logger = new ApiRequestLogger(new Metrics(), scheduler, 3);

        logger.record("GET", null, 404, 1);

        assertEquals(ApiRequestLogger.UNMATCHED, logger.pending().getFirst().path());
    }

    @Test
    void anEventStreamIsNotRecorded() throws Exception {
        var logger = new ApiRequestLogger(new Metrics(), scheduler, 10);
        app = Javalin.create(config -> {
            config.routes.get("/api/v1/messages/events", ctx -> new SseHandler(0, SseClient::close).handle(ctx));
            config.routes.get("/api/v1/things", ctx -> ctx.result("thing"));
            config.routes.after(ctx -> {
                if (!ApiRequestLogger.isEventStream(ctx)) {
                    logger.record(ctx.method().name(), ApiRequestLogger.routeTemplate(ctx), ctx.statusCode(), 0);
                }
            });
        });
        app.start(0);

        request("/api/v1/messages/events", "text/event-stream");
        request("/api/v1/things");

        assertEquals(List.of(new ApiRequestLogger.RequestEntry("GET", "/api/v1/things", 200, 0)), logger.pending());
    }

    private void serveFeed(ApiRequestLogger logger) {
        app = Javalin.create(config -> {
            config.routes.get("/api/v1/public/feed/{token}/events.ics", ctx -> ctx.result("feed"));
            config.routes.after(ctx ->
                    logger.record(ctx.method().name(), ApiRequestLogger.routeTemplate(ctx), ctx.statusCode(), 0));
        });
        app.start(0);
    }

    private void request(String path) throws Exception {
        request(path, "*/*");
    }

    private void request(String path, String accept) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            client.send(
                    HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + path))
                            .header("Accept", accept)
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.discarding());
        }
    }
}
