/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.repository;

import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Printed sheets: found by their code, listed per test, entered once, voided once, and taken back when
 * their document could not be built.
 */
class QuizPaperSheetRepositoryTest extends RepositoryTestBase {
    private static final String SNAPSHOT = "{\"seed\":1,\"questions\":[]}";

    private static Station station;
    private static QuizTest test;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("QuizPaperSheetRepoStation");
        test = quizTestRepo.create(station.id(), "Papier", "", 20, false, false, 0);
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
    }

    @Test
    void sheetsAreFoundByCodeAndListedPerTest() {
        var first = quizPaperSheetRepo.create(test.id(), "REPOA001", null, null, SNAPSHOT);
        var second = quizPaperSheetRepo.create(test.id(), "REPOA002", null, null, SNAPSHOT);

        assertEquals(
                first.id(),
                quizPaperSheetRepo.findByCode("REPOA001").orElseThrow().id());
        var listed = quizPaperSheetRepo.findByTest(test.id()).stream()
                .map(sheet -> sheet.code())
                .toList();
        assertTrue(listed.containsAll(List.of(first.code(), second.code())));
    }

    /** A sheet counts one attempt and is voided once; a second try changes nothing. */
    @Test
    void aSheetIsEnteredOnceAndVoidedOnce() {
        var sheet = quizPaperSheetRepo.create(test.id(), "REPOB001", null, null, SNAPSHOT);
        var member = stationMemberRepo.create(
                station.id(),
                accountRepo.create("paper-repo@test.com", "Pia", "Papier").id());
        var attempt = quizTestRepo.createAttempt(test.id(), member.id(), 0);

        assertTrue(quizPaperSheetRepo.setAttempt(sheet.id(), attempt.id()));
        assertFalse(quizPaperSheetRepo.setAttempt(sheet.id(), attempt.id()));
        assertTrue(quizPaperSheetRepo.voidSheet(sheet.id()));
        assertFalse(quizPaperSheetRepo.voidSheet(sheet.id()));
        assertNotNull(quizPaperSheetRepo.findByCode("REPOB001").orElseThrow().voidedAt());
    }

    /** Sheets whose document could not be built are deleted by their codes, and only those. */
    @Test
    void sheetsAreDeletedByTheirCodes() {
        quizPaperSheetRepo.create(test.id(), "REPOC001", null, null, SNAPSHOT);
        quizPaperSheetRepo.create(test.id(), "REPOC002", null, null, SNAPSHOT);
        quizPaperSheetRepo.create(test.id(), "REPOC003", null, null, SNAPSHOT);

        quizPaperSheetRepo.deleteByCodes(List.of("REPOC001", "REPOC002"));

        assertTrue(quizPaperSheetRepo.findByCode("REPOC001").isEmpty());
        assertTrue(quizPaperSheetRepo.findByCode("REPOC002").isEmpty());
        assertTrue(quizPaperSheetRepo.findByCode("REPOC003").isPresent());
    }
}
