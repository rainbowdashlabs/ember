/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.page.service;

import dev.chojo.ember.api.refusal.PageRefusal;
import dev.chojo.ember.api.refusal.StationRefusal;
import dev.chojo.ember.feature.cluster.entity.StationKind;
import dev.chojo.ember.feature.knowledgebase.entity.PublicKbMode;
import dev.chojo.ember.feature.lending.service.RentalSettingsService;
import dev.chojo.ember.feature.page.entity.PublicSection;
import dev.chojo.ember.feature.page.entity.PublicSectionSetting;
import dev.chojo.ember.feature.page.repository.PageRepository;
import dev.chojo.ember.feature.page.repository.PublicSectionRepository;
import dev.chojo.ember.feature.signing.service.PublishedCertificates;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * The built-in pages of a station's public site, as its page list shows and arranges them.
 *
 * <p>Each built-in page sits among the station's own top-level pages, under its own name where the station gave it
 * one. Showing or hiding one sets the switch that already decides whether the page is on the public site, so the two
 * places never disagree: the station's switch for the calendar, the blog and the waiting list, the wiki's mode, and the
 * rental's open state. A hidden wiki remembers its mode and gets it back when it is shown again, since opening every
 * article where only some were open would publish what nobody chose to publish.
 *
 * <p>A built-in page is only there where the station can have it: its module is on, and the seal is there while the
 * station has sealed anything. An association's own station has none here: its wiki is governed by the association.
 */
@Singleton
public class PublicSectionService {
    private static final Logger log = LoggerFactory.getLogger(PublicSectionService.class);
    private static final int MAX_TITLE = 100;

    private final PublicSectionRepository repository;
    private final PageRepository pages;
    private final StationRepository stations;
    private final ModuleAvailability modules;
    private final RentalSettingsService rental;
    private final PublishedCertificates sealCertificates;

    @Inject
    public PublicSectionService(
            PublicSectionRepository repository,
            PageRepository pages,
            StationRepository stations,
            ModuleAvailability modules,
            RentalSettingsService rental,
            PublishedCertificates sealCertificates) {
        this.repository = repository;
        this.pages = pages;
        this.stations = stations;
        this.modules = modules;
        this.rental = rental;
        this.sealCertificates = sealCertificates;
    }

    /**
     * The built-in pages the station can have, in their order, each with whether it is on the public site.
     *
     * @param stationId the station
     * @return the built-in pages
     */
    public List<SectionEntry> sections(int stationId) {
        var station = station(stationId);
        var settings = repository.all(stationId);
        List<SectionEntry> entries = new ArrayList<>();
        for (var section : available(station)) {
            var setting = settings.get(section);
            entries.add(new SectionEntry(
                    section,
                    setting.title(),
                    setting.effectiveSortOrder(),
                    shown(station, section),
                    section.hideable()));
        }
        entries.sort(Comparator.comparingInt(SectionEntry::sortOrder));
        return entries;
    }

    /**
     * The name and place of every built-in page, whether the station can have it or not. The public site picks the
     * ones it shows from these.
     *
     * @param stationId the station
     * @return what the station set, one entry for every built-in page
     */
    public List<PublicSectionSetting> settings(int stationId) {
        return List.copyOf(repository.all(stationId).values());
    }

    /**
     * Gives a built-in page its own name, or its default name back where the name is empty.
     *
     * @param stationId the station
     * @param section   the built-in page
     * @param title     the name
     */
    public void rename(int stationId, PublicSection section, @Nullable String title) {
        requireAvailable(station(stationId), section);
        String name = title == null ? "" : title.strip();
        if (name.length() > MAX_TITLE) throw PageRefusal.PUBLIC_SECTION_TITLE_TOO_LONG.raise();
        repository.rename(stationId, section, name.isEmpty() ? null : name);
    }

    /**
     * Shows a built-in page on the public site or hides it, by setting the switch that decides it.
     *
     * @param stationId the station
     * @param section   the built-in page
     * @param shown     whether it is on the public site
     */
    public void setShown(int stationId, PublicSection section, boolean shown) {
        var station = station(stationId);
        requireAvailable(station, section);
        if (!section.hideable()) throw PageRefusal.PUBLIC_SECTION_NOT_HIDEABLE.raise();
        switch (section) {
            case BLOG -> stations.updatePublicBlogEnabled(stationId, shown);
            case CALENDAR -> stations.updatePublicCalendarEnabled(stationId, shown);
            case WAITING_LIST -> stations.updatePublicWaitlistEnabled(stationId, shown);
            case RENTAL -> rental.setOpen(stationId, shown);
            case KNOWLEDGE_BASE -> setKnowledgeBaseShown(station, shown);
            case SEAL -> throw PageRefusal.PUBLIC_SECTION_NOT_HIDEABLE.raise();
        }
        log.info("Station {} turned its public {} {}", stationId, section, shown ? "on" : "off");
    }

    private void setKnowledgeBaseShown(Station station, boolean shown) {
        PublicKbMode current = station.publicKbMode();
        if (shown == (current != PublicKbMode.OFF)) return;
        if (!shown) {
            Transactions.run(() -> {
                repository.keepRestoreValue(station.id(), PublicSection.KNOWLEDGE_BASE, current.name());
                stations.updatePublicKbMode(station.id(), PublicKbMode.OFF);
            });
            return;
        }
        var kept =
                repository.all(station.id()).get(PublicSection.KNOWLEDGE_BASE).restoreValue();
        stations.updatePublicKbMode(station.id(), restoredKbMode(kept));
    }

    /**
     * The mode a wiki shown again goes back to: the last one other than off, and where none is known the one that
     * opens only what was chosen one by one, which publishes nothing nobody chose.
     */
    private static PublicKbMode restoredKbMode(@Nullable String kept) {
        if (kept == null) return PublicKbMode.DENY_ALL;
        try {
            var mode = PublicKbMode.valueOf(kept);
            return mode == PublicKbMode.OFF ? PublicKbMode.DENY_ALL : mode;
        } catch (IllegalArgumentException e) {
            return PublicKbMode.DENY_ALL;
        }
    }

    /**
     * Puts the station's top-level pages and built-in pages into one order. Each entry names either a page or a
     * built-in page; their place in the list is their place on the public site. A page of another station is left
     * alone, and so are pages and built-in pages the list leaves out.
     *
     * @param stationId the station
     * @param order     the entries, top first
     */
    public void reorder(int stationId, @Nullable List<OrderEntry> order) {
        if (order == null) throw PageRefusal.PAGE_ORDER_NOT_READ.raise();
        for (var entry : order) {
            if (entry == null || (entry.pageId() == null) == (entry.section() == null)) {
                throw PageRefusal.PAGE_ORDER_NOT_READ.raise();
            }
        }
        Transactions.run(() -> {
            for (int index = 0; index < order.size(); index++) {
                var entry = order.get(index);
                if (entry.pageId() != null) {
                    pages.placeTopLevel(stationId, entry.pageId(), index);
                } else {
                    repository.place(stationId, entry.section(), index);
                }
            }
        });
    }

    private Station station(int stationId) {
        return stations.findById(stationId).orElseThrow(StationRefusal.STATION_NOT_HERE_ON_MANAGE::raise);
    }

    private void requireAvailable(Station station, PublicSection section) {
        if (!available(station).contains(section)) throw PageRefusal.PUBLIC_SECTION_NOT_AVAILABLE.raise();
    }

    private List<PublicSection> available(Station station) {
        Set<StationModule> off = modules.disabledAt(station.id());
        List<PublicSection> sections = new ArrayList<>();
        for (var section : PublicSection.values()) {
            if (available(station, section, off)) sections.add(section);
        }
        return sections;
    }

    private boolean available(Station station, PublicSection section, Set<StationModule> off) {
        if (station.stationKind() == StationKind.CLUSTER_HOME) return false;
        return switch (section) {
            case BLOG -> !StationModule.NEWS.isOffIn(off);
            case CALENDAR -> !StationModule.EVENTS.isOffIn(off);
            case KNOWLEDGE_BASE -> !StationModule.KNOWLEDGE_BASE.isOffIn(off);
            case RENTAL -> !StationModule.INVENTORY_RENTAL.isOffIn(off);
            case WAITING_LIST -> !StationModule.WAITING_LIST.isOffIn(off);
            case SEAL -> !sealCertificates.authoritiesOfStation(station.id()).isEmpty();
        };
    }

    private boolean shown(Station station, PublicSection section) {
        return switch (section) {
            case BLOG -> station.publicBlogEnabled();
            case CALENDAR -> station.publicCalendarEnabled();
            case KNOWLEDGE_BASE -> station.publicKbMode() != PublicKbMode.OFF;
            case RENTAL -> rental.settings(station.id()).enabled();
            case WAITING_LIST -> station.publicWaitlistEnabled();
            case SEAL -> true;
        };
    }

    /**
     * A built-in page as the page list shows it.
     *
     * @param section   which one
     * @param title     its own name, null for the default
     * @param sortOrder its place among the top-level pages
     * @param shown     whether it is on the public site
     * @param hideable  whether it can be hidden
     */
    public record SectionEntry(
            PublicSection section, @Nullable String title, int sortOrder, boolean shown, boolean hideable) {}

    /**
     * One place in the order of the top-level pages: a page or a built-in page, never both.
     *
     * @param pageId  the page, or null
     * @param section the built-in page, or null
     */
    public record OrderEntry(
            @Nullable Integer pageId, @Nullable PublicSection section) {}
}
