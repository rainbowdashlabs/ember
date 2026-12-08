/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.lifecycle.TaskScheduler;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Background work for the AI is collected piece by piece by the station that started it, and forgotten once it is
 * done and collected; work the scheduler would not take is done at once with nothing in it.
 */
class AiJobsTest {
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final List<Runnable> waiting = new ArrayList<>();
    private final AiJobs<String> jobs = new AiJobs<>(scheduler, "test");

    @Test
    void piecesAreHandedOverAsTheyComeAndTheJobIsForgottenOnceDone() {
        when(scheduler.background(anyString(), any())).thenAnswer(call -> waiting.add(call.getArgument(1)));
        String id = jobs.start(4, answer -> {
            answer.accept("eins");
            answer.accept("zwei");
        });

        var before = jobs.poll(4, id);
        assertEquals(List.of(), before.items());
        assertFalse(before.done());

        waiting.getFirst().run();
        assertThrows(RefusalResponse.class, () -> jobs.poll(5, id));
        var after = jobs.poll(4, id);
        assertEquals(List.of("eins", "zwei"), after.items());
        assertTrue(after.done());
        assertThrows(RefusalResponse.class, () -> jobs.poll(4, id));
    }

    @Test
    void workTheSchedulerRefusesIsDoneWithNothing() {
        when(scheduler.background(anyString(), any())).thenReturn(false);

        String id = jobs.start(4, answer -> answer.accept("nie"));

        var collected = jobs.poll(4, id);
        assertEquals(List.of(), collected.items());
        assertTrue(collected.done());
    }
}
