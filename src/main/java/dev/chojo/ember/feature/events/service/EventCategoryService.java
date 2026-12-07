/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.entity.EventCategory;
import dev.chojo.ember.feature.events.repository.EventCategoryRepository;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Owns the categories events are grouped under, including their display order.
 */
@Singleton
public class EventCategoryService {
    private static final Logger log = LoggerFactory.getLogger(EventCategoryService.class);

    private final EventCategoryRepository categoryRepository;
    private final RestrictionService restrictions;

    @Inject
    public EventCategoryService(EventCategoryRepository categoryRepository, RestrictionService restrictions) {
        this.categoryRepository = categoryRepository;
        this.restrictions = restrictions;
    }

    /**
     * Finds an event category by its ID.
     *
     * @param id the ID
     * @return the category, if found
     */
    public Optional<EventCategory> findById(int id) {
        return categoryRepository.findById(id);
    }

    /**
     * Finds an event category of one station, so a category of another station reads as missing.
     *
     * @param stationId the station
     * @param id        the category ID
     * @return the category, if it exists at that station
     */
    public Optional<EventCategory> findAtStation(int stationId, int id) {
        return categoryRepository.findAtStation(stationId, id);
    }

    /**
     * Retrieves all event categories for a station.
     *
     * @param stationId the station ID
     * @return the list of categories
     */
    public List<EventCategory> findByStation(int stationId) {
        return categoryRepository.findByStation(stationId);
    }

    /**
     * Creates a new event category.
     *
     * @param stationId      the station ID
     * @param name           the category name
     * @param position       the display order position
     * @param maxShownEvents how many upcoming events of the category the overview shows, or null for all
     * @param isPublic       whether the category's events show on the public calendar
     * @param color          optional display color (#RRGGBB), or null
     * @return the created category
     */
    public EventCategory create(
            int stationId,
            String name,
            int position,
            @Nullable Integer maxShownEvents,
            boolean isPublic,
            @Nullable String color) {
        var category = categoryRepository.create(stationId, name, position, maxShownEvents, isPublic, color);
        log.info("Created event category {} for station {}", category.id(), stationId);
        return category;
    }

    /**
     * Updates an event category.
     *
     * @param id       the category ID
     * @param name     the new name
     * @param position the new position
     * @param color    the optional new display color (#RRGGBB), or null to clear
     * @return true if the category was updated
     */
    public boolean update(
            int id,
            String name,
            int position,
            @Nullable Integer maxShownEvents,
            boolean isPublic,
            @Nullable String color) {
        if (categoryRepository.update(id, name, position, maxShownEvents, isPublic, color)) {
            log.info("Updated event category {}", id);
            return true;
        }
        log.warn("Cannot update event category: category {} not found", id);
        return false;
    }

    /**
     * Deletes an event category by ID.
     *
     * @param id the category ID
     * @return true if the category was deleted
     */
    public boolean delete(int id) {
        if (categoryRepository.delete(id)) {
            log.info("Deleted event category {}", id);
            return true;
        }
        log.warn("Cannot delete event category: category {} not found", id);
        return false;
    }

    /**
     * Rewrites the display order of a station's event categories. Ids from another station are
     * ignored by the repository, so a caller cannot reorder a foreign station's categories.
     *
     * @param stationId  the owning station
     * @param orderedIds the category IDs in their new order
     */
    public void reorder(int stationId, List<Integer> orderedIds) {
        categoryRepository.reorder(stationId, orderedIds);
        log.info("Reordered {} event categories", orderedIds.size());
    }

    /**
     * Who manages a category.
     *
     * @param categoryId the category
     * @return its managers; an empty audience for a category without managers
     */
    public RestrictionAudience managersOf(int categoryId) {
        return restrictions.audienceOf(RestrictionType.EVENT_CATEGORY, categoryId);
    }

    /**
     * The managers of every category of a station, read at once.
     *
     * @param stationId the station
     * @return the managers per category id; a category without managers is missing
     */
    public Map<Integer, RestrictionAudience> managersAt(int stationId) {
        return restrictions.audiencesAt(RestrictionType.EVENT_CATEGORY, stationId);
    }

    /**
     * The categories of a station a member manages.
     *
     * @param stationId the station
     * @param memberId  the member
     * @return the ids of the categories whose managers take the member in
     */
    public Set<Integer> managedBy(int stationId, int memberId) {
        return restrictions.admittingAt(RestrictionType.EVENT_CATEGORY, stationId, memberId);
    }

    /**
     * Replaces who manages a category. Everybody named has to belong to the category's station.
     *
     * @param category the category, already known to be at the caller's station
     * @param managers the managers; an empty audience leaves the category to the holders of the
     *                 station-wide right
     */
    public void setManagers(EventCategory category, RestrictionAudience managers) {
        var checked = managers.distinct();
        if (!restrictions.ofStation(category.stationId(), checked)) {
            throw EventRefusal.EVENT_CATEGORY_MANAGERS_ELSEWHERE.raise();
        }
        restrictions.setAudience(RestrictionType.EVENT_CATEGORY, category.id(), checked);
        log.info("Set the managers of event category {}", category.id());
    }
}
