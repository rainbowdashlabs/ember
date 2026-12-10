/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.Refusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryArt;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachment;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachmentLevel;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachmentOwner;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.repository.InventoryAttachmentRepository;
import dev.chojo.ember.feature.media.entity.StationFile;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.media.service.MediaReferenceRegistry;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Documents on inventories, kinds and pieces: who reads which, who writes them, and how the media library counts
 * and keeps back their files.
 */
class InventoryAttachmentServiceTest extends RepositoryTestBase {
    private static final AtomicInteger NAMES = new AtomicInteger();
    private static final Set<StationPermission> READER = Set.of(StationPermission.INVENTORY_READ);
    private static final Set<StationPermission> EDITOR =
            Set.of(StationPermission.INVENTORY_READ, StationPermission.INVENTORY_EDIT);

    private static InventoryAttachmentService service;
    private static Station station;
    private static Station holder;
    private static StationMember member;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("Dokumentenwache");
        holder = stationRepo.create("Haltende Wache");
        member = stationMemberRepo.create(
                station.id(),
                accountRepo.create("docs@test.com", "Nora", "Doku").id());
        var media = mock(MediaLibraryService.class);
        when(media.findFile(anyInt())).thenAnswer(call -> mediaFileRepo.findById(call.getArgument(0)));
        service = new InventoryAttachmentService(new InventoryAttachmentRepository(), inventoryService, media);
    }

    private static Inventory drawer(Station of) {
        return inventoryRepo.create(
                of.id(), "Schublade " + NAMES.incrementAndGet(), InventoryType.INTERNAL, false, false);
    }

    private static InventoryItem piece(Inventory inventory, InventoryArt art) {
        return inventoryRepo.createItem(inventory.id(), null, "Leiter", null, art.id(), null, ItemOwner.STATION, null);
    }

    private static StationFile file(Station of) {
        String hash = String.format("%064d", NAMES.incrementAndGet() + 1_000_000L);
        return mediaFileRepo.create(null, of.id(), hash, "anleitung.pdf", "application/pdf", 8);
    }

    private static InventoryAttachment hang(Inventory inventory, InventoryAttachmentOwner owner, boolean internal) {
        return service.attach(station.id(), inventory.id(), owner, file(station).id(), null, internal);
    }

    private static void refused(Refusal refusal, Executable action) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, action).refusal());
    }

    @Test
    void aPieceShowsItsOwnThenItsKindsThenItsInventorysDocuments() {
        Inventory inventory = drawer(station);
        InventoryArt kind = artService.create(inventory.id(), "Steckleiter", "", 0);
        InventoryItem ladder = piece(inventory, kind);
        hang(inventory, InventoryAttachmentOwner.inventory(inventory.id()), false);
        hang(inventory, InventoryAttachmentOwner.kind(kind.id()), false);
        hang(inventory, InventoryAttachmentOwner.piece(ladder.id()), false);

        var shown = service.listForPiece(station.id(), ladder.id(), READER).stream()
                .map(InventoryAttachment::level)
                .toList();

        assertEquals(
                List.of(
                        InventoryAttachmentLevel.PIECE,
                        InventoryAttachmentLevel.KIND,
                        InventoryAttachmentLevel.INVENTORY),
                shown);
    }

    @Test
    void internalDocumentsGoOnlyToThoseWhoEditTheInventory() {
        Inventory inventory = drawer(station);
        var owner = InventoryAttachmentOwner.inventory(inventory.id());
        var open = hang(inventory, owner, false);
        var internal = hang(inventory, owner, true);

        assertEquals(List.of(open.id()), ids(service.list(station.id(), inventory.id(), owner, READER)));
        assertEquals(List.of(open.id(), internal.id()), ids(service.list(station.id(), inventory.id(), owner, EDITOR)));
        refused(
                InventoryRefusal.DOCUMENT_NOT_HERE,
                () -> service.readable(station.id(), inventory.id(), owner, internal.id(), READER));
        assertEquals(
                station.id(),
                service.readable(station.id(), inventory.id(), owner, internal.id(), EDITOR)
                        .libraryId());
    }

    @Test
    void anotherStationNeitherReadsNorWritesTheDocuments() {
        Inventory inventory = drawer(station);
        var owner = InventoryAttachmentOwner.inventory(inventory.id());
        hang(inventory, owner, false);

        refused(
                InventoryRefusal.DOCUMENT_OWNER_NOT_HERE,
                () -> service.list(holder.id(), inventory.id(), owner, EDITOR));
        refused(
                InventoryRefusal.DOCUMENT_OWNER_NOT_HERE,
                () -> service.attach(
                        holder.id(), inventory.id(), owner, file(holder).id(), null, false));
    }

    @Test
    void aKindIsAddressedThroughItsOwnInventoryOnly() {
        Inventory inventory = drawer(station);
        Inventory other = drawer(station);
        InventoryArt kind = artService.create(inventory.id(), "Pumpe", "", 0);

        refused(
                InventoryRefusal.DOCUMENT_OWNER_NOT_HERE,
                () -> service.attach(
                        station.id(),
                        other.id(),
                        InventoryAttachmentOwner.kind(kind.id()),
                        file(station).id(),
                        null,
                        false));
    }

    @Test
    void onlyFilesOfTheStationsLibraryAreHungOn() {
        Inventory inventory = drawer(station);
        refused(
                InventoryRefusal.DOCUMENT_FILE_NOT_HERE,
                () -> service.attach(
                        station.id(),
                        inventory.id(),
                        InventoryAttachmentOwner.inventory(inventory.id()),
                        file(holder).id(),
                        null,
                        false));
    }

    @Test
    void aStationHoldingAPieceReadsItsOpenDocumentsFromTheKeepersLibrary() {
        Inventory inventory = drawer(station);
        InventoryArt kind = artService.create(inventory.id(), "Atemschutz", "", 0);
        InventoryItem device = piece(inventory, kind);
        var open = hang(inventory, InventoryAttachmentOwner.kind(kind.id()), false);
        hang(inventory, InventoryAttachmentOwner.piece(device.id()), true);
        query("UPDATE inventory_item SET custody = 'AT_STATION', custody_station_id = :holder WHERE id = :id;")
                .single(call().bind("holder", holder.id()).bind("id", device.id()))
                .update();

        var shown = service.listForPiece(holder.id(), device.id(), EDITOR);
        assertEquals(List.of(open.id()), ids(shown));
        var readable = service.readableOfPiece(holder.id(), device.id(), open.id(), EDITOR);
        assertEquals(station.id(), readable.libraryId());
    }

    @Test
    void theMemberAPieceIsHandedToReadsItsOpenDocuments() {
        Inventory inventory = drawer(station);
        InventoryArt kind = artService.create(inventory.id(), "Helm", "", 0);
        InventoryItem helmet = piece(inventory, kind);
        var open = hang(inventory, InventoryAttachmentOwner.kind(kind.id()), false);
        hang(inventory, InventoryAttachmentOwner.inventory(inventory.id()), true);

        refused(InventoryRefusal.DOCUMENT_OWNER_NOT_HERE, () -> service.listForMember(member.id(), helmet.id()));
        inventoryService.assignItem(helmet.id(), member.id(), "Nora Doku");

        assertEquals(List.of(open.id()), ids(service.listForMember(member.id(), helmet.id())));
        assertEquals(
                open.id(),
                service.readableOfMember(member.id(), helmet.id(), open.id())
                        .attachment()
                        .id());
    }

    @Test
    void labelsOrderAndRemovalStayWithTheOwner() {
        Inventory inventory = drawer(station);
        var owner = InventoryAttachmentOwner.inventory(inventory.id());
        var first = hang(inventory, owner, false);
        var second = hang(inventory, owner, false);

        service.update(station.id(), inventory.id(), owner, first.id(), "  Bedienungsanleitung  ", true, null, null);
        service.reorder(station.id(), inventory.id(), owner, List.of(second.id(), first.id()));
        var listed = service.list(station.id(), inventory.id(), owner, EDITOR);
        assertEquals(List.of(second.id(), first.id()), ids(listed));
        assertEquals("Bedienungsanleitung", listed.get(1).label());
        assertTrue(listed.get(1).internal());

        Inventory other = drawer(station);
        refused(
                InventoryRefusal.DOCUMENT_NOT_HERE,
                () -> service.detach(
                        station.id(), other.id(), InventoryAttachmentOwner.inventory(other.id()), first.id()));
        service.detach(station.id(), inventory.id(), owner, first.id());
        assertEquals(List.of(second.id()), ids(service.list(station.id(), inventory.id(), owner, EDITOR)));
    }

    @Test
    void kindsCountTheirDocumentsAsTheReaderSeesThem() {
        Inventory inventory = drawer(station);
        InventoryArt kind = artService.create(inventory.id(), "Schlauch", "", 0);
        hang(inventory, InventoryAttachmentOwner.kind(kind.id()), false);
        hang(inventory, InventoryAttachmentOwner.kind(kind.id()), true);

        assertEquals(1, service.kindCounts(station.id(), inventory.id(), READER).get(kind.id()));
        assertEquals(2, service.kindCounts(station.id(), inventory.id(), EDITOR).get(kind.id()));
    }

    @Test
    void deletingAKindTakesItsDocumentsButLeavesTheFiles() {
        Inventory inventory = drawer(station);
        InventoryArt kind = artService.create(inventory.id(), "Kübelspritze", "", 0);
        var document = hang(inventory, InventoryAttachmentOwner.kind(kind.id()), false);

        artService.delete(kind.id());

        assertTrue(new InventoryAttachmentRepository().findById(document.id()).isEmpty());
        assertTrue(mediaFileRepo.findById(document.fileId()).isPresent());
    }

    @Test
    void theLibraryCountsTheFilesAndKeepsBackInternalOnesForInventoryEditors() {
        Inventory inventory = drawer(station);
        var owner = InventoryAttachmentOwner.inventory(inventory.id());
        var internal = hang(inventory, owner, true);
        var registry = new MediaReferenceRegistry(contentContainerRepo);

        assertTrue(registry.collect(station.id()).contains(internal.contentHash()));
        assertEquals(1, registry.handedOutBy(internal.fileId()));
        assertEquals(
                Set.of(StationPermission.INVENTORY_EDIT), registry.keptBackFrom(station.id(), internal.contentHash()));
        assertEquals(
                Set.of(StationPermission.INVENTORY_EDIT),
                registry.keptBackFiles(station.id()).get(internal.fileId()));

        service.attach(station.id(), inventory.id(), owner, internal.fileId(), null, false);
        assertTrue(registry.keptBackFrom(station.id(), internal.contentHash()).isEmpty());
    }

    @Test
    void aStationThatNeitherKeepsNorHoldsAPieceReadsNothingOfIt() {
        Inventory inventory = drawer(station);
        InventoryArt kind = artService.create(inventory.id(), "Kettensäge", "", 0);
        InventoryItem saw = piece(inventory, kind);
        var open = hang(inventory, InventoryAttachmentOwner.piece(saw.id()), false);

        refused(GeneralRefusal.NOT_YOURS_TO_OPEN, () -> service.listForPiece(holder.id(), saw.id(), EDITOR));
        refused(
                GeneralRefusal.NOT_YOURS_TO_OPEN,
                () -> service.readableOfPiece(holder.id(), saw.id(), open.id(), EDITOR));
    }

    @Test
    void aStationHoldingAPieceWritesNoneOfItsDocuments() {
        Inventory inventory = drawer(station);
        InventoryArt kind = artService.create(inventory.id(), "Funkgerät", "", 0);
        InventoryItem radio = piece(inventory, kind);
        var owner = InventoryAttachmentOwner.piece(radio.id());
        var document = hang(inventory, owner, false);
        query("UPDATE inventory_item SET custody = 'AT_STATION', custody_station_id = :holder WHERE id = :id;")
                .single(call().bind("holder", holder.id()).bind("id", radio.id()))
                .update();

        refused(
                InventoryRefusal.DOCUMENT_OWNER_NOT_HERE,
                () -> service.attach(
                        holder.id(), inventory.id(), owner, file(holder).id(), null, false));
        refused(
                InventoryRefusal.DOCUMENT_OWNER_NOT_HERE,
                () -> service.update(holder.id(), inventory.id(), owner, document.id(), "x", true, null, null));
        refused(
                InventoryRefusal.DOCUMENT_OWNER_NOT_HERE,
                () -> service.reorder(holder.id(), inventory.id(), owner, List.of(document.id())));
        refused(
                InventoryRefusal.DOCUMENT_OWNER_NOT_HERE,
                () -> service.detach(holder.id(), inventory.id(), owner, document.id()));
    }

    @Test
    void aMemberReadsNeitherAnotherMembersGearNorAnInternalDocument() {
        Inventory inventory = drawer(station);
        InventoryArt kind = artService.create(inventory.id(), "Jacke", "", 0);
        InventoryItem jacket = piece(inventory, kind);
        var internal = hang(inventory, InventoryAttachmentOwner.piece(jacket.id()), true);
        var other = stationMemberRepo.create(
                station.id(),
                accountRepo.create("docs-other@test.com", "Ben", "Anders").id());
        inventoryService.assignItem(jacket.id(), other.id(), "Ben Anders");

        refused(InventoryRefusal.DOCUMENT_OWNER_NOT_HERE, () -> service.listForMember(member.id(), jacket.id()));
        refused(
                InventoryRefusal.DOCUMENT_NOT_HERE,
                () -> service.readableOfMember(other.id(), jacket.id(), internal.id()));
    }

    @Test
    void anOrderWithAnotherOwnersDocumentsMovesOnlyTheOwnersOwn() {
        Inventory inventory = drawer(station);
        InventoryArt kind = artService.create(inventory.id(), "Stiefel", "", 0);
        var owner = InventoryAttachmentOwner.inventory(inventory.id());
        var first = hang(inventory, owner, false);
        var second = hang(inventory, owner, false);
        var foreign = hang(inventory, InventoryAttachmentOwner.kind(kind.id()), false);

        service.reorder(station.id(), inventory.id(), owner, List.of(second.id(), first.id(), foreign.id()));

        assertEquals(List.of(second.id(), first.id()), ids(service.list(station.id(), inventory.id(), owner, EDITOR)));
        assertEquals(
                0,
                new InventoryAttachmentRepository()
                        .findById(foreign.id())
                        .orElseThrow()
                        .sortOrder());
    }

    @Test
    void aDocumentKeptInternalIsNoLongerShownInLending() {
        Inventory inventory = drawer(station);
        InventoryArt kind = artService.create(inventory.id(), "Zelt", "", 0);
        var owner = InventoryAttachmentOwner.kind(kind.id());
        var document = hang(inventory, owner, false);
        query("UPDATE inventory_attachment SET shared_in_lending = TRUE WHERE id = :id;")
                .single(call().bind("id", document.id()))
                .update();

        service.update(station.id(), inventory.id(), owner, document.id(), null, true, null, null);

        var kept = new InventoryAttachmentRepository().findById(document.id()).orElseThrow();
        assertTrue(kept.internal());
        assertFalse(kept.sharedInLending());
    }

    @Test
    void openKindAndPieceDocumentsAreShownInLendingOnlyWhenMarked() {
        Inventory inventory = drawer(station);
        InventoryArt kind = artService.create(inventory.id(), "Pumpe", "", 0);
        InventoryItem pump = piece(inventory, kind);
        var kindOwner = InventoryAttachmentOwner.kind(kind.id());
        var pieceOwner = InventoryAttachmentOwner.piece(pump.id());
        var manual = hang(inventory, kindOwner, false);
        var certificate = hang(inventory, pieceOwner, false);
        hang(inventory, kindOwner, false);

        service.update(station.id(), inventory.id(), kindOwner, manual.id(), null, null, true, null);
        service.update(station.id(), inventory.id(), pieceOwner, certificate.id(), null, null, true, null);

        assertEquals(
                List.of(manual.id(), certificate.id()), ids(service.lendable(List.of(kind.id()), List.of(pump.id()))));
        assertEquals(List.of(manual.id()), ids(service.lendable(List.of(kind.id()), List.of())));
        assertEquals(List.of(), ids(service.lendable(List.of(), List.of())));
    }

    @Test
    void internalAndWholeInventoryDocumentsCannotBeShownInLending() {
        Inventory inventory = drawer(station);
        InventoryArt kind = artService.create(inventory.id(), "Atemschutz", "", 0);
        var kindOwner = InventoryAttachmentOwner.kind(kind.id());
        var inventoryOwner = InventoryAttachmentOwner.inventory(inventory.id());
        var internal = hang(inventory, kindOwner, true);
        var rules = hang(inventory, inventoryOwner, false);

        refused(
                InventoryRefusal.DOCUMENT_NOT_LENDABLE,
                () -> service.update(station.id(), inventory.id(), kindOwner, internal.id(), null, null, true, null));
        refused(
                InventoryRefusal.DOCUMENT_NOT_LENDABLE,
                () -> service.update(station.id(), inventory.id(), inventoryOwner, rules.id(), null, null, true, null));
        assertEquals(List.of(), ids(service.lendable(List.of(kind.id()), List.of())));
    }

    @Test
    void publicDocumentsAndPartnerDocumentsAreMarkedSeparately() {
        Inventory inventory = drawer(station);
        InventoryArt kind = artService.create(inventory.id(), "Zelt", "", 0);
        InventoryItem tent = piece(inventory, kind);
        var kindOwner = InventoryAttachmentOwner.kind(kind.id());
        var pieceOwner = InventoryAttachmentOwner.piece(tent.id());
        var manual = hang(inventory, kindOwner, false);
        var certificate = hang(inventory, pieceOwner, false);

        service.update(station.id(), inventory.id(), kindOwner, manual.id(), null, null, null, true);
        service.update(station.id(), inventory.id(), pieceOwner, certificate.id(), null, null, true, null);

        assertEquals(List.of(manual.id()), ids(service.shownPublicly(List.of(kind.id()), List.of(tent.id()))));
        assertEquals(List.of(certificate.id()), ids(service.lendable(List.of(kind.id()), List.of(tent.id()))));

        service.update(station.id(), inventory.id(), kindOwner, manual.id(), null, true, null, null);
        assertEquals(List.of(), ids(service.shownPublicly(List.of(kind.id()), List.of())));
    }

    @Test
    void internalAndWholeInventoryDocumentsCannotBeShownPublicly() {
        Inventory inventory = drawer(station);
        InventoryArt kind = artService.create(inventory.id(), "Bank", "", 0);
        var kindOwner = InventoryAttachmentOwner.kind(kind.id());
        var inventoryOwner = InventoryAttachmentOwner.inventory(inventory.id());
        var internal = hang(inventory, kindOwner, true);
        var rules = hang(inventory, inventoryOwner, false);

        refused(
                InventoryRefusal.DOCUMENT_NOT_LENDABLE,
                () -> service.update(station.id(), inventory.id(), kindOwner, internal.id(), null, null, null, true));
        refused(
                InventoryRefusal.DOCUMENT_NOT_LENDABLE,
                () -> service.update(station.id(), inventory.id(), inventoryOwner, rules.id(), null, null, null, true));
    }

    private static List<Integer> ids(List<InventoryAttachment> attachments) {
        return attachments.stream().map(InventoryAttachment::id).toList();
    }
}
