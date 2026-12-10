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
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingDocument;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingDocumentContent;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProduct;
import dev.chojo.ember.feature.federation.transport.FederationEndpoints;
import dev.chojo.ember.feature.federation.transport.FederationServer;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachment;
import dev.chojo.ember.feature.inventory.service.InventoryAttachmentService;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Base64;
import java.util.List;
import java.util.UUID;

/**
 * The documents a lending station shows with the kinds and single pieces it offers a partner, and the same
 * documents as the partner's members see them.
 *
 * <p>Only open documents marked for lending travel, and only of kinds and pieces the product lists to the
 * asking partner at all. A document is answered as not offered whenever any of that fails, so asking by id
 * reveals nothing about documents kept back. The bytes cross only within the size this instance accepts as
 * an upload, the same rule as for an appointment's files.
 */
@Singleton
public class LendingDocumentService implements FederationServer {
    private final LendingCatalogService catalog;
    private final FederatedLendingService federatedLending;
    private final InventoryAttachmentService documents;
    private final MediaLibraryService media;
    private final FederationTransport transport;
    private final Api apiConfig;

    @Inject
    public LendingDocumentService(
            LendingCatalogService catalog,
            FederatedLendingService federatedLending,
            InventoryAttachmentService documents,
            MediaLibraryService media,
            FederationTransport transport,
            Api apiConfig) {
        this.catalog = catalog;
        this.federatedLending = federatedLending;
        this.documents = documents;
        this.media = media;
        this.transport = transport;
        this.apiConfig = apiConfig;
    }

    /** Registers the answers this station gives a lending partner asking for documents. */
    @Override
    public void serveOn(FederationEndpoints endpoints) {
        endpoints.serve(
                RemoteLendingRoutes.GET_PRODUCT_DOCUMENTS,
                (partner, params, body) -> serveDocuments(partner, params.integer("inventoryId")));
        endpoints.serve(
                RemoteLendingRoutes.GET_PRODUCT_DOCUMENT_CONTENT,
                (partner, params, body) ->
                        serveContent(partner, params.integer("inventoryId"), params.integer("documentId")));
    }

    /**
     * The documents of a product's kinds and single pieces the asking partner may see.
     *
     * @param partner     the partnership the question arrived on
     * @param inventoryId the inventory offered as the product
     * @return the documents, kind documents first
     * @throws RefusalResponse when the inventory offers the partner nothing
     */
    public List<RemoteLendingDocument> serveDocuments(ServingPartner partner, int inventoryId) {
        return lendable(partner, inventoryId).stream()
                .map(RemoteLendingDocument::of)
                .toList();
    }

    /**
     * One such document with its bytes.
     *
     * @param partner     the partnership the question arrived on
     * @param inventoryId the inventory offered as the product
     * @param documentId  the document
     * @return the document's file
     */
    public RemoteLendingDocumentContent serveContent(ServingPartner partner, int inventoryId, int documentId) {
        List<InventoryAttachment> shown;
        try {
            shown = lendable(partner, inventoryId);
        } catch (RefusalResponse e) {
            throw FederationRefusal.LENDING_DOCUMENT_NOT_OFFERED.raise();
        }
        var document = shown.stream()
                .filter(found -> found.id() == documentId)
                .findFirst()
                .orElseThrow(FederationRefusal.LENDING_DOCUMENT_NOT_OFFERED::raise);
        if (document.fileSize() > apiConfig.maxUploadSizeBytes()) {
            throw FederationRefusal.LENDING_DOCUMENT_TOO_LARGE.raise();
        }
        var file = media.read(partner.servingStationId(), document.contentHash())
                .orElseThrow(FederationRefusal.LENDING_DOCUMENT_NOT_OFFERED::raise);
        return new RemoteLendingDocumentContent(
                document.id(),
                document.fileName(),
                file.contentType(),
                Base64.getEncoder().encodeToString(file.data()));
    }

    /**
     * The documents a partner's product shows, as that partner answers them.
     *
     * @param stationId         the asking station
     * @param partnerStationUid the lending partner
     * @param inventoryId       the partner's inventory
     * @return the documents
     */
    public List<RemoteLendingDocument> partnerDocuments(int stationId, UUID partnerStationUid, int inventoryId) {
        return transport.getList(
                lendingPartner(stationId, partnerStationUid),
                RemoteLendingRoutes.GET_PRODUCT_DOCUMENTS.at(String.valueOf(inventoryId)),
                RemoteLendingDocument.class);
    }

    /**
     * One such document with its bytes, as the partner hands it over.
     *
     * @param stationId         the asking station
     * @param partnerStationUid the lending partner
     * @param inventoryId       the partner's inventory
     * @param documentId        the document
     * @return the document's file
     */
    public RemoteLendingDocumentContent partnerDocument(
            int stationId, UUID partnerStationUid, int inventoryId, int documentId) {
        return transport.get(
                lendingPartner(stationId, partnerStationUid),
                RemoteLendingRoutes.GET_PRODUCT_DOCUMENT_CONTENT.at(
                        String.valueOf(inventoryId), String.valueOf(documentId)),
                RemoteLendingDocumentContent.class);
    }

    private List<InventoryAttachment> lendable(ServingPartner partner, int inventoryId) {
        RemoteProduct product = catalog.serveProduct(partner, inventoryId, null, null);
        return documents.lendable(product.kindIds(), product.pieceIds());
    }

    private FederationPartner lendingPartner(int stationId, UUID partnerStationUid) {
        FederationPartner partner = federatedLending.lendingPartnerOf(stationId, partnerStationUid);
        if (partner == null) throw FederationRefusal.LENDING_DOCUMENT_NOT_OFFERED.raise();
        return partner;
    }
}
