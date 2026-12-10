/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.PriceCover;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The cheapest cover of a loan's days: days, weekends from Friday to Monday and weeks of any seven days combine, a
 * flat price for the whole loan replaces them where it is cheaper, and the parts of the cover are what the loan is
 * charged for. The days of June 2030 are used: the 10th is a Monday, the 14th a Friday.
 */
class PriceCoverTest {
    private static final LinePrice ALL = new LinePrice(300, 700, 1500, 4000, null);

    private static LocalDate june(int day) {
        return LocalDate.of(2030, 6, day);
    }

    static Stream<Arguments> covers() {
        return Stream.of(
                Arguments.of("two weekdays", ALL, june(11), june(12), 600L, "2 PER_DAY"),
                Arguments.of("a Saturday alone", ALL, june(15), june(15), 300L, "1 PER_DAY"),
                Arguments.of("Friday to Monday", ALL, june(14), june(17), 700L, "1 PER_WEEKEND"),
                Arguments.of(
                        "a weekend cut at the start costs more than its days",
                        ALL,
                        june(16),
                        june(18),
                        900L,
                        "3 PER_DAY"),
                Arguments.of("Thursday to Monday", ALL, june(13), june(17), 1000L, "1 PER_WEEKEND, 1 PER_DAY"),
                Arguments.of("six days", ALL, june(10), june(15), 1500L, "1 PER_WEEK"),
                Arguments.of("seven days", ALL, june(10), june(16), 1500L, "1 PER_WEEK"),
                Arguments.of("eight days", ALL, june(10), june(17), 1800L, "1 PER_WEEK, 1 PER_DAY"),
                Arguments.of("thirteen days", ALL, june(10), june(22), 3000L, "2 PER_WEEK"),
                Arguments.of("fourteen days", ALL, june(10), june(23), 3000L, "2 PER_WEEK"),
                Arguments.of("fifteen days", ALL, june(10), june(24), 3300L, "2 PER_WEEK, 1 PER_DAY"),
                Arguments.of(
                        "a week cheaper than five days",
                        new LinePrice(400, 700, 1500, null, null),
                        june(10),
                        june(14),
                        1500L,
                        "1 PER_WEEK"),
                Arguments.of(
                        "thirty days at the flat price",
                        ALL,
                        june(10),
                        LocalDate.of(2030, 7, 9),
                        4000L,
                        "1 PER_RENTAL"),
                Arguments.of(
                        "only a day price",
                        new LinePrice(300, null, null, null, null),
                        june(10),
                        june(12),
                        900L,
                        "3 PER_DAY"),
                Arguments.of(
                        "only a flat price",
                        new LinePrice(null, null, null, 4000, null),
                        june(10),
                        june(12),
                        4000L,
                        "1 PER_RENTAL"),
                Arguments.of(
                        "a weekend cut at the start by a dear day",
                        new LinePrice(500, 700, null, null, null),
                        june(16),
                        june(19),
                        1700L,
                        "1 PER_WEEKEND, 2 PER_DAY"),
                Arguments.of(
                        "a weekend cut at the end",
                        new LinePrice(500, 700, null, null, null),
                        june(19),
                        june(22),
                        1700L,
                        "1 PER_WEEKEND, 2 PER_DAY"),
                Arguments.of(
                        "wholly inside one weekend",
                        new LinePrice(400, 700, null, null, null),
                        june(15),
                        june(16),
                        700L,
                        "1 PER_WEEKEND"),
                Arguments.of(
                        "only a weekend price over weekdays counts each weekend touched",
                        new LinePrice(null, 700, null, null, null),
                        june(12),
                        june(24),
                        1400L,
                        "2 PER_WEEKEND"),
                Arguments.of(
                        "only a weekend price on weekdays alone counts one",
                        new LinePrice(null, 700, null, null, null),
                        june(11),
                        june(13),
                        700L,
                        "1 PER_WEEKEND"),
                Arguments.of(
                        "only a weekend price from Monday to Friday touches two weekends",
                        new LinePrice(null, 700, null, null, null),
                        june(10),
                        june(14),
                        1400L,
                        "2 PER_WEEKEND"),
                Arguments.of(
                        "a weekend price over weekdays stays cheaper than a dear flat price",
                        new LinePrice(null, 700, null, 4000, null),
                        june(11),
                        june(13),
                        700L,
                        "1 PER_WEEKEND"),
                Arguments.of(
                        "a flat price cheaper than every weekend touched",
                        new LinePrice(null, 700, null, 1000, null),
                        june(10),
                        LocalDate.of(2030, 7, 9),
                        1000L,
                        "1 PER_RENTAL"),
                Arguments.of("no price", LinePrice.NONE, june(10), june(12), null, ""));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("covers")
    void theCheapestCoverIsTaken(
            String name, LinePrice price, LocalDate from, LocalDate to, @Nullable Long cents, String parts) {
        var cover = LendingTermsService.cheapest(price, from, to);

        assertEquals(cents, cover.map(PriceCover::cents).orElse(null));
        assertEquals(parts, cover.map(PriceCoverTest::partsOf).orElse(""));
        cover.ifPresent(found -> assertEquals(
                found.cents(),
                found.parts().stream()
                        .mapToLong(part -> (long) part.count() * part.cents())
                        .sum(),
                "the parts add up to the price"));
    }

    private static String partsOf(PriceCover cover) {
        return cover.parts().stream()
                .map(part -> part.count() + " " + part.unit())
                .collect(Collectors.joining(", "));
    }
}
