/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.media.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.conf.file.elements.Storage;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachmentOwner;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.repository.InventoryAttachmentRepository;
import dev.chojo.ember.feature.media.entity.StationFile;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.storage.backend.StorageBackendResolver;
import dev.chojo.ember.feature.storage.service.StorageQuotaService;
import dev.chojo.ember.feature.storage.service.StorageService;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A file kept back opens only to the internal permission of the owner keeping it back: an appointment's to whoever
 * reads internal appointment data, an inventory's to whoever edits inventories, and one kept back by both to either.
 * A file handed out openly by any owner is kept back from nobody.
 */
class KeptBackOpenersTest extends RepositoryTestBase {
    private static final AtomicInteger HASHES = new AtomicInteger();
    private static final Set<StationPermission> EVENTS = Set.of(StationPermission.EVENT_INTERNAL);
    private static final Set<StationPermission> INVENTORY = Set.of(StationPermission.INVENTORY_EDIT);

    private static MediaLibraryService media;
    private static MediaReferenceRegistry registry;
    private static InventoryAttachmentRepository documents;
    private static Station station;
    private static int eventId;
    private static int inventoryId;

    @BeforeAll
    static void setup() {
        var backend = localStorage();
        var storage = new StorageService(new StorageBackendResolver(backend), backend);
        registry = new MediaReferenceRegistry(contentContainerRepo);
        media = new MediaLibraryService(
                mediaFileRepo,
                mediaMetaRepo,
                new MediaStorageService(storage, stationRepo, backend),
                new ImageVariants(storage),
                registry,
                new StorageQuotaService(storageUsageRepo, new Storage(), new DomainEventBus(Set.of())));
        documents = new InventoryAttachmentRepository();
        station = stationRepo.create("Zurückgehaltene Wache");
        inventoryId = inventoryRepo
                .create(station.id(), "Geräte", InventoryType.INTERNAL, false, false)
                .id();
        eventId = eventRepo
                .create(
                        station.id(),
                        "Übung",
                        "",
                        StationEvent.EventType.ONE_TIME,
                        null,
                        Instant.parse("2026-05-12T18:00:00Z"),
                        Instant.parse("2026-05-12T20:00:00Z"),
                        null,
                        false,
                        RegistrationDeadline.none(),
                        false,
                        null,
                        null,
                        null,
                        null)
                .id();
    }

    private static StationFile file() {
        String hash = String.format("%064d", HASHES.incrementAndGet() + 2_000_000L);
        return mediaFileRepo.create(null, station.id(), hash, "plan.pdf", "application/pdf", 8);
    }

    private static void onEvent(StationFile file, boolean internal) {
        query("INSERT INTO event_attachment(event_id, file_id, internal) VALUES (:event_id, :file_id, :internal);")
                .single(call().bind("event_id", eventId)
                        .bind("file_id", file.id())
                        .bind("internal", internal))
                .insert();
    }

    private static void onInventory(StationFile file, boolean internal) {
        documents.attach(InventoryAttachmentOwner.inventory(inventoryId), file.id(), null, internal);
    }

    private static boolean listedFor(StationFile file, Set<StationPermission> reader) {
        return media.listLibrary(station.id(), reader).stream()
                .anyMatch(listing -> listing.file().id() == file.id());
    }

    @Test
    void anAppointmentsInternalFileStaysShutToAnInventoryEditor() {
        var file = file();
        onEvent(file, true);

        assertTrue(media.keptBackFrom(station.id(), file.contentHash(), INVENTORY));
        assertFalse(listedFor(file, INVENTORY));
        assertFalse(media.keptBackFrom(station.id(), file.contentHash(), EVENTS));
        assertTrue(listedFor(file, EVENTS));
    }

    @Test
    void anInventorysInternalFileStaysShutToAnInternalAppointmentReader() {
        var file = file();
        onInventory(file, true);

        assertTrue(media.keptBackFrom(station.id(), file.contentHash(), EVENTS));
        assertFalse(listedFor(file, EVENTS));
        assertFalse(media.keptBackFrom(station.id(), file.contentHash(), INVENTORY));
        assertTrue(listedFor(file, INVENTORY));
    }

    @Test
    void aFileKeptBackByBothOpensToEither() {
        var file = file();
        onEvent(file, true);
        onInventory(file, true);

        assertEquals(
                Set.of(StationPermission.EVENT_INTERNAL, StationPermission.INVENTORY_EDIT),
                registry.keptBackFrom(station.id(), file.contentHash()));
        assertFalse(media.keptBackFrom(station.id(), file.contentHash(), EVENTS));
        assertFalse(media.keptBackFrom(station.id(), file.contentHash(), INVENTORY));
        assertTrue(media.keptBackFrom(station.id(), file.contentHash(), Set.of()));
    }

    @Test
    void anOpenInventoryDocumentReleasesAFileAnAppointmentKeepsBack() {
        var file = file();
        onEvent(file, true);
        onInventory(file, false);

        assertTrue(registry.keptBackFrom(station.id(), file.contentHash()).isEmpty());
        assertFalse(media.keptBackFrom(station.id(), file.contentHash(), Set.of()));
        assertTrue(listedFor(file, Set.of()));
    }
}
