/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.station.service;

import dev.chojo.ember.feature.cluster.entity.StationKind;
import dev.chojo.ember.feature.form.service.FormService;
import dev.chojo.ember.feature.knowledgebase.entity.PublicKbMode;
import dev.chojo.ember.feature.lending.service.RentalOpenness;
import dev.chojo.ember.feature.news.service.NewsService;
import dev.chojo.ember.feature.page.entity.PublicSection;
import dev.chojo.ember.feature.page.entity.PublicSectionSetting;
import dev.chojo.ember.feature.page.repository.PublicSectionRepository;
import dev.chojo.ember.feature.page.service.PageService;
import dev.chojo.ember.feature.signing.entity.SigningAuthorityInfo;
import dev.chojo.ember.feature.signing.service.PublishedCertificates;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.waitinglist.service.WaitingListService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The built-in pages a station's public site links to: only the ones it shows, under the name the station gave
 * them and in the place it put them.
 */
class PublicStationSectionsTest {
    private static final int STATION_ID = 7;

    @Test
    void theSiteLinksTheBuiltInPagesItShowsByTheirOwnNameAndPlace() {
        var station = mock(Station.class);
        when(station.id()).thenReturn(STATION_ID);
        when(station.uid()).thenReturn(UUID.fromString("00000000-0000-0000-0000-000000000007"));
        when(station.name()).thenReturn("FF Nord");
        when(station.stationKind()).thenReturn(StationKind.REGULAR);
        when(station.publicKbMode()).thenReturn(PublicKbMode.OFF);
        when(station.publicCalendarEnabled()).thenReturn(true);
        when(station.defaultTheme()).thenReturn("default");
        var stations = mock(StationRepository.class);
        when(stations.findByAddress("nord")).thenReturn(Optional.of(station));
        var rental = mock(RentalOpenness.class);
        when(rental.isOpen(STATION_ID)).thenReturn(true);
        var seals = mock(PublishedCertificates.class);
        when(seals.authoritiesOfStation(STATION_ID))
                .thenReturn(
                        List.of(new SigningAuthorityInfo("1", "CN=Nord", "AA", Instant.now(), Instant.now(), true)));
        var modules = mock(ModuleAvailability.class);
        when(modules.disabledAt(anyInt())).thenReturn(Set.of());
        var sections = mock(PublicSectionRepository.class);
        Map<PublicSection, PublicSectionSetting> settings = new EnumMap<>(PublicSection.class);
        for (var section : PublicSection.values()) settings.put(section, PublicSectionSetting.unset(section));
        settings.put(PublicSection.SEAL, new PublicSectionSetting(PublicSection.SEAL, null, 0, null));
        settings.put(PublicSection.CALENDAR, new PublicSectionSetting(PublicSection.CALENDAR, "Termine", 3, null));
        settings.put(PublicSection.BLOG, new PublicSectionSetting(PublicSection.BLOG, "Neues", 1, null));
        when(sections.all(STATION_ID)).thenReturn(settings);
        var service = new PublicStationInfoService(
                stations,
                mock(StationLogoService.class),
                mock(PageService.class),
                mock(WaitingListService.class),
                mock(NewsService.class),
                mock(FormService.class),
                seals,
                modules,
                rental,
                sections);

        var links = service.info("nord").sections();

        assertEquals(
                List.of(
                        new PublicStationInfoService.PublicSectionLink(PublicSection.SEAL, null, 0),
                        new PublicStationInfoService.PublicSectionLink(PublicSection.CALENDAR, "Termine", 3),
                        new PublicStationInfoService.PublicSectionLink(
                                PublicSection.RENTAL, null, PublicSection.RENTAL.defaultSortOrder())),
                links,
                "the blog shows nothing, so it is not linked whatever it is called");
    }
}
