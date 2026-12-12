/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.LendingDocumentOwner;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteKind;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingDocument;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingDocumentContent;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemotePiece;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProduct;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachment;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachmentLevel;
import dev.chojo.ember.feature.inventory.service.InventoryAttachmentService;
import dev.chojo.ember.feature.lending.entity.SharePolicy;
import dev.chojo.ember.feature.lending.service.LendingCatalog;
import dev.chojo.ember.feature.lending.service.LendingCatalogDocuments;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * A lending partner is shown the documents of the kinds and single pieces a product lists to it, and handed the
 * bytes of one of them only where it is among those and small enough to travel.
 */
class LendingDocumentServiceTest {
    private static final int STATION = 4;
    private static final UUID PARTNER_UID = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final RemoteProduct PRODUCT = new RemoteProduct(
            7,
            "Pumpen",
            "",
            null,
            null,
            null,
            null,
            List.of(
                    new RemoteKind(3, "Tauchpumpe", "", null, null, null, 2),
                    new RemoteKind(null, "", "", null, null, null, 1)),
            List.of(new RemotePiece(11, "TS 8", "", null, true)),
            List.of());

    private LendingCatalogService catalog;
    private LendingCatalog lendingCatalog;
    private InventoryAttachmentService documents;
    private MediaLibraryService media;
    private ServingPartner partner;
    private FederatedLendingService lending;
    private FederationTransport transport;
    private LendingDocumentService service;

    private static InventoryAttachment document(int id, InventoryAttachmentLevel level, int ownerId, long size) {
        return new InventoryAttachment(
                id,
                level,
                ownerId,
                40,
                null,
                false,
                true,
                false,
                0,
                Instant.EPOCH,
                "anleitung.pdf",
                "application/pdf",
                size,
                "hash-" + id);
    }

    @BeforeEach
    void setup() {
        catalog = mock(LendingCatalogService.class);
        documents = mock(InventoryAttachmentService.class);
        media = mock(MediaLibraryService.class);
        partner = mock(ServingPartner.class);
        when(partner.servingStationId()).thenReturn(STATION);
        var policy = SharePolicy.closed();
        when(catalog.policyOf(partner)).thenReturn(policy);
        lendingCatalog = mock(LendingCatalog.class);
        when(lendingCatalog.product(eq(STATION), same(policy), eq(7), isNull(), isNull()))
                .thenReturn(PRODUCT);
        when(documents.lendable(List.of(3), List.of(11)))
                .thenReturn(List.of(
                        document(1, InventoryAttachmentLevel.KIND, 3, 8),
                        document(2, InventoryAttachmentLevel.PIECE, 11, 2048)));
        var api = mock(Api.class);
        when(api.maxUploadSizeBytes()).thenReturn(1024L);
        lending = mock(FederatedLendingService.class);
        transport = mock(FederationTransport.class);
        service = new LendingDocumentService(
                catalog, new LendingCatalogDocuments(lendingCatalog, documents), lending, media, transport, api);
    }

    @Test
    void aPartnerIsShownTheDocumentsOfTheKindsAndPiecesTheProductLists() {
        List<RemoteLendingDocument> shown = service.serveDocuments(partner, 7);

        assertEquals(
                List.of(1, 2), shown.stream().map(RemoteLendingDocument::id).toList());
        assertEquals(LendingDocumentOwner.PIECE, shown.get(1).owner());
        assertEquals(11, shown.get(1).ownerId());
        verify(documents).lendable(List.of(3), List.of(11));
    }

    @Test
    void aPartnerIsHandedTheBytesOfADocumentItIsShown() {
        byte[] bytes = "Handbuch".getBytes(StandardCharsets.UTF_8);
        when(media.read(STATION, "hash-1")).thenReturn(Optional.of(new MediaContent(bytes, "application/pdf")));

        var content = service.serveContent(partner, 7, 1);

        assertEquals(1, content.documentId());
        assertEquals("application/pdf", content.mimeType());
        assertEquals("Handbuch", new String(Base64.getDecoder().decode(content.base64()), StandardCharsets.UTF_8));
    }

    @Test
    void aDocumentNotShownOrTooLargeIsNotHandedOver() {
        assertEquals(
                FederationRefusal.LENDING_DOCUMENT_NOT_OFFERED,
                assertThrows(RefusalResponse.class, () -> service.serveContent(partner, 7, 99))
                        .refusal());
        assertEquals(
                FederationRefusal.LENDING_DOCUMENT_TOO_LARGE,
                assertThrows(RefusalResponse.class, () -> service.serveContent(partner, 7, 2))
                        .refusal());
    }

    @Test
    void aProductNotOfferedHandsOverNoDocument() {
        when(lendingCatalog.product(anyInt(), any(), anyInt(), any(), any()))
                .thenThrow(FederationRefusal.LENDING_PRODUCT_NOT_OFFERED.raise());

        assertEquals(
                FederationRefusal.LENDING_DOCUMENT_NOT_OFFERED,
                assertThrows(RefusalResponse.class, () -> service.serveContent(partner, 7, 1))
                        .refusal());
    }

    @Test
    void aStationAsksOnlyAPartnerThatLendsToItAndAtThatPartnersAddress() {
        var lender = mock(FederationPartner.class);
        when(lending.lendingPartnerOf(STATION, PARTNER_UID)).thenReturn(lender);
        var content = new RemoteLendingDocumentContent(1, "a.pdf", "application/pdf", "AA==");
        when(transport.get(eq(lender), any(), eq(RemoteLendingDocumentContent.class)))
                .thenReturn(content);

        service.partnerDocuments(STATION, PARTNER_UID, 7);
        assertEquals(content, service.partnerDocument(STATION, PARTNER_UID, 7, 1));

        verify(transport)
                .getList(lender, RemoteLendingRoutes.GET_PRODUCT_DOCUMENTS.at("7"), RemoteLendingDocument.class);
        verify(transport)
                .get(
                        lender,
                        RemoteLendingRoutes.GET_PRODUCT_DOCUMENT_CONTENT.at("7", "1"),
                        RemoteLendingDocumentContent.class);
    }

    @Test
    void aStationThatIsNotLentToAsksNobody() {
        assertEquals(
                FederationRefusal.LENDING_DOCUMENT_NOT_OFFERED,
                assertThrows(RefusalResponse.class, () -> service.partnerDocuments(STATION, PARTNER_UID, 7))
                        .refusal());
        assertEquals(
                FederationRefusal.LENDING_DOCUMENT_NOT_OFFERED,
                assertThrows(RefusalResponse.class, () -> service.partnerDocument(STATION, PARTNER_UID, 7, 1))
                        .refusal());
        verifyNoInteractions(transport);
    }
}
