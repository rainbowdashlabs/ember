/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.board.service;

import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.board.service.FederatedBoardService.GroupShare;
import dev.chojo.ember.feature.board.service.FederatedBoardService.PartnerShareConfig;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Applies the board changes that partner stations holding the board must hear about, and passes
 * them on once the change is stored: a rename, a share that ends for a partner, and a partner's
 * share mode changing.
 *
 * <p>Every partner is notified through its webhook endpoint, wherever it runs, and applies the change to
 * the saved boards of its members itself.
 *
 * <p>Partners are notified only after the local change is written, and notifying them can never undo or
 * fail it: delivery never raises, and anything going wrong while passing a change on is logged and
 * dropped.
 */
@Singleton
public class SharedBoardChangeService {
    private static final Logger log = LoggerFactory.getLogger(SharedBoardChangeService.class);

    private final BoardService boardService;
    private final FederatedBoardService federatedBoardService;
    private final FederatedBoardNotificationService notifications;

    @Inject
    public SharedBoardChangeService(
            BoardService boardService,
            FederatedBoardService federatedBoardService,
            FederatedBoardNotificationService notifications) {
        this.boardService = boardService;
        this.federatedBoardService = federatedBoardService;
        this.notifications = notifications;
    }

    /**
     * Updates a board's settings and, when its name changed, passes the new name on to every
     * partner it is shared with.
     *
     * @return whether the board was updated
     */
    public boolean updateBoard(int boardId, String name, String description, int hideDoneAfterDays) {
        var before = boardService.findById(boardId);
        boolean updated = boardService.update(boardId, name, description, hideDoneAfterDays);
        if (!updated) return false;
        before.filter(board -> !board.name().equals(name)).ifPresent(board -> {
            for (int partnerId :
                    federatedBoardService.findReachedPartners(boardId).keySet()) {
                passOn(
                        boardId,
                        partnerId,
                        () -> notifications.notifyBoardRenamed(partnerId, boardId, name, board.shortKey()));
            }
        });
        return true;
    }

    /**
     * Replaces which partners and federation groups a board is shared with and who of them may edit it, then
     * passes the change on to every partner that lost the board and every partner whose share mode changed,
     * those reached through a group included.
     *
     * @param stationId     the station owning the board
     * @param boardId       the board being configured
     * @param configs       the partners to share with from now on
     * @param groups        the federation groups to share with from now on; with no partners either, the share ends
     * @param editUserTypes the partner user types allowed to edit
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the station is no member of a group given
     */
    public void configureSharing(
            int stationId,
            int boardId,
            List<PartnerShareConfig> configs,
            @Nullable List<GroupShare> groups,
            List<StationUserType> editUserTypes) {
        configureSharing(boardId, editUserTypes, () -> {
            if (configs.isEmpty() && (groups == null || groups.isEmpty())) {
                federatedBoardService.unshareBoard(boardId);
            } else {
                federatedBoardService.shareBoard(stationId, boardId, configs, groups);
            }
        });
    }

    private void configureSharing(int boardId, List<StationUserType> editUserTypes, Runnable write) {
        var before = federatedBoardService.findReachedPartners(boardId);
        Transactions.run(() -> {
            write.run();
            federatedBoardService.setFederatedEditUserTypes(boardId, editUserTypes);
        });
        var after = federatedBoardService.findReachedPartners(boardId);

        before.forEach((partnerId, mode) -> {
            var now = after.get(partnerId);
            if (now == null) {
                passOn(boardId, partnerId, () -> notifications.notifyBoardUnshared(partnerId, boardId));
            } else if (now != mode) {
                passOn(boardId, partnerId, () -> notifications.notifyShareModeChanged(partnerId, boardId, now));
            }
        });
    }

    private void passOn(int boardId, int partnerId, Runnable notification) {
        try {
            notification.run();
        } catch (RuntimeException e) {
            log.error("Could not pass a change on board {} on to partner {}", boardId, partnerId, e);
        }
    }
}
