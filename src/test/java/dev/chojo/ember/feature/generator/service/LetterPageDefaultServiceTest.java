/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.generator.entity.LetterContent;
import dev.chojo.ember.feature.generator.entity.LetterPage;
import dev.chojo.ember.feature.generator.repository.LetterPageDefaultRepository;
import dev.chojo.ember.feature.generator.service.font.FontLibrary;
import dev.chojo.ember.owner.Owner;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The page a new letter template of a station or an association starts with: the fixed defaults until one is
 * kept, each owner's own, and without a font the owner no longer reaches.
 */
class LetterPageDefaultServiceTest extends RepositoryTestBase {
    private static final LetterPage OWN = new LetterPage(20, 14, 25, 18, 11, "Hausschrift", null, null, 12, 5);

    private static LetterPageDefaultService defaults;
    private static FontLibrary fonts;
    private static Owner.Station station;
    private static Owner.Association association;

    @BeforeAll
    static void setup() {
        fonts = mock(FontLibrary.class);
        when(fonts.outOfReach(any(), any())).thenAnswer(invocation -> {
            var page = ((LetterContent) invocation.getArgument(1)).page();
            return Stream.of(page.bodyFont(), page.headerFont(), page.footerFont())
                    .filter(Objects::nonNull)
                    .filter(family -> !reachedBy(invocation.getArgument(0), family))
                    .toList();
        });
        defaults = new LetterPageDefaultService(new LetterPageDefaultRepository(), fonts);
        station = new Owner.Station(stationRepo.create("Seitenwache").id());
        association = new Owner.Association(
                clusterService.create("Seitenverband", null).id());
    }

    @Test
    void anOwnerWithoutAPageStartsWithTheFixedDefaults() {
        var other =
                new Owner.Station(stationRepo.create("Seitenwache ohne Seite").id());

        assertEquals(LetterPage.defaults(), defaults.pageOf(other).page());
    }

    @Test
    void aKeptPageIsTheOwnersAloneAndReplacesTheOneBefore() {
        defaults.save(station, LetterPage.defaults(), 1);

        defaults.save(station, OWN, 1);

        assertEquals(OWN, defaults.pageOf(station).page());
        assertEquals(List.of(), defaults.pageOf(station).unreachable());
        var otherAssociation = new Owner.Association(
                clusterService.create("Seitenverband ohne Seite", null).id());
        assertEquals(LetterPage.defaults(), defaults.pageOf(otherAssociation).page(), "another owner keeps its own");
    }

    @Test
    void aFontTheOwnerNoLongerReachesIsLeftOut() {
        defaults.save(association, new LetterPage(20, 14, 25, 18, 11, null, null, null, 12, 5), 1);
        new LetterPageDefaultRepository().save(association, OWN);

        var read = defaults.pageOf(association);

        assertNull(read.page().bodyFont());
        assertEquals(12, read.page().headerGapMm());
        assertEquals(List.of("Hausschrift"), read.unreachable(), "the page that sets it shows the font it lost");
    }

    @Test
    void aPageWithAFontTheOwnerDoesNotReachIsRefused() {
        var unknown = new LetterPage(20, 14, 25, 18, 11, "Fremdschrift", null, null, 12, 5);
        doThrow(DocumentRefusal.DOCUMENT_TEMPLATE_FONT_UNKNOWN.raise())
                .when(fonts)
                .requireReachable(
                        eq(station), argThat(content -> content.fontFamilies().anyMatch("Fremdschrift"::equals)));

        var refusal = assertThrows(RefusalResponse.class, () -> defaults.save(station, unknown, 1));

        assertEquals(DocumentRefusal.DOCUMENT_TEMPLATE_FONT_UNKNOWN, refusal.refusal());
    }

    @Test
    void aPageOutsideWhatALetterMayHaveIsRefused() {
        var tooWide = new LetterPage(20, 14, 25, 18, 11, null, null, null, 41, 5);

        var refusal = assertThrows(RefusalResponse.class, () -> defaults.save(station, tooWide, 1));

        assertEquals(DocumentRefusal.DOCUMENT_TEMPLATE_PAGE_OUT_OF_BOUNDS, refusal.refusal());
    }

    /** The station reaches its house font; the association reaches none of its own. */
    private static boolean reachedBy(Owner owner, String family) {
        return owner.equals(station) && "Hausschrift".equals(family);
    }
}
