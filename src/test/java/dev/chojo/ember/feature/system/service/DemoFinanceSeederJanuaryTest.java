/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceYearRepository;
import dev.chojo.ember.feature.mail.service.EmailService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * The treasury seeded in the first days of January, before the bank's first fee of the year would fall on the
 * 28th: the year's fee is booked on the day the demo is seeded, so the statement still matches a fee to its
 * booking, and last year is closed all the same.
 */
class DemoFinanceSeederJanuaryTest extends DemoTestBase {
    private static final ZoneId STATION_ZONE = ZoneId.of("Europe/Berlin");
    private static final LocalDate EARLY_JANUARY = LocalDate.now(STATION_ZONE).withDayOfYear(5);

    private static DemoRunContext run;

    @BeforeAll
    static void seedInJanuary() {
        run = seedDemoStations();
        var clock = Clock.fixed(EARLY_JANUARY.atTime(10, 0).atZone(STATION_ZONE).toInstant(), STATION_ZONE);
        financeDemo(run.primaryStation().station(), clock, mock(EmailService.class))
                .seeder()
                .seed(run);
    }

    /** The statement of early January matches the year's first fee and leaves three lines for review. */
    @Test
    void theStatementMatchesAFeeInJanuary() {
        var statements = new FinanceStatementRepository();
        for (var station : run.stations()) {
            var giro = new FinanceAccountRepository()
                    .findByStation(station.stationId()).stream()
                            .filter(account -> account.iban() != null)
                            .findFirst()
                            .orElseThrow();
            var statement = statements.findOpen(giro.id()).getFirst();
            var lines = statements.lines(statement.id());
            assertEquals(
                    1, lines.stream().filter(line -> line.outcome() != null).count());
            assertEquals(
                    3, lines.stream().filter(line -> line.outcome() == null).count());
            assertTrue(new FinanceYearRepository()
                    .findClosing(giro.id(), EARLY_JANUARY.getYear() - 1)
                    .isPresent());
        }
    }
}
