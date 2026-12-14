/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.page.service;

import dev.chojo.ember.api.refusal.PageRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.knowledgebase.entity.PublicKbMode;
import dev.chojo.ember.feature.lending.entity.RentalSettings;
import dev.chojo.ember.feature.lending.service.RentalSettingsService;
import dev.chojo.ember.feature.page.entity.PublicSection;
import dev.chojo.ember.feature.page.repository.PublicSectionRepository;
import dev.chojo.ember.feature.signing.entity.SigningAuthorityInfo;
import dev.chojo.ember.feature.signing.service.PublishedCertificates;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The built-in pages of a public site in the page list: which a station has, their names and order among its own
 * pages, and showing or hiding them through the switches that already decide it.
 */
class PublicSectionServiceTest extends RepositoryTestBase {
    private RentalSettingsService rental;
    private PublishedCertificates seals;
    private PublicSectionService service;
    private Station station;

    @BeforeEach
    void setup() {
        rental = mock(RentalSettingsService.class);
        seals = mock(PublishedCertificates.class);
        when(rental.settings(anyInt())).thenAnswer(call -> RentalSettings.defaults(call.getArgument(0)));
        when(seals.authoritiesOfStation(anyInt())).thenReturn(List.of());
        service = new PublicSectionService(
                new PublicSectionRepository(),
                pageRepo,
                stationRepo,
                new ModuleAvailability(stationRepo, clusterRepo),
                rental,
                seals);
        station = stationRepo.create("Public Sections " + System.nanoTime());
    }

    @AfterEach
    void cleanup() {
        stationRepo.delete(station.id());
    }

    private List<PublicSection> listed() {
        return service.sections(station.id()).stream()
                .map(PublicSectionService.SectionEntry::section)
                .toList();
    }

    @Test
    void aStationListsItsBuiltInPagesInTheDefaultOrderWithoutTheSealUntilItSeals() {
        assertEquals(
                List.of(
                        PublicSection.BLOG,
                        PublicSection.CALENDAR,
                        PublicSection.KNOWLEDGE_BASE,
                        PublicSection.RENTAL,
                        PublicSection.WAITING_LIST),
                listed());

        when(seals.authoritiesOfStation(station.id()))
                .thenReturn(
                        List.of(new SigningAuthorityInfo("1", "CN=Test", "AA", Instant.now(), Instant.now(), true)));

        assertTrue(listed().contains(PublicSection.SEAL));
    }

    @Test
    void aBuiltInPageWhoseModuleIsOffIsNotListedAndRefusesChanges() {
        stationRepo.setDisabledModules(station.id(), Set.of(StationModule.EVENTS));

        assertFalse(listed().contains(PublicSection.CALENDAR));
        var refusal = assertThrows(
                RefusalResponse.class, () -> service.rename(station.id(), PublicSection.CALENDAR, "Termine"));
        assertEquals(PageRefusal.PUBLIC_SECTION_NOT_AVAILABLE, refusal.refusal());
    }

    @Test
    void aBuiltInPageTakesItsOwnNameAndGivesItBackWhenEmptied() {
        service.rename(station.id(), PublicSection.CALENDAR, "  Termine  ");
        assertEquals("Termine", entry(PublicSection.CALENDAR).title());

        service.rename(station.id(), PublicSection.CALENDAR, " ");
        assertNull(entry(PublicSection.CALENDAR).title());

        var refusal = assertThrows(
                RefusalResponse.class, () -> service.rename(station.id(), PublicSection.CALENDAR, "x".repeat(101)));
        assertEquals(PageRefusal.PUBLIC_SECTION_TITLE_TOO_LONG, refusal.refusal());
    }

    @Test
    void pagesAndBuiltInPagesShareOneOrder() {
        var account = accountRepo.create("sections-" + System.nanoTime() + "@test.com", "Page", "Author");
        int author = stationMemberRepo.create(station.id(), account.id()).id();
        var first = pageRepo.create(station.id(), "Erste", "erste", null, author);
        var second = pageRepo.create(station.id(), "Zweite", "zweite", null, author);

        service.reorder(
                station.id(),
                List.of(
                        new PublicSectionService.OrderEntry(null, PublicSection.WAITING_LIST),
                        new PublicSectionService.OrderEntry(second.id(), null),
                        new PublicSectionService.OrderEntry(null, PublicSection.BLOG),
                        new PublicSectionService.OrderEntry(first.id(), null)));

        assertEquals(0, entry(PublicSection.WAITING_LIST).sortOrder());
        assertEquals(1, pageRepo.findById(second.id()).orElseThrow().sortOrder());
        assertEquals(2, entry(PublicSection.BLOG).sortOrder());
        assertEquals(3, pageRepo.findById(first.id()).orElseThrow().sortOrder());
        assertEquals(PublicSection.WAITING_LIST, listed().getFirst());
        assertTrue(entry(PublicSection.CALENDAR).sortOrder() > 3, "a section nobody moved stays after the pages");

        var added = pageRepo.create(station.id(), "Neu", "neu", null, author);
        assertTrue(added.sortOrder() > 3, "a new page goes after everything that was moved");
    }

    @Test
    void theOrderLeavesPagesUnderAnotherPageAndPagesOfOtherStationsAlone() {
        var account = accountRepo.create("sections-child-" + System.nanoTime() + "@test.com", "Page", "Author");
        int author = stationMemberRepo.create(station.id(), account.id()).id();
        var parent = pageRepo.create(station.id(), "Eltern", "eltern", null, author);
        var child = pageRepo.create(station.id(), "Kind", "kind", parent.id(), author);
        var other = stationRepo.create("Other Sections " + System.nanoTime());
        try {
            var otherAccount = accountRepo.create("sections-other-" + System.nanoTime() + "@test.com", "O", "A");
            int otherAuthor =
                    stationMemberRepo.create(other.id(), otherAccount.id()).id();
            var foreign = pageRepo.create(other.id(), "Fremd", "fremd", null, otherAuthor);

            service.reorder(
                    station.id(),
                    List.of(
                            new PublicSectionService.OrderEntry(parent.id(), null),
                            new PublicSectionService.OrderEntry(foreign.id(), null),
                            new PublicSectionService.OrderEntry(child.id(), null)));

            assertEquals(
                    foreign.sortOrder(),
                    pageRepo.findById(foreign.id()).orElseThrow().sortOrder());
            assertEquals(
                    child.sortOrder(),
                    pageRepo.findById(child.id()).orElseThrow().sortOrder());
        } finally {
            stationRepo.delete(other.id());
        }
    }

    @Test
    void anOrderEntryNamingBothOrNeitherIsRefused() {
        var refusal = assertThrows(
                RefusalResponse.class,
                () -> service.reorder(station.id(), List.of(new PublicSectionService.OrderEntry(null, null))));
        assertEquals(PageRefusal.PAGE_ORDER_NOT_READ, refusal.refusal());
        var missing = assertThrows(RefusalResponse.class, () -> service.reorder(station.id(), null));
        assertEquals(PageRefusal.PAGE_ORDER_NOT_READ, missing.refusal());
    }

    @Test
    void showingAndHidingSetsTheSwitchesThatDecideIt() {
        service.setShown(station.id(), PublicSection.CALENDAR, true);
        service.setShown(station.id(), PublicSection.BLOG, true);
        service.setShown(station.id(), PublicSection.WAITING_LIST, true);
        service.setShown(station.id(), PublicSection.RENTAL, true);

        var shown = stationRepo.findById(station.id()).orElseThrow();
        assertTrue(shown.publicCalendarEnabled());
        assertTrue(shown.publicBlogEnabled());
        assertTrue(shown.publicWaitlistEnabled());
        verify(rental).setOpen(station.id(), true);
        assertTrue(entry(PublicSection.CALENDAR).shown());

        service.setShown(station.id(), PublicSection.CALENDAR, false);
        assertFalse(stationRepo.findById(station.id()).orElseThrow().publicCalendarEnabled());
    }

    @Test
    void aHiddenWikiGetsBackTheModeItHad() {
        stationRepo.updatePublicKbMode(station.id(), PublicKbMode.DENY_ALL);

        service.setShown(station.id(), PublicSection.KNOWLEDGE_BASE, false);
        assertEquals(
                PublicKbMode.OFF,
                stationRepo.findById(station.id()).orElseThrow().publicKbMode());
        assertFalse(entry(PublicSection.KNOWLEDGE_BASE).shown());

        service.setShown(station.id(), PublicSection.KNOWLEDGE_BASE, true);
        assertEquals(
                PublicKbMode.DENY_ALL,
                stationRepo.findById(station.id()).orElseThrow().publicKbMode());
    }

    @Test
    void aWikiNeverOpenOpensOnlyWhatWasChosenWhenShown() {
        stationRepo.updatePublicKbMode(station.id(), PublicKbMode.OFF);

        service.setShown(station.id(), PublicSection.KNOWLEDGE_BASE, true);

        assertEquals(
                PublicKbMode.DENY_ALL,
                stationRepo.findById(station.id()).orElseThrow().publicKbMode());
    }

    @Test
    void aWikiHiddenFromTheSettingsGetsBackTheModeSetThereLast() {
        stationRepo.updatePublicKbMode(station.id(), PublicKbMode.ALLOW_ALL);
        service.setShown(station.id(), PublicSection.KNOWLEDGE_BASE, false);
        service.setShown(station.id(), PublicSection.KNOWLEDGE_BASE, true);
        stationRepo.updatePublicKbMode(station.id(), PublicKbMode.DENY_ALL);
        stationRepo.updatePublicKbMode(station.id(), PublicKbMode.OFF);

        service.setShown(station.id(), PublicSection.KNOWLEDGE_BASE, true);

        assertEquals(
                PublicKbMode.DENY_ALL,
                stationRepo.findById(station.id()).orElseThrow().publicKbMode());
    }

    @Test
    void anAssociationsOwnStationHasNoBuiltInPagesHere() {
        var home = stationRepo.create("Sections Association Home " + System.nanoTime());
        stationRepo.markAsClusterHome(home.id());

        assertTrue(service.sections(home.id()).isEmpty());
        var refusal = assertThrows(
                RefusalResponse.class, () -> service.setShown(home.id(), PublicSection.KNOWLEDGE_BASE, false));
        assertEquals(PageRefusal.PUBLIC_SECTION_NOT_AVAILABLE, refusal.refusal());
    }

    @Test
    void theSealCannotBeHidden() {
        when(seals.authoritiesOfStation(station.id()))
                .thenReturn(
                        List.of(new SigningAuthorityInfo("1", "CN=Test", "AA", Instant.now(), Instant.now(), true)));

        var refusal =
                assertThrows(RefusalResponse.class, () -> service.setShown(station.id(), PublicSection.SEAL, false));
        assertEquals(PageRefusal.PUBLIC_SECTION_NOT_HIDEABLE, refusal.refusal());
        assertFalse(entry(PublicSection.SEAL).hideable());
    }

    @Test
    void theSettingsHoldOneEntryForEveryBuiltInPage() {
        service.rename(station.id(), PublicSection.BLOG, "Neues");

        var settings = service.settings(station.id());

        assertEquals(PublicSection.values().length, settings.size());
        assertTrue(settings.stream().anyMatch(setting -> "Neues".equals(setting.title())));
    }

    private PublicSectionService.SectionEntry entry(PublicSection section) {
        return service.sections(station.id()).stream()
                .filter(entry -> entry.section() == section)
                .findFirst()
                .orElseThrow();
    }
}
