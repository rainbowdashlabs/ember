/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.restriction.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.knowledgebase.service.KbAccessService;
import dev.chojo.ember.feature.members.entity.MemberGroup;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.entity.UserTag;
import dev.chojo.ember.feature.members.repository.MemberGroupRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.repository.UserTagRepository;
import dev.chojo.ember.feature.members.service.MemberPermissionResolver;
import dev.chojo.ember.feature.members.service.PrivateTags;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMember;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionSelection;
import dev.chojo.ember.feature.restriction.RestrictionSet;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.restriction.repository.RestrictionRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Restriction business logic: resolves the member identity a restriction is evaluated against and
 * applies the manager bypass, which is handled in Java rather than SQL. All persistence goes
 * through {@link RestrictionRepository}.
 */
@Singleton
public class RestrictionService {
    private static final Logger log = LoggerFactory.getLogger(RestrictionService.class);

    private final RestrictionRepository restrictionRepository;
    private final StationMemberRepository stationMemberRepository;
    private final MemberGroupRepository memberGroupRepository;
    private final UserTagRepository userTagRepository;
    private final KbAccessService kbAccessService;
    private final MemberPermissionResolver permissionResolver;
    private final PrivateTags privateTags;

    @Inject
    public RestrictionService(
            RestrictionRepository restrictionRepository,
            StationMemberRepository stationMemberRepository,
            MemberGroupRepository memberGroupRepository,
            UserTagRepository userTagRepository,
            KbAccessService kbAccessService,
            MemberPermissionResolver permissionResolver,
            PrivateTags privateTags) {
        this.restrictionRepository = restrictionRepository;
        this.stationMemberRepository = stationMemberRepository;
        this.memberGroupRepository = memberGroupRepository;
        this.userTagRepository = userTagRepository;
        this.kbAccessService = kbAccessService;
        this.permissionResolver = permissionResolver;
        this.privateTags = privateTags;
    }

    /**
     * Whether a member manages the given entity type and so passes every restriction on it, decided
     * from the permissions they hold through every source.
     *
     * <p>For members who are not the one making the request, such as the people a guardian speaks
     * for. The requesting member's answer is already in their session.
     *
     * @param type     the restricted entity type
     * @param memberId the member
     * @return {@code true} where the member holds the type's manager permission
     */
    public boolean manages(RestrictionType type, int memberId) {
        return permissionResolver.resolve(memberId).contains(type.managerPermission());
    }

    /**
     * Loads the restrictions of an entity combined with the mode the owning entity stores.
     */
    public RestrictionSet findRestrictionSet(RestrictionType type, int entityId, RestrictionMode mode) {
        return new RestrictionSet(restrictionRepository.findRestrictions(type, entityId), mode);
    }

    /**
     * The audience the restrictions of an entity form, combined as the owning entity stores it.
     *
     * @param type     the restricted entity type
     * @param entityId the entity
     * @return the audience; one naming nobody where the entity carries no restriction
     */
    public RestrictionAudience audienceOf(RestrictionType type, int entityId) {
        return RestrictionAudience.of(
                findRestrictionSet(type, entityId, restrictionRepository.findMode(type, entityId)));
    }

    /**
     * Replaces the restrictions of an entity and how they combine, both or neither. A private tag is
     * refused as {@link #setRestrictions} refuses it.
     *
     * @param type     the restricted entity type
     * @param entityId the entity
     * @param audience the audience; one naming nobody clears it
     */
    public void setAudience(RestrictionType type, int entityId, RestrictionAudience audience) {
        var selection = audience.toSelection();
        var mode = Objects.requireNonNullElse(selection.mode(), RestrictionMode.AND);
        Transactions.run(() -> {
            setRestrictions(type, entityId, selection);
            restrictionRepository.setMode(type, entityId, mode);
        });
    }

    /**
     * Replaces all restrictions of an entity. A private tag is refused, because whoever the
     * restriction lets in would show who carries it.
     */
    public void setRestrictions(RestrictionType type, int entityId, RestrictionSelection selection) {
        privateTags.requireChoosable(selection.tagIds());
        restrictionRepository.setRestrictions(type, entityId, selection);
        log.info(
                "Restrictions of {} {} replaced: {} user type(s), {} group(s), {} tag(s), {} member(s), mode {}",
                type,
                entityId,
                selection.userTypes().size(),
                selection.groupIds().size(),
                selection.tagIds().size(),
                selection.memberIds().size(),
                selection.mode());
    }

    /**
     * Whether every group, tag and member an audience names belongs to the station.
     *
     * @param stationId the station
     * @param audience  the audience
     * @return whether nothing in it is of another station
     */
    public boolean ofStation(int stationId, RestrictionAudience audience) {
        var selection = audience.toSelection();
        return restrictionRepository.allOfStation(
                stationId, selection.groupIds(), selection.tagIds(), selection.memberIds());
    }

    /**
     * Whether an entity's restrictions name anybody and take the member in. Unlike {@link
     * #includes(RestrictionType, int, int)}, an entity without restrictions takes in nobody, for an audience
     * that names who runs something rather than who may see it.
     *
     * @param type     the restricted entity type
     * @param entityId the entity
     * @param memberId the member
     * @return whether the entity carries restrictions and they take the member in
     */
    public boolean restrictedTo(RestrictionType type, int entityId, int memberId) {
        return hasRestrictions(type, entityId) && includes(type, entityId, memberId);
    }

    /**
     * The entities of a station whose restrictions are set and take a member in. An entity without
     * restrictions takes in nobody, as {@link #restrictedTo} reads it.
     *
     * @param type      the restricted entity type, whose entity table carries a station
     * @param stationId the station
     * @param memberId  the member
     * @return the ids of the entities whose restrictions take the member in
     */
    public Set<Integer> admittingAt(RestrictionType type, int stationId, int memberId) {
        return restrictionRepository.admittingAt(type, stationId, memberId);
    }

    /**
     * The audiences of every entity of a station, read at once.
     *
     * @param type      the restricted entity type, whose entity table carries a station
     * @param stationId the station
     * @return the audience per entity id; an entity without restrictions is missing
     */
    public Map<Integer, RestrictionAudience> audiencesAt(RestrictionType type, int stationId) {
        return restrictionRepository.audiencesAt(type, stationId);
    }

    /**
     * Whether an entity carries any restriction at all.
     */
    public boolean hasRestrictions(RestrictionType type, int entityId) {
        return restrictionRepository.hasRestrictions(type, entityId);
    }

    /**
     * The current members of a station who may open an entity: those its restrictions take in, plus
     * the members holding the manager permission of the entity type, who bypass restrictions.
     *
     * <p>Each member is decided by the rule the access check itself applies, so nobody is notified about
     * an entity they cannot open. Knowledge base items follow the knowledge base's own walk down the
     * folder tree; everything else goes through the {@code check_restriction} database function.
     *
     * @return the members, or empty where the entity carries no restriction and every member passes
     */
    public Optional<Set<Integer>> findMembersPassingRestriction(RestrictionType type, int entityId, int stationId) {
        var managerIds = stationMemberRepository.findMembersWithPermission(stationId, type.managerPermission()).stream()
                .map(StationMember::id)
                .collect(Collectors.toSet());

        return switch (type) {
            case KB_FOLDER -> Optional.of(kbAccessService.readers(kbAccessOf(stationId, managerIds), entityId, null));
            case KB_FILE -> Optional.of(kbAccessService.readers(kbAccessOf(stationId, managerIds), null, entityId));
            default -> {
                if (!restrictionRepository.hasRestrictions(type, entityId)) yield Optional.empty();
                var memberIds = new HashSet<>(restrictionRepository.findMatchingMembers(
                        type, entityId, restrictionRepository.findMode(type, entityId), stationId));
                memberIds.addAll(managerIds);
                yield Optional.of(memberIds);
            }
        };
    }

    /**
     * The knowledge base access context of every current member of a station. Only the manage right
     * is carried, because the station-wide edit right changes what a member may do with an item,
     * never whether they may read it.
     */
    private List<KbAccessService.MemberAccess> kbAccessOf(int stationId, Set<Integer> managerIds) {
        return restrictionRepository.findStationMembers(stationId).stream()
                .map(member -> new KbAccessService.MemberAccess(
                        member.memberId(),
                        member.userType(),
                        member.groupIds(),
                        member.tagIds(),
                        false,
                        managerIds.contains(member.memberId())))
                .toList();
    }

    /**
     * Checks whether a member passes the restrictions of an entity. The manager permission is
     * checked first and bypasses restrictions entirely; everything else is resolved by the
     * database function.
     *
     * @param memberPermissions the permissions the member holds in the entity's station
     */
    public boolean checkRestriction(
            RestrictionType type, int entityId, int memberId, Set<StationPermission> memberPermissions) {
        if (memberPermissions.contains(type.managerPermission())) {
            return true;
        }
        return includes(type, entityId, memberId);
    }

    /**
     * Whether an entity's restrictions take in a member, with no manager bypass.
     *
     * <p>This is whom an entity is meant for rather than who may look at it. A manager may open
     * every restricted form, which does not make them one of the people it asks to answer, so
     * anything that asks somebody to act reads this and not {@link #checkRestriction}.
     *
     * @param type     the restricted entity type
     * @param entityId the entity
     * @param memberId the member
     * @return {@code true} where the entity has no restrictions or the member passes them
     */
    public boolean includes(RestrictionType type, int entityId, int memberId) {
        return includes(type, entityId, memberOf(memberId).orElse(null));
    }

    /**
     * Whether an entity's restrictions take in a member read before, as {@link #includes(RestrictionType,
     * int, int)} answers it, for a caller that asks about several entities for one member.
     *
     * @param type     the restricted entity type
     * @param entityId the entity
     * @param member   the member as {@link #memberOf(int)} read them, or null where there is no such member
     * @return {@code true} where the member exists and the entity has no restrictions or the member passes them
     */
    public boolean includes(RestrictionType type, int entityId, @Nullable RestrictionMember member) {
        if (member == null) return false;
        RestrictionMode mode = restrictionRepository.findMode(type, entityId);
        return restrictionRepository.matches(type, entityId, mode, member);
    }

    /**
     * The current members of a station an entity's restrictions take in, with no manager bypass, in one read.
     *
     * @param type      the restricted entity type
     * @param entityId  the entity
     * @param stationId the station whose members are asked about
     * @return the ids of the members taken in
     */
    public Set<Integer> matchingMembers(RestrictionType type, int entityId, int stationId) {
        return restrictionRepository.findMatchingMembers(
                type, entityId, restrictionRepository.findMode(type, entityId), stationId);
    }

    /**
     * Members of a station as restrictions see them, former ones included: every member, or only those of
     * the given members who belong to the station.
     *
     * @param stationId the station
     * @param memberIds the members asked about, or null for every member of the station
     * @return one per member of the station found
     */
    public List<RestrictionMember> membersAt(int stationId, @Nullable Collection<Integer> memberIds) {
        return restrictionRepository.findAtStation(stationId, memberIds);
    }

    /**
     * The current members of a station an audience takes in, with no manager bypass.
     *
     * @param stationId the station
     * @param audience  the audience; one naming nobody takes in every current member
     * @return the members' ids
     */
    public List<Integer> membersIn(int stationId, RestrictionAudience audience) {
        return restrictionRepository.findStationMembers(stationId).stream()
                .filter(audience::includes)
                .map(RestrictionMember::memberId)
                .toList();
    }

    /**
     * The current members of a station each of several audiences takes in, with no manager bypass, reading the
     * station's members once.
     *
     * @param stationId the station
     * @param audiences the audiences by key; one naming nobody takes in every current member
     * @param <K>       what the audiences are keyed by
     * @return the members' ids by the key of their audience
     */
    public <K> Map<K, List<Integer>> membersIn(int stationId, Map<K, RestrictionAudience> audiences) {
        var members = restrictionRepository.findStationMembers(stationId);
        var result = new HashMap<K, List<Integer>>();
        audiences.forEach((key, audience) -> result.put(
                key,
                members.stream()
                        .filter(audience::includes)
                        .map(RestrictionMember::memberId)
                        .toList()));
        return result;
    }

    /**
     * What a restriction can name of several members, as {@link #memberOf(int)} reads it for one, in one
     * read.
     *
     * @param memberIds the members
     * @return the members as restrictions see them, by member; one that does not exist is absent
     */
    public Map<Integer, RestrictionMember> membersOf(Collection<Integer> memberIds) {
        var members = new HashMap<Integer, RestrictionMember>();
        restrictionRepository.findMembers(memberIds).forEach(member -> members.put(member.memberId(), member));
        return members;
    }

    /**
     * What a restriction can name of a member: their user type, groups and tags.
     *
     * @param memberId the member
     * @return the member as restrictions see them, or empty where there is no such member
     */
    public Optional<RestrictionMember> memberOf(int memberId) {
        return stationMemberRepository
                .findById(memberId)
                .map(member -> new RestrictionMember(
                        memberId,
                        member.userType(),
                        memberGroupRepository.findGroupsForMember(memberId).stream()
                                .map(MemberGroup::id)
                                .toList(),
                        PrivateTags.withoutPrivate(userTagRepository.findTagsForMember(memberId)).stream()
                                .map(UserTag::id)
                                .toList()));
    }
}
