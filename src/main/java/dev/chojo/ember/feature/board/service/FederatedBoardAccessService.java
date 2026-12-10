/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.board.service;

import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.board.entity.AccessData;
import dev.chojo.ember.feature.board.entity.BoardReach;
import dev.chojo.ember.feature.board.entity.BoardShareMode;
import dev.chojo.ember.feature.board.repository.FederatedBoardRepository;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.members.entity.MemberGroup;
import dev.chojo.ember.feature.members.entity.UserTag;
import dev.chojo.ember.feature.members.service.MemberGroupService;
import dev.chojo.ember.feature.members.service.StationMemberService;
import dev.chojo.ember.feature.members.service.UserTagService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Decides what a local member may do on a board owned by a federation partner.
 * Combines the share mode the owning station granted with the view and edit overrides the local
 * station configured on top of it.
 */
@Singleton
public class FederatedBoardAccessService {
    private final FederatedBoardService federatedBoardService;
    private final FederatedBoardRepository federatedBoardRepository;
    private final BoardService boardService;
    private final FederationRepository federationRepository;
    private final StationRepository stationRepository;
    private final StationMemberService memberService;
    private final MemberGroupService groupService;
    private final UserTagService tagService;

    @Inject
    public FederatedBoardAccessService(
            FederatedBoardService federatedBoardService,
            FederatedBoardRepository federatedBoardRepository,
            BoardService boardService,
            FederationRepository federationRepository,
            StationRepository stationRepository,
            StationMemberService memberService,
            MemberGroupService groupService,
            UserTagService tagService) {
        this.federatedBoardService = federatedBoardService;
        this.federatedBoardRepository = federatedBoardRepository;
        this.boardService = boardService;
        this.federationRepository = federationRepository;
        this.stationRepository = stationRepository;
        this.memberService = memberService;
        this.groupService = groupService;
        this.tagService = tagService;
    }

    /**
     * How a board of this instance reaches the station of one of its partner rows. The grants are kept on the
     * owning station's row of the reader, so the reader's own row is turned round first: from the reader's side
     * it points at the owner, and only the owner's row carries the targets and the group links that decide.
     *
     * @param partnerId the reading station's row of the owning partner
     * @param boardId   the board
     * @return the reach, empty where the board does not reach the reading station
     */
    public Optional<BoardReach> getEffectiveReach(int partnerId, int boardId) {
        var partner = federationRepository.findPartnerById(partnerId).orElse(null);
        if (partner == null) return Optional.empty();
        var readerUid = stationRepository.findById(partner.stationId()).map(Station::uid);
        var board = boardService.findById(boardId);
        if (readerUid.isEmpty() || board.isEmpty()) return Optional.empty();
        return federationRepository
                .findPartnerByStationAndRemoteUid(board.get().stationId(), readerUid.get())
                .flatMap(owners -> federatedBoardService.findReach(boardId, owners.id()));
    }

    /**
     * The widest mode a board of this instance reaches the station of one of its partner rows in.
     *
     * @param partnerId the reading station's row of the owning partner
     * @param boardId   the board
     * @return the mode, empty where the board does not reach the reading station
     */
    public Optional<BoardShareMode> getEffectiveShareMode(int partnerId, int boardId) {
        return getEffectiveReach(partnerId, boardId).map(BoardReach::shareMode);
    }

    /**
     * Checks if a member passes the local view override (if one exists).
     * Returns true if no override is set (all members can view).
     *
     * @param partnerId      the partner record id
     * @param remoteBoardUid the board uid on the partner station
     * @param memberId       the local member id
     * @return whether the member passes
     */
    public boolean passesLocalViewOverride(int partnerId, UUID remoteBoardUid, int memberId) {
        if (!federatedBoardRepository.hasLocalViewOverride(partnerId, remoteBoardUid)) return true;
        var override = federatedBoardRepository.findLocalViewOverride(partnerId, remoteBoardUid);
        return matchesAccess(memberId, override);
    }

    /**
     * Checks if a member passes the local edit override (if one exists).
     * Returns true if no override is set.
     *
     * @param partnerId      the partner record id
     * @param remoteBoardUid the board uid on the partner station
     * @param memberId       the local member id
     * @return whether the member passes
     */
    public boolean passesLocalEditOverride(int partnerId, UUID remoteBoardUid, int memberId) {
        if (!federatedBoardRepository.hasLocalEditOverride(partnerId, remoteBoardUid)) return true;
        var override = federatedBoardRepository.findLocalEditOverride(partnerId, remoteBoardUid);
        return matchesAccess(memberId, override);
    }

    /**
     * Full view access check. The board must be shared with this partner. A local view override
     * replaces the shared requirement entirely, otherwise some grant has to admit the member's user type.
     *
     * @param partnerId      the partner record id
     * @param remoteBoardUid the board uid on the partner station
     * @param boardId        the board id
     * @param memberId       the local member id
     * @return whether the member may view the board
     */
    public boolean canView(int partnerId, UUID remoteBoardUid, int boardId, int memberId) {
        var reach = getEffectiveReach(partnerId, boardId);
        if (reach.isEmpty()) return false;

        if (federatedBoardRepository.hasLocalViewOverride(partnerId, remoteBoardUid)) {
            var override = federatedBoardRepository.findLocalViewOverride(partnerId, remoteBoardUid);
            return matchesAccess(memberId, override);
        }

        return admitted(reach.get()::readableBy, memberId);
    }

    /**
     * Full write access check. Some grant must be FULL and the member must pass the view check. A local edit
     * override then decides; without one, some FULL grant has to admit the member's user type.
     *
     * @param partnerId      the partner record id
     * @param remoteBoardUid the board uid on the partner station
     * @param boardId        the board id
     * @param memberId       the local member id
     * @return whether the member may write on the board
     */
    public boolean canWrite(int partnerId, UUID remoteBoardUid, int boardId, int memberId) {
        var reach = getEffectiveReach(partnerId, boardId);
        if (reach.isEmpty() || reach.get().shareMode() != BoardShareMode.FULL) return false;

        if (!canView(partnerId, remoteBoardUid, boardId, memberId)) return false;

        if (federatedBoardRepository.hasLocalEditOverride(partnerId, remoteBoardUid)) {
            var editOverride = federatedBoardRepository.findLocalEditOverride(partnerId, remoteBoardUid);
            return matchesAccess(memberId, editOverride);
        }
        return admitted(reach.get()::writableBy, memberId);
    }

    /**
     * Stores the local view override for a federated board.
     *
     * @param partnerId      the partner record id
     * @param remoteBoardUid the board uid on the partner station
     * @param access         the access requirement
     */
    public void setLocalViewOverride(int partnerId, UUID remoteBoardUid, AccessData access) {
        federatedBoardService.setLocalViewOverride(partnerId, remoteBoardUid, access);
    }

    /**
     * Stores the local edit override for a federated board.
     *
     * @param partnerId      the partner record id
     * @param remoteBoardUid the board uid on the partner station
     * @param access         the access requirement
     */
    public void setLocalEditOverride(int partnerId, UUID remoteBoardUid, AccessData access) {
        federatedBoardService.setLocalEditOverride(partnerId, remoteBoardUid, access);
    }

    /**
     * Returns the local view override for a federated board.
     *
     * @param partnerId      the partner record id
     * @param remoteBoardUid the board uid on the partner station
     * @return the access requirement
     */
    public AccessData getLocalViewOverride(int partnerId, UUID remoteBoardUid) {
        return federatedBoardRepository.findLocalViewOverride(partnerId, remoteBoardUid);
    }

    /**
     * Returns the local edit override for a federated board.
     *
     * @param partnerId      the partner record id
     * @param remoteBoardUid the board uid on the partner station
     * @return the access requirement
     */
    public AccessData getLocalEditOverride(int partnerId, UUID remoteBoardUid) {
        return federatedBoardRepository.findLocalEditOverride(partnerId, remoteBoardUid);
    }

    /**
     * Whether the grants admit a member. What admits the plain user type admits everybody, so the member is
     * only looked up where the grants are limited to user types.
     */
    private boolean admitted(Predicate<StationUserType> grants, int memberId) {
        if (grants.test(StationUserType.MEMBER)) return true;
        return memberService
                .findById(memberId)
                .map(member -> grants.test(member.userType()))
                .orElse(false);
    }

    private boolean matchesAccess(int memberId, AccessData access) {
        if (!access.userTypes().isEmpty()) {
            var member = memberService.findById(memberId);
            if (member.isPresent() && access.userTypes().contains(member.get().userType())) return true;
        }
        if (!access.groupIds().isEmpty()) {
            var memberGroupIds = groupService.findGroupsForMember(memberId).stream()
                    .map(MemberGroup::id)
                    .toList();
            if (memberGroupIds.stream().anyMatch(access.groupIds()::contains)) return true;
        }
        if (!access.tagIds().isEmpty()) {
            var memberTagIds = tagService.findTagsForMember(memberId).stream()
                    .map(UserTag::id)
                    .toList();
            return memberTagIds.stream().anyMatch(access.tagIds()::contains);
        }
        return false;
    }
}
