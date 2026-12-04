/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryItemMetadata;
import dev.chojo.ember.feature.inventory.entity.ItemCustody;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.repository.ProcurementRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.station.service.StationService;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A piece borrowed from a partner station is the partner's to mark damaged, not the borrower's. */
class ItemDefectBorrowedTest {

    @Test
    void aBorrowedPieceIsRefused() {
        var inventories = mock(InventoryRepository.class);
        var borrowed = new InventoryItem(
                5,
                1,
                "L-1",
                "Leihjacke",
                null,
                null,
                InventoryItemMetadata.parse(null),
                null,
                null,
                null,
                null,
                ItemOwner.PARTNER_STATION,
                null,
                null,
                3,
                ItemCustody.AT_STATION,
                1,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
        when(inventories.findItemById(5)).thenReturn(Optional.of(borrowed));
        var service = new ItemDefectService(
                inventories,
                mock(ItemMovementService.class),
                mock(StationService.class),
                mock(StationMemberRepository.class),
                mock(AccountRepository.class),
                new ProcurementRepository(),
                new DomainEventBus(Set.of()));

        var refused = assertThrows(RefusalResponse.class, () -> service.markDamaged(1, 2, 5, "Riss"));

        assertEquals(InventoryRefusal.DEFECT_ON_BORROWED_PIECE, refused.refusal());
        verify(inventories, never()).markDefect(anyInt(), any(), any());
    }

    /** A note cut to the limit keeps whole characters, and two notes together keep the newest words. */
    @Test
    void notesAreCutWithoutBreakingCharacters() {
        String emojiAtCut = "x".repeat(ItemDefectService.NOTE_LIMIT - 1) + "\uD83D\uDE00";
        assertEquals(
                ItemDefectService.NOTE_LIMIT - 1,
                ItemDefectService.fitted(emojiAtCut).length());

        String appended = ItemDefectService.appended("a".repeat(ItemDefectService.NOTE_LIMIT), "Neu");
        assertEquals(ItemDefectService.NOTE_LIMIT, appended.length());
        assertTrue(appended.endsWith("\nNeu"));
        assertEquals("Alt\nNeu", ItemDefectService.appended("Alt", "Neu"));
    }
}
