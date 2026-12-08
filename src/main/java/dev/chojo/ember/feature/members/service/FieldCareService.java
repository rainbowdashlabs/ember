/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.feature.members.entity.FieldCare;
import dev.chojo.ember.feature.members.entity.FieldCareAccess;
import dev.chojo.ember.feature.members.repository.FieldCareRepository;
import dev.chojo.ember.feature.members.repository.MemberGroupRepository;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

import static org.slf4j.LoggerFactory.getLogger;

/**
 * Which member groups look after a station's profile fields, as the configuration screens set and show it.
 */
@Singleton
public class FieldCareService {
    private static final Logger log = getLogger(FieldCareService.class);

    private final FieldCareRepository care;
    private final ProfileFieldRepository fields;
    private final MemberGroupRepository groups;

    @Inject
    public FieldCareService(FieldCareRepository care, ProfileFieldRepository fields, MemberGroupRepository groups) {
        this.care = care;
        this.fields = fields;
        this.groups = groups;
    }

    /**
     * The groups looking after one field of the station.
     *
     * @param stationId the station
     * @param fieldId   the field
     * @return its caretakers
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link GeneralRefusal#NOT_HERE_OR_NOT_YOURS} for a
     *                                                     field of another station
     */
    public List<FieldCare> caretakersOf(int stationId, int fieldId) {
        requireFieldHere(stationId, fieldId);
        return care.findByField(fieldId);
    }

    /**
     * Replaces the groups looking after one field of the station. A group named twice keeps the last access.
     *
     * <p>Whoever configures the fields gives a group no more than they reach themselves: reading needs
     * {@link StationPermission#MEMBER_READ} and writing {@link StationPermission#MEMBER_EDIT}. A group keeping
     * the access it already had, or losing some, needs neither, so somebody who only configures fields can
     * still save a field others gave caretakers, and take caretakers away.
     *
     * @param stationId  the station
     * @param fieldId    the field
     * @param caretakers the groups from now on, each with how far it reaches
     * @param held       the permissions of whoever sets them, expanded
     * @return the caretakers as saved
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link GeneralRefusal#NOT_HERE_OR_NOT_YOURS} for a
     *                                                     field of another station,
     *                                                     {@link MemberRefusal#PROFILE_FIELD_GROUP_NOT_HERE} for a
     *                                                     group of another station,
     *                                                     {@link MemberRefusal#FIELD_CARE_GRANTS_MORE_THAN_YOURS}
     *                                                     for more than the caller reaches
     */
    public List<FieldCare> replace(
            int stationId, int fieldId, List<FieldCare> caretakers, Set<StationPermission> held) {
        requireFieldHere(stationId, fieldId);
        var before = new HashMap<Integer, FieldCareAccess>();
        care.findByField(fieldId).forEach(entry -> before.put(entry.groupId(), entry.access()));
        var access = new LinkedHashMap<Integer, FieldCareAccess>();
        for (var caretaker : caretakers) {
            requireGroupHere(stationId, caretaker.groupId());
            access.put(caretaker.groupId(), caretaker.access());
        }
        access.forEach((groupId, level) -> requireMayGrant(before.get(groupId), level, held));
        care.replaceForField(fieldId, access);
        log.info("Profile field {} is looked after by groups {}", fieldId, access);
        return care.findByField(fieldId);
    }

    private static void requireMayGrant(
            @Nullable FieldCareAccess before, FieldCareAccess after, Set<StationPermission> held) {
        if (before == FieldCareAccess.EDIT || before == after) return;
        var needed = after.writes() ? StationPermission.MEMBER_EDIT : StationPermission.MEMBER_READ;
        if (!held.contains(needed)) throw MemberRefusal.FIELD_CARE_GRANTS_MORE_THAN_YOURS.raise();
    }

    /**
     * The fields one group of the station looks after.
     *
     * @param stationId the station
     * @param groupId   the group
     * @return what it looks after
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link GeneralRefusal#NOT_HERE_OR_NOT_YOURS} for a
     *                                                     group of another station
     */
    public List<FieldCare> caredBy(int stationId, int groupId) {
        if (!groupHere(stationId, groupId)) throw GeneralRefusal.NOT_HERE_OR_NOT_YOURS.raise();
        return care.findByGroup(groupId);
    }

    private void requireFieldHere(int stationId, int fieldId) {
        if (fields.findById(fieldId)
                .filter(field -> field.stationId() == stationId)
                .isEmpty()) {
            throw GeneralRefusal.NOT_HERE_OR_NOT_YOURS.raise();
        }
    }

    private void requireGroupHere(int stationId, int groupId) {
        if (!groupHere(stationId, groupId)) throw MemberRefusal.PROFILE_FIELD_GROUP_NOT_HERE.raise();
    }

    private boolean groupHere(int stationId, int groupId) {
        return groups.findById(groupId)
                .filter(group -> group.stationId() == stationId)
                .isPresent();
    }
}
