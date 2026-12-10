/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.PieceMarked;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.ItemCustody;
import dev.chojo.ember.feature.inventory.entity.MovementPurpose;
import dev.chojo.ember.feature.inventory.entity.Procurement;
import dev.chojo.ember.feature.inventory.entity.ProcurementStage;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.repository.ProcurementRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.StationService;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Marks pieces damaged and repaired. A damaged piece is left out of hand-out and lending until it is marked
 * repaired; a piece beyond repair goes the way of a lost one.
 *
 * <p>Marking a piece a member holds out of an inventory of copies also starts a swap for it, proposing the
 * size the member has now, so the member gets a whole piece. The swap needs the movements module, a piece no
 * movement carries yet and a member of the marking station; where one is missing the piece is still marked,
 * because the damage is real whether or not a swap can start. A swap refused halfway leaves nothing behind.
 */
@Singleton
public class ItemDefectService {
    private static final Logger log = LoggerFactory.getLogger(ItemDefectService.class);
    private final ProcurementRepository procurementRepository;

    /** The longest note a damaged piece takes. */
    static final int NOTE_LIMIT = 2000;

    private final InventoryRepository inventoryRepository;
    private final ItemMovementService movementService;
    private final StationService stationService;
    private final StationMemberRepository memberRepository;
    private final AccountRepository accountRepository;
    private final DomainEventBus eventBus;

    @Inject
    public ItemDefectService(
            InventoryRepository inventoryRepository,
            ItemMovementService movementService,
            StationService stationService,
            StationMemberRepository memberRepository,
            AccountRepository accountRepository,
            ProcurementRepository procurementRepository,
            DomainEventBus eventBus) {
        this.procurementRepository = procurementRepository;
        this.eventBus = eventBus;
        this.inventoryRepository = inventoryRepository;
        this.movementService = movementService;
        this.stationService = stationService;
        this.memberRepository = memberRepository;
        this.accountRepository = accountRepository;
    }

    /**
     * Marks a piece of the station damaged, or changes the note of one already damaged.
     *
     * @param stationId the station the piece belongs to, already checked by the caller
     * @param memberId  the member marking it
     * @param itemId    the piece
     * @param note      what was written about the damage, or {@code null}
     * @return the piece as it is now, with the swap started for it where one was
     * <p>A piece on loan to a member or a guest is refused: the loan's return check is where damage it
     * comes back with is written down, once the piece is back.
     *
     * @throws RefusalResponse when the piece is borrowed from a partner, on loan to a member or a guest,
     *                         lost, or the note is too long
     */
    public Marked markDamaged(int stationId, int memberId, int itemId, @Nullable String note) {
        var item = require(itemId);
        if (item.borrowed()) throw InventoryRefusal.DEFECT_ON_BORROWED_PIECE.raise();
        if (item.custody() == ItemCustody.ON_LOAN) throw InventoryRefusal.DEFECT_ON_A_PIECE_ON_LOAN.raise();
        if (item.custody() == ItemCustody.LOST || item.lostAt() != null) {
            throw InventoryRefusal.CUSTODY_PIECE_LOST.raise();
        }
        String written = note == null || note.isBlank() ? null : note.strip();
        if (written != null && written.length() > NOTE_LIMIT) throw InventoryRefusal.DEFECT_NOTE_TOO_LONG.raise();
        boolean newlyDamaged = !item.damaged();
        inventoryRepository.markDefect(itemId, written, memberId);
        Integer swap = newlyDamaged ? startSwap(stationId, memberId, item, written) : null;
        if (newlyDamaged) {
            var marked = new PieceMarked(
                    PieceMarked.Mark.DAMAGED, stationId, item.inventoryId(), item.name(), item.internalId(), memberId);
            Transactions.afterCommit(() -> eventBus.publish(marked));
        }
        log.info("Item {} marked damaged", itemId);
        return new Marked(require(itemId), swap);
    }

    /**
     * A note cut to what a damaged piece takes, for markings nobody typed the whole note for, such as a check
     * or a return adding its own words. Those must not stop halfway over the length of a comment.
     *
     * @param note the note, or {@code null}
     * @return the note, no longer than the limit, or {@code null}
     */
    public static @Nullable String fitted(@Nullable String note) {
        if (note == null || note.length() <= NOTE_LIMIT) return note;
        int end = Character.isHighSurrogate(note.charAt(NOTE_LIMIT - 1)) ? NOTE_LIMIT - 1 : NOTE_LIMIT;
        return note.substring(0, end);
    }

    /**
     * An earlier note with a later one below it, cut from the front where both together are too long, so the
     * newest words stay.
     *
     * @param earlier the note the piece has, or {@code null}
     * @param later   the note to add
     * @return the two notes, no longer than the limit
     */
    public static String appended(@Nullable String earlier, String later) {
        String both = earlier == null || earlier.isBlank() ? later : earlier + "\n" + later;
        if (both.length() <= NOTE_LIMIT) return both;
        int start = both.length() - NOTE_LIMIT;
        if (Character.isLowSurrogate(both.charAt(start))) start++;
        return both.substring(start);
    }

    /**
     * Marks a damaged piece repaired, so it is handed out and lent again.
     *
     * @param itemId the piece
     * @return the piece as it is now
     */
    public InventoryItem markRepaired(int itemId) {
        require(itemId);
        inventoryRepository.clearDefect(itemId);
        log.info("Item {} marked repaired", itemId);
        return require(itemId);
    }

    /**
     * The station's damaged pieces, the longest damaged first.
     *
     * @param stationId the station
     * @return the damaged pieces with the inventory each belongs to, who holds it and who marked it
     */
    public List<DamagedPiece> damaged(int stationId) {
        var inventories = new HashMap<Integer, String>();
        var names = new HashMap<Integer, String>();
        Map<Integer, Procurement> replacements = new HashMap<>();
        for (Procurement order : procurementRepository.findOpen(stationId)) {
            Integer replaced = order.replacesItemId();
            if (replaced != null) replacements.put(replaced, order);
        }
        var pieces = inventoryRepository.findDamagedByStation(stationId);
        Map<Integer, Integer> movements = movementService.oldestOpenCarrying(
                pieces.stream().map(InventoryItem::id).toList());
        return pieces.stream()
                .map(item -> described(item, inventories, names, replacements.get(item.id()), movements.get(item.id())))
                .toList();
    }

    private DamagedPiece described(
            InventoryItem item,
            Map<Integer, String> inventories,
            Map<Integer, String> names,
            @Nullable Procurement replacement,
            @Nullable Integer movementId) {
        Integer holder = item.assignedTo();
        Integer markedBy = item.defectBy();
        String inventoryName = inventories.computeIfAbsent(
                item.inventoryId(),
                id -> inventoryRepository.findById(id).map(Inventory::name).orElse(""));
        return new DamagedPiece(
                item,
                inventoryName,
                holder == null ? null : names.computeIfAbsent(holder, this::nameOf),
                markedBy == null ? null : names.computeIfAbsent(markedBy, this::nameOf),
                replacement == null ? null : replacement.stage(),
                replacement == null ? null : replacement.id(),
                movementId);
    }

    private @Nullable Integer startSwap(int stationId, int memberId, InventoryItem item, @Nullable String note) {
        Integer holder = item.assignedTo();
        if (item.custody() != ItemCustody.WITH_MEMBER || holder == null) return null;
        if (!Objects.equals(item.custodyStationId(), stationId)) return null;
        boolean copies = inventoryRepository
                .findById(item.inventoryId())
                .map(Inventory::homogeneous)
                .orElse(false);
        if (!copies || !stationService.isModuleEnabled(stationId, StationModule.INVENTORY_MOVEMENTS)) return null;
        if (movementService.isOnAMovement(item.id())) return null;
        try {
            return Transactions.call(() -> movementService
                    .create(
                            stationId,
                            MovementPurpose.EXCHANGE,
                            holder,
                            nameOf(holder),
                            item.id(),
                            item.inventoryId(),
                            item.sizeId(),
                            item.sizeId(),
                            note == null ? "" : note,
                            new ItemMovementService.Actor(memberId, true),
                            null)
                    .id());
        } catch (RefusalResponse refused) {
            log.info("No swap started for damaged item {}: {}", item.id(), refused.refusal());
            return null;
        }
    }

    private String nameOf(int memberId) {
        return memberRepository
                .findById(memberId)
                .flatMap(member -> Optional.ofNullable(member.accountId()).flatMap(accountRepository::findById))
                .map(Account::fullName)
                .map(String::strip)
                .orElse("");
    }

    private InventoryItem require(int itemId) {
        return inventoryRepository.findItemById(itemId).orElseThrow(InventoryRefusal.ITEM_NOT_HERE::raise);
    }

    /**
     * A piece just marked damaged.
     *
     * @param item       the piece as it is now
     * @param movementId the swap started for it, or {@code null} where none was
     */
    public record Marked(InventoryItem item, @Nullable Integer movementId) {}

    /**
     * A damaged piece of the station.
     *
     * @param item          the piece
     * @param inventoryName the inventory it belongs to
     * @param holderName    the member who holds it, or {@code null} where nobody does
     * @param markedByName  the member who marked it damaged, or {@code null}
     * @param replacement   how far the procurement replacing it has come, or {@code null} where none does
     * @param replacementId the procurement replacing it, or {@code null} where none does
     * @param movementId    the open movement carrying it, such as the swap its damage started, which then
     *                      brings the replacement itself, or {@code null} where none does
     */
    public record DamagedPiece(
            InventoryItem item,
            String inventoryName,
            @Nullable String holderName,
            @Nullable String markedByName,
            @Nullable ProcurementStage replacement,
            @Nullable Integer replacementId,
            @Nullable Integer movementId) {}
}
