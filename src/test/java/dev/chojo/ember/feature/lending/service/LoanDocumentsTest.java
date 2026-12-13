/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.equipment.repository.EquipmentAvailabilityRepository;
import dev.chojo.ember.feature.equipment.repository.EquipmentNeedRepository;
import dev.chojo.ember.feature.equipment.service.EquipmentAvailabilityService;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachment;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachmentOwner;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.repository.InventoryAttachmentRepository;
import dev.chojo.ember.feature.inventory.service.InventoryAttachmentService;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.lending.entity.LoanLine;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** A borrower reads the open documents of what they hold, only while they hold it. */
class LoanDocumentsTest extends RepositoryTestBase {
    private static final AtomicInteger FILES = new AtomicInteger();

    private static LoanService loans;
    private static LoanDocuments documents;
    private static InventoryAttachmentService attachments;
    private static Station lender;
    private static int memberId;
    private static int inventoryId;
    private static int tentId;
    private static int kindDocument;
    private static int pieceDocument;
    private static int internalDocument;
    private static int otherKindDocument;

    @BeforeAll
    static void setup() {
        var availability = new EquipmentAvailabilityService(
                new EquipmentAvailabilityRepository(), new EquipmentNeedRepository(), eventRepo, occurrenceCalendar);
        loans = newLoanService(new DomainEventBus(Set.of()), availability);
        var media = mock(MediaLibraryService.class);
        when(media.findFile(anyInt())).thenAnswer(call -> mediaFileRepo.findById(call.getArgument(0)));
        attachments = new InventoryAttachmentService(new InventoryAttachmentRepository(), inventoryService, media);
        documents = new LoanDocuments(new LendingRepository(), inventoryRepo, attachments);

        lender = stationRepo.create("LoanDocumentsLender");
        onTheTestClock(lender);
        memberId = stationMemberRepo
                .create(
                        lender.id(),
                        accountRepo
                                .create("loan-docs@test.com", "Mia", "Muster")
                                .id())
                .id();
        inventoryId = inventoryRepo
                .create(lender.id(), "Zelte", InventoryType.INTERNAL, false, false)
                .id();
        int kind = artRepo.create(inventoryId, "Zelt", "", 0).id();
        int otherKind = artRepo.create(inventoryId, "Pavillon", "", 0).id();
        tentId = inventoryRepo
                .createItem(inventoryId, null, "Zelt 1", null, kind, null, ItemOwner.STATION, null)
                .id();
        kindDocument = hang(InventoryAttachmentOwner.kind(kind), false).id();
        pieceDocument = hang(InventoryAttachmentOwner.piece(tentId), false).id();
        internalDocument = hang(InventoryAttachmentOwner.piece(tentId), true).id();
        otherKindDocument =
                hang(InventoryAttachmentOwner.kind(otherKind), false).id();
    }

    @AfterAll
    static void cleanup() {
        query("DELETE FROM inventory WHERE station_id = :station_id;")
                .single(call().bind("station_id", lender.id()))
                .delete();
        stationRepo.delete(lender.id());
    }

    private static InventoryAttachment hang(InventoryAttachmentOwner owner, boolean internal) {
        String hash = String.format("%064d", FILES.incrementAndGet() + 7_000_000L);
        int fileId = mediaFileRepo
                .create(null, lender.id(), hash, "anleitung.pdf", "application/pdf", 8)
                .id();
        return attachments.attach(lender.id(), inventoryId, owner, fileId, null, internal);
    }

    private static List<Integer> ids(List<InventoryAttachment> found) {
        return found.stream().map(InventoryAttachment::id).toList();
    }

    @Test
    void aBorrowerReadsTheOpenDocumentsOfTheLoanOnlyWhileHoldingIt() {
        LocalDate first = LocalDate.now().plusDays(2);
        var loan = loans.openBorrowerLoan(
                lender.id(),
                new LoanBorrower.Member(memberId, "Mia Muster"),
                first,
                first.plusDays(1),
                "Zeltlager",
                null,
                List.of(new LoanLine(inventoryId, tentId, null, 1, null, null)),
                null,
                true);
        assertEquals(List.of(), ids(documents.forLoan(loan.id())), "nothing before the handover");

        loans.markLent(loan.id(), lender.id());
        var read = ids(documents.forLoan(loan.id()));
        assertEquals(List.of(kindDocument, pieceDocument), read);
        assertTrue(documents.documentOf(loan.id(), pieceDocument).isPresent());
        assertTrue(documents.documentOf(loan.id(), internalDocument).isEmpty());
        assertTrue(documents.documentOf(loan.id(), otherKindDocument).isEmpty());

        loans.markReturned(loan.id(), lender.id());
        assertEquals(
                LendingStatus.RETURNED,
                loans.findRequest(loan.id()).orElseThrow().status());
        assertEquals(List.of(), ids(documents.forLoan(loan.id())), "nothing after the return");
    }

    @Test
    void aLoanBetweenStationsHasNoBorrowerDocuments() {
        var repository = new LendingRepository();
        var loan = repository.createRequest(
                UUID.randomUUID(),
                UUID.randomUUID(),
                lender.uid(),
                LocalDate.now(),
                LocalDate.now(),
                null,
                null,
                null,
                "Übung");
        repository.addRequestItem(loan.id(), inventoryId, tentId, null, 1, null);
        repository.moveStatus(loan.id(), LendingStatus.LENT);

        assertEquals(List.of(), documents.forLoan(loan.id()));
        assertTrue(documents.forLoan(-1).isEmpty());
    }
}
