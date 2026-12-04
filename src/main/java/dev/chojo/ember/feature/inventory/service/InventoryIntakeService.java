/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.Refusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryIntakeRow;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryItemMetadata;
import dev.chojo.ember.feature.inventory.entity.InventorySize;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Writing down an inventory a station already owns, in one pass.
 *
 * <p>Fifty jackets hang in the lockers, each belongs to somebody, and entering them one at a time is
 * the slowest hour of setting Ember up: a piece is made, a size is chosen, a number is typed, the
 * window closes, the piece is assigned, a member is searched for. This takes the other road, from
 * the member list to the pieces: one line per member, filled in and saved once.
 *
 * <p>Every line is read before a single piece is written. A size that belongs to another inventory
 * or a number that is already taken stops the whole thing with the line it is on, because a
 * stock-taking half entered is worse than one refused: nobody can tell which half.
 */
@Singleton
public class InventoryIntakeService {
    private static final Logger log = LoggerFactory.getLogger(InventoryIntakeService.class);

    private final InventoryService inventoryService;
    private final InventoryRepository inventoryRepository;
    private final StationMemberRepository memberRepository;

    @Inject
    public InventoryIntakeService(
            InventoryService inventoryService,
            InventoryRepository inventoryRepository,
            StationMemberRepository memberRepository) {
        this.inventoryService = inventoryService;
        this.inventoryRepository = inventoryRepository;
        this.memberRepository = memberRepository;
    }

    /**
     * Writes every line that names a piece, and hands each piece to the member on its line.
     *
     * @param inventoryId the inventory the pieces belong to
     * @param stationId   the station the inventory belongs to, which is who the members must be from
     * @param name        what a piece of this inventory is called
     * @param rows        the lines of the table, in the order they were shown
     * @return the pieces that were written, in the same order
     */
    public List<InventoryItem> takeStock(int inventoryId, int stationId, String name, List<InventoryIntakeRow> rows) {
        var wanted = rows.stream().filter(InventoryIntakeRow::namesAPiece).toList();
        requireEachLineIsPossible(inventoryId, stationId, wanted);
        ItemOwner theUsualOwner = ownerOfChoice(inventoryId);

        var written = new ArrayList<InventoryItem>();
        for (InventoryIntakeRow row : wanted) {
            InventoryItem item = inventoryService.createItem(
                    inventoryId,
                    blankToNull(row.internalId()),
                    name,
                    row.sizeId(),
                    Objects.requireNonNullElse(row.metadata(), InventoryItemMetadata.empty()),
                    Objects.requireNonNullElse(row.ownerKind(), theUsualOwner),
                    null);
            Integer holder = row.memberId();
            written.add(
                    holder != null
                            ? inventoryService
                                    .assignItem(item.id(), holder, nameOf(holder))
                                    .orElse(item)
                            : item);
        }
        log.info("Took stock of {} piece(s) in inventory {} of station {}", written.size(), inventoryId, stationId);
        return written;
    }

    /**
     * Reads every line before anything is written. Ids are checked by the same rule as a single save:
     * without case and surrounding spaces, against the inventory where it asks for unique ids and the
     * whole instance where that asks for it, and not at all where neither does.
     *
     * <p>The line number is part of every refusal. A table of fifty rows answered with "that size
     * does not exist" is a search, and the reader has the answer in front of them either way.
     */
    private void requireEachLineIsPossible(int inventoryId, int stationId, List<InventoryIntakeRow> rows) {
        var sizes = inventoryRepository.findSizes(inventoryId).stream()
                .map(InventorySize::id)
                .collect(Collectors.toSet());
        var members = memberRepository.findByStation(stationId).stream()
                .map(StationMember::id)
                .collect(Collectors.toSet());
        Set<String> numbers = new HashSet<>();
        boolean unique = inventoryRepository.idsMustBeUnique(inventoryId);

        for (int line = 0; line < rows.size(); line++) {
            InventoryIntakeRow row = rows.get(line);
            int shown = line + 1;
            if (row.sizeId() != null && !sizes.contains(row.sizeId())) {
                throw refusal(InventoryRefusal.INTAKE_SIZE_NOT_IN_INVENTORY, shown, null);
            }
            if (row.memberId() != null && !members.contains(row.memberId())) {
                throw refusal(InventoryRefusal.INTAKE_MEMBER_NOT_AT_STATION, shown, null);
            }
            String number = blankToNull(row.internalId());
            if (number == null || !unique) continue;
            if (!numbers.add(InventoryService.comparableId(number))) {
                throw refusal(InventoryRefusal.INTAKE_NUMBER_TWICE, shown, number);
            }
            if (inventoryRepository.findIdHolder(inventoryId, null, number).isPresent()) {
                throw refusal(InventoryRefusal.INTAKE_NUMBER_TAKEN, shown, number);
            }
        }
    }

    /**
     * Who owns a piece when the line gives none.
     *
     * <p>An inventory that only holds the association's gear cannot hold the station's, so taking
     * the station as the silent default there refuses every line of the list for a reason nobody
     * chose. Where an inventory holds both, the station's own is the usual case.
     */
    private ItemOwner ownerOfChoice(int inventoryId) {
        return inventoryRepository
                                .findById(inventoryId)
                                .map(Inventory::inventoryType)
                                .orElse(InventoryType.INTERNAL)
                        == InventoryType.EXTERNAL
                ? ItemOwner.CLUSTER
                : ItemOwner.STATION;
    }

    private String nameOf(int memberId) {
        return memberRepository.displayNameOr(memberId, "");
    }

    private static RefusalResponse refusal(Refusal refusal, int line, @Nullable String number) {
        return refusal.raise(
                number == null ? RefusalDetail.count(line, RefusalDetail.CountUnit.LINE) : RefusalDetail.text(number));
    }

    private static @Nullable String blankToNull(@Nullable String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
