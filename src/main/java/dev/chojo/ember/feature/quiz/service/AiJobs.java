/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.lifecycle.TaskScheduler;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Work for the AI that takes longer than a request, run in the background and collected by polling: what is done
 * so far is handed over on every poll, and a job is forgotten once it is done and collected. A job is only ever
 * handed to the station that started it.
 *
 * @param <T> what one piece of the work answers
 */
final class AiJobs<T> {
    private static final Duration ABANDONED_AFTER = Duration.ofHours(1);
    private final ConcurrentHashMap<String, Job<T>> jobs = new ConcurrentHashMap<>();
    private final TaskScheduler scheduler;
    private final String name;

    /**
     * @param name what the background task is called in the logs
     */
    AiJobs(TaskScheduler scheduler, String name) {
        this.scheduler = scheduler;
        this.name = name;
    }

    /**
     * Starts the work in the background.
     *
     * @param work the work, handed where to put each result as it is ready
     * @return the id the job is collected by
     */
    String start(int stationId, Consumer<Consumer<T>> work) {
        forgetAbandoned();
        String id = UUID.randomUUID().toString();
        var job = new Job<T>(stationId);
        jobs.put(id, job);
        boolean started = scheduler.background(name, () -> {
            try {
                work.accept(job::add);
            } finally {
                job.finish();
            }
        });
        if (!started) job.finish();
        return id;
    }

    /** Drops the jobs that finished long ago and were never collected, as when their page was closed. */
    private void forgetAbandoned() {
        var cutoff = Instant.now().minus(ABANDONED_AFTER);
        jobs.values().removeIf(job -> job.finishedAt != null && job.finishedAt.isBefore(cutoff));
    }

    /**
     * Hands over what the job has done since the last poll.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the job is unknown or another station's
     */
    Collected<T> poll(int stationId, String id) {
        var job = jobs.get(id);
        if (job == null || job.stationId != stationId) throw QuizRefusal.AI_GENERATION_NOT_HERE.raise();
        boolean done = job.done;
        var items = job.drain();
        if (done) jobs.remove(id);
        return new Collected<>(items, done);
    }

    /**
     * @param items what was done since the last poll
     * @param done  whether the job has finished, so nothing more will come
     */
    record Collected<T>(List<T> items, boolean done) {}

    private static final class Job<T> {
        private final int stationId;
        private final List<T> results = new ArrayList<>();
        private volatile boolean done;
        private volatile @Nullable Instant finishedAt;

        Job(int stationId) {
            this.stationId = stationId;
        }

        synchronized void add(T result) {
            results.add(result);
        }

        synchronized List<T> drain() {
            var drained = List.copyOf(results);
            results.clear();
            return drained;
        }

        void finish() {
            finishedAt = Instant.now();
            done = true;
        }
    }
}
