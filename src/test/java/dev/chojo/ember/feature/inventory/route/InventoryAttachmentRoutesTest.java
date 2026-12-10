/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachment;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachmentLevel;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachmentOwner;
import dev.chojo.ember.feature.inventory.service.InventoryAttachmentService;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The document routes over HTTP: reading needs the right to read inventories, writing the right to edit them, and
 * each address hands the station from the session and the owner it names to the service.
 */
class InventoryAttachmentRoutesTest {
    private static final InventoryAttachment DOCUMENT = new InventoryAttachment(
            5,
            InventoryAttachmentLevel.KIND,
            9,
            40,
            null,
            false,
            false,
            false,
            0,
            Instant.EPOCH,
            "a.pdf",
            "application/pdf",
            8,
            "h");

    private InventoryAttachmentService attachments;
    private MediaLibraryService media;
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        attachments = mock(InventoryAttachmentService.class);
        when(attachments.list(anyInt(), anyInt(), any(), any())).thenReturn(List.of(DOCUMENT));
        when(attachments.listForPiece(anyInt(), anyInt(), any())).thenReturn(List.of(DOCUMENT));
        when(attachments.kindCounts(anyInt(), anyInt(), any())).thenReturn(Map.of(9, 1));
        when(attachments.attach(anyInt(), anyInt(), any(), anyInt(), any(), anyBoolean()))
                .thenReturn(DOCUMENT);
        when(attachments.inventoryOfPiece(anyInt())).thenReturn(2);
        media = mock(MediaLibraryService.class);
        harness = RouteHarness.serving(new InventoryAttachmentRoutes(attachments, media));
    }

    @Test
    void aReaderOfInventoriesReadsTheDocuments() {
        harness.run((server, client) -> {
            var reader = harness.as(TestSessions.member(3, StationPermission.INVENTORY_READ));
            assertEquals(
                    200,
                    client.get(PREFIX + "/inventories/2/attachments", reader).code());
            assertEquals(
                    200,
                    client.get(PREFIX + "/inventories/2/arts/9/attachments", reader)
                            .code());
            assertEquals(
                    200,
                    client.get(PREFIX + "/inventory-items/7/attachments", reader)
                            .code());
            assertEquals(
                    200,
                    client.get(PREFIX + "/inventories/2/attachment-counts", reader)
                            .code());
        });

        verify(attachments).list(eq(3), eq(2), eq(InventoryAttachmentOwner.inventory(2)), any());
        verify(attachments).list(eq(3), eq(2), eq(InventoryAttachmentOwner.kind(9)), any());
        verify(attachments).listForPiece(eq(3), eq(7), any());
    }

    @Test
    void anEditorHangsOnDocumentsOfTheOwnerTheAddressNames() {
        harness.run((server, client) -> {
            var editor = harness.as(
                    TestSessions.member(3, StationPermission.INVENTORY_READ, StationPermission.INVENTORY_EDIT));
            assertEquals(
                    201,
                    client.post(
                                    PREFIX + "/inventory-items/7/attachments",
                                    body("{\"fileId\": 40, \"internal\": true}"),
                                    editor)
                            .code());
            assertEquals(
                    204,
                    client.put(
                                    PREFIX + "/inventories/2/arts/9/attachments/5",
                                    body("{\"label\": \"Anleitung\"}"),
                                    editor)
                            .code());
            assertEquals(
                    204,
                    client.put(PREFIX + "/inventories/2/attachments/order", body("{\"attachmentIds\": [5]}"), editor)
                            .code());
            assertEquals(
                    204,
                    client.delete(PREFIX + "/inventories/2/attachments/5", null, editor)
                            .code());
        });

        verify(attachments).attach(3, 2, InventoryAttachmentOwner.piece(7), 40, null, true);
        verify(attachments)
                .update(
                        eq(3),
                        eq(2),
                        eq(InventoryAttachmentOwner.kind(9)),
                        eq(5),
                        eq("Anleitung"),
                        isNull(),
                        isNull(),
                        isNull());
        verify(attachments).reorder(3, 2, InventoryAttachmentOwner.inventory(2), List.of(5));
        verify(attachments).detach(3, 2, InventoryAttachmentOwner.inventory(2), 5);
    }

    @Test
    void aReaderWritesNothingAndAFileIsChosen() {
        harness.run((server, client) -> {
            var reader = harness.as(TestSessions.member(3, StationPermission.INVENTORY_READ));
            var editor = harness.as(
                    TestSessions.member(3, StationPermission.INVENTORY_READ, StationPermission.INVENTORY_EDIT));
            assertEquals(
                    403,
                    client.post(PREFIX + "/inventories/2/attachments", body("{\"fileId\": 40}"), reader)
                            .code());
            assertEquals(
                    403,
                    client.delete(PREFIX + "/inventories/2/attachments/5", null, reader)
                            .code());
            assertEquals(
                    400,
                    client.post(PREFIX + "/inventories/2/attachments", body("{}"), editor)
                            .code());
        });
    }

    @Test
    void aMemberReadsTheDocumentsOfTheirOwnGear() {
        when(attachments.listForMember(anyInt(), anyInt())).thenReturn(List.of(DOCUMENT));
        harness.run((server, client) -> {
            var member = harness.as(TestSessions.member(3, StationPermission.USER));
            assertEquals(
                    200,
                    client.get(PREFIX + "/my-inventory-items/7/attachments", member)
                            .code());
            assertEquals(
                    403,
                    client.get(PREFIX + "/inventory-items/7/attachments", member)
                            .code());
        });
    }

    @Test
    void anEditorWritesTheDocumentsOfAnInventoryAndAKind() {
        harness.run((server, client) -> {
            var editor = harness.as(
                    TestSessions.member(3, StationPermission.INVENTORY_READ, StationPermission.INVENTORY_EDIT));
            assertEquals(
                    201,
                    client.post(PREFIX + "/inventories/2/attachments", body("{\"fileId\": 40}"), editor)
                            .code());
            assertEquals(
                    204,
                    client.put(
                                    PREFIX + "/inventories/2/attachments/5",
                                    body("{\"label\": \"Regeln\", \"internal\": true}"),
                                    editor)
                            .code());
            assertEquals(
                    201,
                    client.post(
                                    PREFIX + "/inventories/2/arts/9/attachments",
                                    body("{\"fileId\": 41, \"label\": \"Anleitung\"}"),
                                    editor)
                            .code());
            assertEquals(
                    204,
                    client.put(
                                    PREFIX + "/inventories/2/arts/9/attachments/order",
                                    body("{\"attachmentIds\": [5]}"),
                                    editor)
                            .code());
            assertEquals(
                    204,
                    client.delete(PREFIX + "/inventories/2/arts/9/attachments/5", null, editor)
                            .code());
            assertEquals(
                    400,
                    client.post(PREFIX + "/inventories/2/arts/9/attachments", body("{}"), editor)
                            .code());
        });

        verify(attachments).attach(3, 2, InventoryAttachmentOwner.inventory(2), 40, null, false);
        verify(attachments).update(3, 2, InventoryAttachmentOwner.inventory(2), 5, "Regeln", true, null, null);
        verify(attachments).attach(3, 2, InventoryAttachmentOwner.kind(9), 41, "Anleitung", false);
        verify(attachments).reorder(3, 2, InventoryAttachmentOwner.kind(9), List.of(5));
        verify(attachments).detach(3, 2, InventoryAttachmentOwner.kind(9), 5);
    }

    @Test
    void aReaderIsHandedTheFileAndThePictureOfAnInventorysDocument() {
        when(attachments.readable(anyInt(), anyInt(), any(), anyInt(), any()))
                .thenReturn(new InventoryAttachmentService.ReadableFile(DOCUMENT, 3));
        when(media.read(3, "h"))
                .thenReturn(Optional.of(new MediaContent("pdf".getBytes(StandardCharsets.UTF_8), "application/pdf")));
        when(media.readPicture(eq(3), eq("h"), eq("application/pdf"), any()))
                .thenReturn(Optional.of(new MediaContent(new byte[] {1}, "image/png")));

        harness.run((server, client) -> {
            var reader = harness.as(TestSessions.member(3, StationPermission.INVENTORY_READ));
            var file = client.get(PREFIX + "/inventories/2/attachments/5/file", reader);
            assertEquals(200, file.code());
            assertEquals("pdf", file.body().string());
            assertEquals(
                    200,
                    client.get(PREFIX + "/inventories/2/attachments/5/picture?w=120", reader)
                            .code());
            assertEquals(
                    200,
                    client.get(PREFIX + "/inventories/2/attachments/5/picture?w=breit", reader)
                            .code());
        });

        verify(attachments, times(3)).readable(eq(3), eq(2), eq(InventoryAttachmentOwner.inventory(2)), eq(5), any());
        verify(media).readPicture(3, "h", "application/pdf", 120);
        verify(media).readPicture(3, "h", "application/pdf", null);
    }
}
