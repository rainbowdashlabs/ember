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
import dev.chojo.ember.feature.board.entity.FederationBoardBookmark;
import dev.chojo.ember.feature.board.entity.FederationBoardShare;
import dev.chojo.ember.feature.board.entity.FederationBoardShareGroupTarget;
import dev.chojo.ember.feature.board.entity.FederationBoardShareTarget;
import dev.chojo.ember.feature.board.entity.GroupShareConfig;
import dev.chojo.ember.feature.board.repository.FederatedBoardRepository;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.members.service.PrivateTags;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Manages board sharing configuration and federated operations on the owning station.
 * Handles share targets (per-partner mode), federated edit roles, federated assignees,
 * comment authors, creators, watchers, and bookmarks.
 */
@Singleton
public class FederatedBoardService {
    private static final Logger log = LoggerFactory.getLogger(FederatedBoardService.class);

    private final FederatedBoardRepository repository;
    private final PrivateTags privateTags;
    private final ShareGroupTargets groupTargets;

    @Inject
    public FederatedBoardService(
            FederatedBoardRepository repository, PrivateTags privateTags, ShareGroupTargets groupTargets) {
        this.repository = repository;
        this.privateTags = privateTags;
        this.groupTargets = groupTargets;
    }

    /**
     * Shares a board with the partners given, replacing the partners it was shared with and leaving its
     * federation groups as they are.
     *
     * @param boardId        the board
     * @param partnerConfigs the partners with the access each gets
     */
    public void shareBoard(int boardId, List<PartnerShareConfig> partnerConfigs) {
        writeShare(boardId, partnerConfigs, null);
    }

    /**
     * Shares a board with the partners and federation groups given, replacing whom it was shared with.
     *
     * @param stationId      the station owning the board
     * @param boardId        the board
     * @param partnerConfigs the partners with the access each gets
     * @param groups         the federation groups with the access each gets, {@code null} for none
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the station is no member of a group given that
     *                                                     the board did not target already
     */
    public void shareBoard(
            int stationId, int boardId, List<PartnerShareConfig> partnerConfigs, @Nullable List<GroupShare> groups) {
        writeShare(boardId, partnerConfigs, resolveGroups(stationId, boardId, groups));
    }

    private List<GroupShareConfig> resolveGroups(int stationId, int boardId, @Nullable List<GroupShare> groups) {
        if (groups == null || groups.isEmpty()) return List.of();
        var stored = findShareGroupTargets(boardId).stream()
                .map(FederationBoardShareGroupTarget::groupUid)
                .toList();
        var ids = groupTargets.resolveByUid(
                stationId, groups.stream().map(GroupShare::groupUid).toList(), stored);
        var configs = new ArrayList<GroupShareConfig>();
        for (var group : groups) {
            Integer id = ids.get(group.groupUid());
            if (id == null || configs.stream().anyMatch(known -> known.groupId() == id)) continue;
            configs.add(new GroupShareConfig(
                    id,
                    Objects.requireNonNullElse(group.shareMode(), BoardShareMode.READ_ONLY),
                    Objects.requireNonNullElse(group.requiredUserType(), StationUserType.MEMBER)));
        }
        return configs;
    }

    private void writeShare(
            int boardId, List<PartnerShareConfig> partnerConfigs, @Nullable List<GroupShareConfig> groups) {
        var share = repository.findShare(boardId).orElseGet(() -> repository.createShare(boardId));
        repository.clearShareTargets(share.id());
        for (var config : partnerConfigs) {
            repository.setShareTarget(
                    share.id(),
                    config.partnerId(),
                    config.shareMode(),
                    config.requiredUserType() != null ? config.requiredUserType() : StationUserType.MEMBER);
        }
        if (groups != null) repository.setShareGroupTargets(share.id(), groups);
        log.info("Shared board {} with {} partner(s)", boardId, partnerConfigs.size());
    }

    /**
     * The federation groups a board is shared with, each with its access.
     *
     * @param boardId the board
     * @return the group targets, none where the board is not shared
     */
    public List<FederationBoardShareGroupTarget> findShareGroupTargets(int boardId) {
        return repository
                .findShare(boardId)
                .map(share -> repository.findShareGroupTargets(share.id()))
                .orElse(List.of());
    }

    /**
     * How a board reaches one partner, by a target aimed at it or through a federation group.
     *
     * @param boardId   the board
     * @param partnerId the owning station's row of the partner
     * @return the reach, empty where the board does not reach the partner
     */
    public Optional<BoardReach> findReach(int boardId, int partnerId) {
        return repository.findReach(boardId, partnerId);
    }

    /**
     * Every partner a board reaches, with the mode it reaches it in.
     *
     * @param boardId the board
     * @return the share mode per partner row
     */
    public Map<Integer, BoardShareMode> findReachedPartners(int boardId) {
        return repository.findReachedPartners(boardId);
    }

    public void unshareBoard(int boardId) {
        repository.deleteShare(boardId);
        log.info("Unshared board {}", boardId);
    }

    public Optional<FederationBoardShare> findShare(int boardId) {
        return repository.findShare(boardId);
    }

    public List<FederationBoardShareTarget> findShareTargets(int boardId) {
        return repository
                .findShare(boardId)
                .map(s -> repository.findShareTargets(s.id()))
                .orElse(List.of());
    }

    /**
     * The widest mode a board reaches a partner in, the access of the partner station as a whole.
     *
     * @param boardId   the board
     * @param partnerId the owning station's row of the partner
     * @return the mode, empty where the board does not reach the partner
     */
    public Optional<BoardShareMode> getShareMode(int boardId, int partnerId) {
        return repository.findReach(boardId, partnerId).map(BoardReach::shareMode);
    }

    public List<Integer> findSharedBoardIds(int partnerId) {
        return repository.findSharedBoardIds(partnerId);
    }

    public boolean isSharedWith(int boardId, int partnerId) {
        return repository.findReach(boardId, partnerId).isPresent();
    }

    public boolean canFederatedView(int boardId, int partnerId) {
        return repository.findReach(boardId, partnerId).isPresent();
    }

    /**
     * Whether a partner station may work on a board at all: some grant it gets is full. Which of its members
     * that grant admits is decided at the partner, which knows them.
     *
     * @param boardId   the board
     * @param partnerId the owning station's row of the partner
     * @return true where some grant is full
     */
    public boolean canFederatedWrite(int boardId, int partnerId) {
        return getShareMode(boardId, partnerId)
                .map(mode -> mode == BoardShareMode.FULL)
                .orElse(false);
    }

    public boolean canFederatedEdit(int boardId, int partnerId, List<StationUserType> partnerUserTypes) {
        if (!canFederatedWrite(boardId, partnerId)) return false;
        if (!repository.hasFederatedEditUserTypes(boardId)) return true;
        var allowedUserTypes = repository.findFederatedEditUserTypes(boardId);
        return partnerUserTypes.stream().anyMatch(allowedUserTypes::contains);
    }

    public void setFederatedEditUserTypes(int boardId, List<StationUserType> userTypes) {
        repository.setFederatedEditUserTypes(boardId, userTypes);
        log.info("Updated federated edit user types for board {} ({} entries)", boardId, userTypes.size());
    }

    public List<StationUserType> findFederatedEditUserTypes(int boardId) {
        return repository.findFederatedEditUserTypes(boardId);
    }

    public FederationBoardBookmark createBookmark(
            int memberId,
            int partnerId,
            UUID remoteBoardUid,
            String remoteBoardName,
            String remoteBoardShortKey,
            BoardShareMode shareMode) {
        var bookmark = repository.createBookmark(
                memberId, partnerId, remoteBoardUid, remoteBoardName, remoteBoardShortKey, shareMode);
        log.info("Created board bookmark {} for member {} (partner {})", bookmark.id(), memberId, partnerId);
        return bookmark;
    }

    public void deleteBookmark(int bookmarkId, int memberId) {
        repository.deleteBookmark(bookmarkId, memberId);
        log.info("Deleted board bookmark {} of member {}", bookmarkId, memberId);
    }

    public void deleteBookmarkByBoard(int memberId, int partnerId, UUID remoteBoardUid) {
        repository.deleteBookmarkByBoard(memberId, partnerId, remoteBoardUid);
        log.info(
                "Deleted board bookmark for member {} (partner {}, remote board {})",
                memberId,
                partnerId,
                remoteBoardUid);
    }

    public List<FederationBoardBookmark> findBookmarks(int memberId) {
        return repository.findBookmarks(memberId);
    }

    public void updateBookmarkName(int partnerId, UUID remoteBoardUid, String newName, String newShortKey) {
        repository.updateBookmarkName(partnerId, remoteBoardUid, newName, newShortKey);
        log.info("Updated bookmark name for partner {} (remote board {})", partnerId, remoteBoardUid);
    }

    public void deleteBookmarksByBoard(int partnerId, UUID remoteBoardUid) {
        repository.deleteBookmarksByBoard(partnerId, remoteBoardUid);
        log.info("Deleted bookmarks for partner {} (remote board {})", partnerId, remoteBoardUid);
    }

    public void updateBookmarkShareMode(int partnerId, UUID remoteBoardUid, BoardShareMode shareMode) {
        repository.updateBookmarkShareMode(partnerId, remoteBoardUid, shareMode);
        log.info(
                "Updated bookmark share mode for partner {} (remote board {}) to {}",
                partnerId,
                remoteBoardUid,
                shareMode);
    }

    public void setLocalViewOverride(int partnerId, UUID remoteBoardUid, AccessData access) {
        privateTags.requireChoosable(access.tagIds());
        repository.setLocalViewOverride(partnerId, remoteBoardUid, access);
        log.info(
                "Updated local view override for partner {} (remote board {}) to {}",
                partnerId,
                remoteBoardUid,
                describe(access));
    }

    public void setLocalEditOverride(int partnerId, UUID remoteBoardUid, AccessData access) {
        privateTags.requireChoosable(access.tagIds());
        repository.setLocalEditOverride(partnerId, remoteBoardUid, access);
        log.info(
                "Updated local edit override for partner {} (remote board {}) to {}",
                partnerId,
                remoteBoardUid,
                describe(access));
    }

    private String describe(AccessData access) {
        if (access == null) return "no requirement";
        return "%d user type(s), %d group(s), %d tag(s)"
                .formatted(
                        access.userTypes().size(),
                        access.groupIds().size(),
                        access.tagIds().size());
    }

    public AccessData getLocalViewOverride(int partnerId, UUID remoteBoardUid) {
        return repository.findLocalViewOverride(partnerId, remoteBoardUid);
    }

    public AccessData getLocalEditOverride(int partnerId, UUID remoteBoardUid) {
        return repository.findLocalEditOverride(partnerId, remoteBoardUid);
    }

    public boolean hasLocalViewOverride(int partnerId, UUID remoteBoardUid) {
        return repository.hasLocalViewOverride(partnerId, remoteBoardUid);
    }

    public boolean hasLocalEditOverride(int partnerId, UUID remoteBoardUid) {
        return repository.hasLocalEditOverride(partnerId, remoteBoardUid);
    }

    /**
     * A federation group to share a board with, as a station's screens send it.
     *
     * @param groupUid         the group, one the station is a member of
     * @param shareMode        whether the group's members read the board or also work on it; absent for reading
     * @param requiredUserType the user type a member of a group station needs to see the board; absent for
     *                         every member
     */
    public record GroupShare(
            UUID groupUid,
            @Nullable BoardShareMode shareMode,
            @Nullable StationUserType requiredUserType) {}

    public record PartnerShareConfig(int partnerId, BoardShareMode shareMode, StationUserType requiredUserType) {
        public PartnerShareConfig(int partnerId, BoardShareMode shareMode) {
            this(partnerId, shareMode, StationUserType.MEMBER);
        }
    }
}
