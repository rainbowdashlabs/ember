/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.ShutdownFlush;
import dev.chojo.ember.lifecycle.TaskSource;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * The pictures of a catalog archive between reading the archive and confirming the import.
 *
 * <p>An archive is read on the server, which hands the catalog back to be looked over and changed, and
 * keeps the pictures here until the import is confirmed. They are kept as files in a directory of
 * their own outside the station's storage, and only the station that uploaded them reads them. A station
 * keeps one staging at a time: staging another archive lets go of the one before. What is not confirmed
 * within {@link #KEEP_FOR} is removed, and the directory, which belongs to this server process alone,
 * goes when the server shuts down.
 */
@Singleton
public class QuizImportStaging implements TaskSource, ShutdownFlush {
    private static final Logger log = LoggerFactory.getLogger(QuizImportStaging.class);
    /** How long pictures wait for their import to be confirmed. */
    static final Duration KEEP_FOR = Duration.ofHours(24);

    private final Path root;
    private final Clock clock;
    private final Map<UUID, Staged> staged = new ConcurrentHashMap<>();

    @Inject
    public QuizImportStaging() {
        this(processDirectory(), Clock.systemUTC());
    }

    QuizImportStaging(Path root, Clock clock) {
        this.root = root;
        this.clock = clock;
    }

    /**
     * Keeps the pictures of an archive for one station.
     *
     * @param stationId the station that uploaded the archive
     * @param pictures  the pictures by their file name in the archive
     * @return the staging id the import is confirmed with
     */
    public UUID stage(int stationId, Map<String, byte[]> pictures) {
        dropStagingsOf(stationId);
        UUID id = UUID.randomUUID();
        Path dir = root.resolve(id.toString());
        try {
            Files.createDirectories(dir);
            for (var entry : pictures.entrySet()) {
                Files.write(dir.resolve(fileName(entry.getKey())), entry.getValue());
            }
        } catch (IOException e) {
            deleteTree(dir);
            throw new UncheckedIOException(e);
        }
        staged.put(id, new Staged(stationId, clock.instant(), Set.copyOf(pictures.keySet())));
        log.info("Staged {} pictures of a quiz catalog archive for station {}", pictures.size(), stationId);
        return id;
    }

    /**
     * A staged picture, read only by the station that staged it and only while it is kept.
     *
     * @param id        the staging id
     * @param stationId the station asking
     * @param file      the picture's file name in the archive
     * @return the picture, empty when there is none for this station under that name
     */
    public Optional<byte[]> read(UUID id, int stationId, String file) {
        var entry = staged.get(id);
        if (entry == null
                || entry.stationId() != stationId
                || expired(entry)
                || !entry.files().contains(file)) {
            return Optional.empty();
        }
        try {
            return Optional.of(Files.readAllBytes(root.resolve(id.toString()).resolve(fileName(file))));
        } catch (IOException e) {
            log.warn("A staged quiz picture could not be read", e);
            return Optional.empty();
        }
    }

    /**
     * Whether a staging id belongs to the station and is still kept.
     */
    public boolean isKeptFor(UUID id, int stationId) {
        var entry = staged.get(id);
        return entry != null && entry.stationId() == stationId && !expired(entry);
    }

    /**
     * Removes a staging and its pictures, once its import is done.
     */
    public void drop(UUID id) {
        staged.remove(id);
        deleteTree(root.resolve(id.toString()));
    }

    @Override
    public String name() {
        return "quiz-import-staging";
    }

    /** Removes every staged picture as the server shuts down, since nothing reads them afterwards. */
    @Override
    public void flushAll() {
        staged.clear();
        deleteTree(root);
    }

    /** Removes every staging whose import was not confirmed in time. */
    public void removeExpired() {
        var expired = staged.entrySet().stream()
                .filter(entry -> expired(entry.getValue()))
                .map(Map.Entry::getKey)
                .toList();
        expired.forEach(this::drop);
        if (!expired.isEmpty()) log.info("Removed {} unconfirmed quiz catalog import(s)", expired.size());
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(new ScheduledTask(
                "quiz-import-staging-expiry",
                Schedule.fixedDelay(Duration.ofMinutes(10), Duration.ofHours(1)),
                this::removeExpired));
    }

    private void dropStagingsOf(int stationId) {
        staged.entrySet().stream()
                .filter(entry -> entry.getValue().stationId() == stationId)
                .map(Map.Entry::getKey)
                .toList()
                .forEach(this::drop);
    }

    private static Path processDirectory() {
        try {
            return Files.createTempDirectory("ember-quiz-import-");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private boolean expired(Staged entry) {
        return entry.stagedAt().plus(KEEP_FOR).isBefore(clock.instant());
    }

    /**
     * The name a picture is kept under, independent of the folders it sat in inside the archive, so no
     * name from an uploaded archive ever reaches outside the staging directory.
     */
    private static String fileName(String archiveName) {
        return UUID.nameUUIDFromBytes(archiveName.getBytes(StandardCharsets.UTF_8))
                .toString();
    }

    private static void deleteTree(Path dir) {
        if (!Files.exists(dir)) return;
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException e) {
                    log.warn("A staged quiz picture could not be removed: {}", path, e);
                }
            });
        } catch (IOException e) {
            log.warn("The quiz import staging directory could not be cleared: {}", dir, e);
        }
    }

    /**
     * One staged archive.
     *
     * @param stationId the station that uploaded it
     * @param stagedAt  when it was read
     * @param files     the picture file names it holds
     */
    private record Staged(int stationId, Instant stagedAt, Set<String> files) {}
}
