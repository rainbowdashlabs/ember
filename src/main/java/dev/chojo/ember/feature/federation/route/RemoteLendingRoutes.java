/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.feature.federation.contract.FederationContractBinder;
import dev.chojo.ember.feature.federation.contract.FederationEndpoint;
import dev.chojo.ember.feature.federation.contract.FederationSurface;
import dev.chojo.ember.feature.federation.entity.LendingMessage;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.transport.FederationEndpoints;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachment;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachmentLevel;
import dev.chojo.ember.feature.lending.route.LendingRoutes;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Server-to-server lending endpoints served to federation partners, through the serving functions
 * of {@code FederatedLendingService}. Requests carry an RSA-signed envelope instead of a user session; the
 * consumer side lives in {@link FederatedLendingRoutes} and {@link LendingRoutes}.
 *
 * <p>A request between two instances is written down on both of them and addressed by the identity
 * both copies carry, never by either instance's own row number.
 */
@Singleton
public class RemoteLendingRoutes implements Routes {

    public static final FederationEndpoint GET_PRODUCTS =
            FederationEndpoint.get(FederationSurface.INVENTORY_LEND, "/remote/lending/products", RemoteProducts.class);
    public static final FederationEndpoint GET_PRODUCT = FederationEndpoint.get(
            FederationSurface.INVENTORY_LEND, "/remote/lending/products/{inventoryId}", RemoteProduct.class);
    public static final FederationEndpoint PRODUCT_BATCH = FederationEndpoint.post(
            FederationSurface.INVENTORY_LEND,
            "/remote/lending/products/batch",
            RemoteProductQuery.class,
            RemoteProductBatch.class);
    public static final FederationEndpoint GET_PRODUCT_DAYS = FederationEndpoint.get(
            FederationSurface.INVENTORY_LEND, "/remote/lending/products/{inventoryId}/days", RemoteProductDays.class);
    public static final FederationEndpoint CREATE_REQUEST = FederationEndpoint.post(
            FederationSurface.INVENTORY_LEND,
            "/remote/lending/requests",
            RemoteLendingRequest.class,
            RemoteLendingAccepted.class);
    public static final FederationEndpoint CHANGE_STATUS = FederationEndpoint.post(
                    FederationSurface.INVENTORY_LEND,
                    "/remote/lending/requests/{requestUid}/status",
                    RemoteLendingStatus.class,
                    Void.class)
            .keepingInStep();
    public static final FederationEndpoint GET_PICTURE = FederationEndpoint.get(
            FederationSurface.INVENTORY_LEND, "/remote/lending/pictures/{pictureKey}", RemoteLendingPicture.class);
    /** The documents of a product's kinds and single pieces the lending station shows its partners. */
    public static final FederationEndpoint GET_PRODUCT_DOCUMENTS = FederationEndpoint.getList(
            FederationSurface.INVENTORY_LEND,
            "/remote/lending/products/{inventoryId}/documents",
            RemoteLendingDocument.class);
    /** One such document with its bytes, within the size this instance accepts as an upload. */
    public static final FederationEndpoint GET_PRODUCT_DOCUMENT_CONTENT = FederationEndpoint.get(
            FederationSurface.INVENTORY_LEND,
            "/remote/lending/products/{inventoryId}/documents/{documentId}/content",
            RemoteLendingDocumentContent.class);

    public static final FederationEndpoint GET_MESSAGES = FederationEndpoint.getList(
            FederationSurface.INVENTORY_LEND, "/remote/lending/requests/{requestUid}/messages", LendingMessage.class);
    public static final FederationEndpoint MESSAGE_NOTICE = FederationEndpoint.post(
                    FederationSurface.INVENTORY_LEND,
                    "/remote/lending/requests/{requestUid}/notices",
                    RemoteLendingNotice.class,
                    Void.class)
            .keepingInStep();

    public static final List<FederationEndpoint> CONTRACT = List.of(
            GET_PRODUCTS,
            GET_PRODUCT,
            PRODUCT_BATCH,
            GET_PRODUCT_DAYS,
            GET_PICTURE,
            GET_PRODUCT_DOCUMENTS,
            GET_PRODUCT_DOCUMENT_CONTENT,
            CREATE_REQUEST,
            CHANGE_STATUS,
            GET_MESSAGES,
            MESSAGE_NOTICE);

    private final FederationEndpoints endpoints;

    @Inject
    public RemoteLendingRoutes(FederationEndpoints endpoints) {
        this.endpoints = endpoints;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        FederationContractBinder.register(routes, prefix, CONTRACT, endpoints, binder -> binder.serve(GET_PRODUCTS)
                .serve(GET_PRODUCT)
                .serve(PRODUCT_BATCH)
                .serve(GET_PRODUCT_DAYS)
                .serve(GET_PICTURE)
                .serve(GET_PRODUCT_DOCUMENTS)
                .serve(GET_PRODUCT_DOCUMENT_CONTENT)
                .serveCreated(CREATE_REQUEST)
                .serve(CHANGE_STATUS)
                .serve(GET_MESSAGES)
                .serve(MESSAGE_NOTICE));
    }

    /**
     * What a station offers the asking partner, one product per inventory.
     *
     * @param products       the inventories with something on offer, best search match first
     * @param offersAnything whether the station offers the partner anything at all, which distinguishes
     *                       "nothing is shared with you" from "nothing is free just now"
     */
    public record RemoteProducts(List<RemoteProductSummary> products, boolean offersAnything) {}

    /**
     * One inventory as a tile of the lending catalog.
     *
     * @param inventoryId  the inventory
     * @param name         what the station calls it
     * @param teaser       the start of its description without Markdown, empty where there is none
     * @param pictureKey   the key of its photo, to ask {@link #GET_PICTURE} for, or {@code null}
     * @param icon         the icon it is drawn with, or {@code null}
     * @param color        the colour of that icon, or {@code null}
     * @param kinds        how many count rows it offers: its kinds, or one for an inventory of copies
     * @param pieces       how many single pieces it offers, the pieces without a kind of an inventory
     *                     of different things
     * @param free         how many pieces are free in the days asked for, today's where none were
     * @param matched      the names of the kinds or pieces a search reached it through, empty where it
     *                     matched itself or nothing was searched for
     * @param rank         how well it matched the search, higher is better, {@code 0} without a search;
     *                     every station ranks by the same rule, so ranks compare across stations
     * @param sets         the sets of the product on offer with whole sets free, a tile each
     * @param viaGroups    the uids of the federation groups the rules offering its pieces are aimed at that hold
     *                     the pair with the partner, also where a rule targets the partner directly; null from a
     *                     partner that does not send it yet
     * @param matchedKinds the kinds on offer with something free that a search reached the product through, a tile
     *                     each, at most {@link #MAX_KIND_TILES}; null from a partner that does not send them yet
     */
    public record RemoteProductSummary(
            int inventoryId,
            String name,
            String teaser,
            @Nullable String pictureKey,
            @Nullable String icon,
            @Nullable String color,
            int kinds,
            int pieces,
            int free,
            List<String> matched,
            double rank,
            List<RemoteSetTile> sets,
            @Nullable List<UUID> viaGroups,
            @Nullable List<RemoteKindTile> matchedKinds) {

        /**
         * This tile as it reached the reader through the given federation groups, with no more kind tiles than a
         * catalog shows of one product.
         *
         * @param groups the uids of the groups
         * @return the tile carrying them
         */
        public RemoteProductSummary withViaGroups(List<UUID> groups) {
            return new RemoteProductSummary(
                    inventoryId,
                    name,
                    teaser,
                    pictureKey,
                    icon,
                    color,
                    kinds,
                    pieces,
                    free,
                    matched,
                    rank,
                    sets,
                    groups,
                    matchedKinds == null
                            ? null
                            : matchedKinds.stream().limit(MAX_KIND_TILES).toList());
        }
    }

    /** The most kinds of one product a search shows as tiles of their own. */
    public static final int MAX_KIND_TILES = 3;

    /**
     * A kind of a product that a search reached, as a tile of its own beside the product.
     *
     * @param artId      the kind
     * @param name       what the station calls it
     * @param teaser     the start of its description without Markdown, empty where there is none
     * @param pictureKey the key of its photo, the product's where it has none, or {@code null}
     * @param icon       the icon it is drawn with, the product's where it has none, or {@code null}
     * @param color      the colour of that icon, or {@code null}
     * @param free       how many of it are free in the days asked for, today's where none were
     */
    public record RemoteKindTile(
            int artId,
            String name,
            String teaser,
            @Nullable String pictureKey,
            @Nullable String icon,
            @Nullable String color,
            int free) {}

    /**
     * A set of a product as the catalog lists it, a tile of its own.
     *
     * @param setId      the set
     * @param name       what the station calls it
     * @param teaser     the start of its description without Markdown
     * @param pictureKey the key of its photo, or {@code null}
     * @param free       how many whole sets are free on the days asked about
     */
    public record RemoteSetTile(
            int setId, String name, String teaser, @Nullable String pictureKey, int free) {}

    /**
     * A set on a product's page: what it is, what one set holds, and how many whole sets are free.
     *
     * @param setId       the set
     * @param name        what the station calls it
     * @param description its description in Markdown, empty where there is none
     * @param pictureKey  the key of its photo, or {@code null}
     * @param free        how many whole sets are free on the days asked about
     * @param parts       what one set holds
     */
    public record RemoteSet(
            int setId,
            String name,
            String description,
            @Nullable String pictureKey,
            int free,
            List<RemoteSetPart> parts) {}

    /**
     * One part of a set: a kind in a number, or one single piece.
     *
     * @param artId    the kind, or {@code null} for a single piece
     * @param itemId   the single piece, or {@code null} for a kind
     * @param quantity how many of it one set holds
     * @param name     the kind's or the piece's name
     */
    public record RemoteSetPart(
            @Nullable Integer artId, @Nullable Integer itemId, int quantity, String name) {}

    /**
     * One inventory as the product page shows it. Pieces with a kind are counted per kind; in an
     * inventory of different things the pieces without a kind are listed one by one; an inventory of
     * copies is one count row without a kind.
     *
     * @param inventoryId the inventory
     * @param name        what the station calls it
     * @param description its description in Markdown, empty where there is none
     * @param pictureKey  the key of its photo, or {@code null}
     * @param icon        the icon it is drawn with, or {@code null}
     * @param color       the colour of that icon, or {@code null}
     * @param address     where the gear is kept, or {@code null} where the station gives no address
     * @param kinds       the count rows on offer, with their free counts
     * @param pieces      the single pieces on offer, each free or not in the days asked for
     * @param sets        the sets on offer, each with how many whole sets are free
     * @param viaGroups   the uids of the federation groups some piece of it is offered through, as for
     *                    {@link RemoteProductSummary#viaGroups()}; null from a partner that does not send it yet
     * @param longestDays how many days one loan of the lending station may last at most; null from a partner that
     *                    does not send it yet
     */
    public record RemoteProduct(
            int inventoryId,
            String name,
            String description,
            @Nullable String pictureKey,
            @Nullable String icon,
            @Nullable String color,
            @Nullable RemoteAddress address,
            List<RemoteKind> kinds,
            List<RemotePiece> pieces,
            List<RemoteSet> sets,
            @Nullable List<UUID> viaGroups,
            @Nullable Integer longestDays) {

        /** A product without the lending station's longest period, as a partner that does not send it yet. */
        public RemoteProduct(
                int inventoryId,
                String name,
                String description,
                @Nullable String pictureKey,
                @Nullable String icon,
                @Nullable String color,
                @Nullable RemoteAddress address,
                List<RemoteKind> kinds,
                List<RemotePiece> pieces,
                List<RemoteSet> sets,
                @Nullable List<UUID> viaGroups) {
            this(
                    inventoryId,
                    name,
                    description,
                    pictureKey,
                    icon,
                    color,
                    address,
                    kinds,
                    pieces,
                    sets,
                    viaGroups,
                    null);
        }

        /** A product whose rules are aimed at no federation group holding the pair. */
        public RemoteProduct(
                int inventoryId,
                String name,
                String description,
                @Nullable String pictureKey,
                @Nullable String icon,
                @Nullable String color,
                @Nullable RemoteAddress address,
                List<RemoteKind> kinds,
                List<RemotePiece> pieces,
                List<RemoteSet> sets) {
            this(inventoryId, name, description, pictureKey, icon, color, address, kinds, pieces, sets, List.of());
        }

        /**
         * This product as it reached the reader through the given federation groups.
         *
         * @param groups the uids of the groups
         * @return the product carrying them
         */
        public RemoteProduct withViaGroups(List<UUID> groups) {
            return new RemoteProduct(
                    inventoryId,
                    name,
                    description,
                    pictureKey,
                    icon,
                    color,
                    address,
                    kinds,
                    pieces,
                    sets,
                    groups,
                    longestDays);
        }

        /**
         * This product with the longest a loan of its lending station may last.
         *
         * @param days the days
         * @return the product carrying them
         */
        public RemoteProduct withLongestDays(int days) {
            return new RemoteProduct(
                    inventoryId,
                    name,
                    description,
                    pictureKey,
                    icon,
                    color,
                    address,
                    kinds,
                    pieces,
                    sets,
                    viaGroups,
                    days);
        }

        /** The piece of this product with that id, where it lists one: on its own or under its kind. */
        public Optional<RemotePiece> piece(int itemId) {
            return Stream.concat(pieces.stream(), kinds.stream().flatMap(kind -> kind.listedPieces().stream()))
                    .filter(piece -> piece.itemId() == itemId)
                    .findFirst();
        }

        /** The kinds this product lists, leaving out the row of pieces without a kind. */
        public List<Integer> kindIds() {
            return kinds.stream()
                    .map(RemoteKind::artId)
                    .filter(Objects::nonNull)
                    .toList();
        }

        /** The pieces this product lists one by one: on their own or under their kind. */
        public List<Integer> pieceIds() {
            return Stream.concat(pieces.stream(), kinds.stream().flatMap(kind -> kind.listedPieces().stream()))
                    .map(RemotePiece::itemId)
                    .toList();
        }

        /** The set of this product with that id, where it offers it. */
        public Optional<RemoteSet> set(int setId) {
            return sets.stream().filter(set -> set.setId() == setId).findFirst();
        }

        /** The count row of this product for that kind, the one without kind for {@code null}. */
        public Optional<RemoteKind> kind(@Nullable Integer artId) {
            return kinds.stream()
                    .filter(kind -> Objects.equals(kind.artId(), artId))
                    .findFirst();
        }
    }

    /**
     * Several products asked about at once, over the same days.
     *
     * @param inventoryIds the inventories; a missing list asks about none
     * @param from         the first day the gear is wanted, or {@code null} for today
     * @param to           the last day, or {@code null} for the first one
     */
    public record RemoteProductQuery(
            @Nullable List<Integer> inventoryIds,
            @Nullable LocalDate from,
            @Nullable LocalDate to) {}

    /**
     * The products of a {@link RemoteProductQuery} that are on offer to the asking station; an
     * inventory not on offer, or not known, is left out.
     *
     * @param products the products, in the order asked
     */
    public record RemoteProductBatch(List<RemoteProduct> products) {}

    /**
     * Where a station keeps what it lends, as its settings give it.
     *
     * @param addressLine street and number
     * @param postalCode  the postal code
     * @param city        the city
     * @param country     the country
     */
    public record RemoteAddress(String addressLine, String postalCode, String city, String country) {}

    /**
     * One kind of a product with what is free of it.
     *
     * @param artId       the kind, or {@code null} for the one count row of an inventory of copies
     * @param name        what it is called, empty for that row
     * @param description its description in Markdown, empty where there is none
     * @param pictureKey  the key of its photo, the inventory's where it has none, or {@code null}
     * @param icon        the icon it is drawn with, or {@code null}
     * @param color       the colour of that icon, or {@code null}
     * @param free        how many are free in the days asked for, today's where none were
     * @param fields      the values of the fields the station shows in lending, per field the distinct
     *                    values of the pieces on offer; {@code null} from a station that sends none
     * @param pieces      the pieces of the kind on offer, each to be asked for on its own, listed where
     *                    they differ in a field the station shows; {@code null} or empty otherwise and
     *                    from a station that sends none
     */
    public record RemoteKind(
            @Nullable Integer artId,
            String name,
            String description,
            @Nullable String pictureKey,
            @Nullable String icon,
            @Nullable String color,
            int free,
            @Nullable List<RemoteFieldValue> fields,
            @Nullable List<RemotePiece> pieces) {

        /** A kind without shared values, as a station that shows none describes it. */
        public RemoteKind(
                @Nullable Integer artId,
                String name,
                String description,
                @Nullable String pictureKey,
                @Nullable String icon,
                @Nullable String color,
                int free) {
            this(artId, name, description, pictureKey, icon, color, free, null, null);
        }

        /**
         * The shared values, empty where none came.
         *
         * @return the values
         */
        public List<RemoteFieldValue> sharedFields() {
            return fields == null ? List.of() : fields;
        }

        /**
         * The pieces listed one by one, empty where none came.
         *
         * @return the pieces
         */
        public List<RemotePiece> listedPieces() {
            return pieces == null ? List.of() : pieces;
        }
    }

    /**
     * One single piece of a product: a piece without a kind in an inventory of different things.
     *
     * @param itemId      the piece
     * @param name        what it is called
     * @param description its description in Markdown, empty where there is none
     * @param pictureKey  the key of the photo it is shown with: its own or its inventory's, or
     *                    {@code null}
     * @param free        whether it is free in the days asked for, today where none were
     * @param fields      the values of the fields the station shows in lending; {@code null} from a
     *                    station that sends none
     */
    public record RemotePiece(
            int itemId,
            String name,
            String description,
            @Nullable String pictureKey,
            boolean free,
            @Nullable List<RemoteFieldValue> fields) {

        /** A piece without shared values, as a station that shows none describes it. */
        public RemotePiece(int itemId, String name, String description, @Nullable String pictureKey, boolean free) {
            this(itemId, name, description, pictureKey, free, null);
        }

        /**
         * The shared values, empty where none came.
         *
         * @return the values
         */
        public List<RemoteFieldValue> sharedFields() {
            return fields == null ? List.of() : fields;
        }
    }

    /**
     * The value of one field a station shows partner stations in lending, written out by that station.
     *
     * @param label  the field's label
     * @param values the value of a piece, or for a kind the distinct values of its pieces on offer, the
     *               most frequent first
     * @param more   whether a kind's pieces hold further values beyond those listed
     */
    public record RemoteFieldValue(String label, List<String> values, boolean more) {}

    /**
     * What is free of a product on each day of a month.
     *
     * @param days one entry per day of the month, in order
     */
    public record RemoteProductDays(List<RemoteDay> days) {}

    /**
     * One day of a product's calendar.
     *
     * @param day     the day
     * @param blocked whether the station lends none of it that day
     * @param counts  per kind, or for the one piece asked about, what is free and what is offered
     */
    public record RemoteDay(LocalDate day, boolean blocked, List<RemoteDayCount> counts) {}

    /**
     * What is free of one kind or one piece on a day.
     *
     * @param artId   the kind, or {@code null} for the count row of an inventory of copies, the single
     *                pieces or one piece
     * @param itemId  the piece asked about, or {@code null}
     * @param singles whether the row counts the single pieces of the product together
     * @param free    how many are free that day, never below zero
     * @param offered how many are on offer at all
     * @param setId   the set the row counts whole sets of, or {@code null}
     */
    public record RemoteDayCount(
            @Nullable Integer artId,
            @Nullable Integer itemId,
            boolean singles,
            int free,
            int offered,
            @Nullable Integer setId) {}

    /**
     * A photo of offered gear. The contract carries only JSON, so the picture travels encoded in it, drawn
     * small by the lending station before it leaves.
     *
     * @param mimeType the type of the picture
     * @param base64   the picture, Base64 encoded
     */
    public record RemoteLendingPicture(String mimeType, String base64) {}

    /**
     * A document a lending station shows with a kind or a single piece it offers.
     *
     * @param id       the document
     * @param owner    whether it belongs to a kind or to a piece
     * @param ownerId  the kind or the piece
     * @param name     the name it is shown by
     * @param fileName the name of its file
     * @param mimeType the type of its file
     * @param fileSize the size of its file in bytes
     */
    public record RemoteLendingDocument(
            int id,
            LendingDocumentOwner owner,
            int ownerId,
            String name,
            String fileName,
            String mimeType,
            long fileSize) {

        public static RemoteLendingDocument of(InventoryAttachment document) {
            return new RemoteLendingDocument(
                    document.id(),
                    document.level() == InventoryAttachmentLevel.PIECE
                            ? LendingDocumentOwner.PIECE
                            : LendingDocumentOwner.KIND,
                    document.ownerId(),
                    document.displayName(),
                    document.fileName(),
                    document.mimeType(),
                    document.fileSize());
        }
    }

    /** What a document shown in lending belongs to, as the contract between two instances names it. */
    public enum LendingDocumentOwner {
        /** A kind of the product. */
        KIND,
        /** A single piece of the product. */
        PIECE
    }

    /**
     * One such document with its bytes, encoded because the contract between two instances speaks JSON.
     *
     * @param documentId the document
     * @param fileName   the name of its file
     * @param mimeType   the type of its file
     * @param base64     the file, Base64 encoded
     */
    public record RemoteLendingDocumentContent(int documentId, String fileName, String mimeType, String base64) {}

    /**
     * A request for gear, as the borrowing station sends it to the lending one.
     *
     * @param uid      the identity both copies of the request carry
     * @param dateFrom the first day the gear is wanted; a request without one is refused
     * @param dateTo   the last day, {@code null} from an instance that still sends none for one day
     * @param occasion what the request is for, a copy of the appointment's name
     * @param lines    what is asked for, each line naming gear of the lending station
     */
    public record RemoteLendingRequest(
            UUID uid,
            @Nullable LocalDate dateFrom,
            @Nullable LocalDate dateTo,
            String occasion,
            List<RemoteLendingLine> lines) {}

    /**
     * One line of a request.
     *
     * @param inventoryId the inventory the line draws from, or {@code null}
     * @param itemId      the piece the line names, or {@code null}
     * @param artId       the kind of thing the line asks for, or {@code null}
     */
    public record RemoteLendingLine(
            @Nullable Integer inventoryId,
            @Nullable Integer itemId,
            @Nullable Integer artId,
            int quantity) {}

    /**
     * The lending station's answer to a request it wrote down.
     *
     * @param labels what it calls each line, in line order, for the borrowing station to show
     */
    public record RemoteLendingAccepted(List<String> labels) {}

    /**
     * A request moved on by one of the two stations.
     *
     * @param status the state it moved to
     * @param reason why, where it was declined, or {@code null}
     * @param pieces what the lending station handed over, where it moved to lent; empty otherwise and
     *               from a station that does not list them
     */
    public record RemoteLendingStatus(
            LendingStatus status,
            @Nullable String reason,
            @Nullable List<RemoteLendingPiece> pieces) {

        /** A move that hands nothing over. */
        public RemoteLendingStatus(LendingStatus status, @Nullable String reason) {
            this(status, reason, List.of());
        }

        /**
         * What was handed over, empty where nothing was listed.
         *
         * @return the pieces
         */
        public List<RemoteLendingPiece> handedOver() {
            return pieces == null ? List.of() : pieces;
        }
    }

    /**
     * One piece the lending station handed over, which the borrowing station writes down as a
     * borrowed copy.
     *
     * @param line       the position of the line it was lent on, counted from 0 in line order, which
     *                   both copies of a request share
     * @param internalId the piece's identifier, or {@code null}
     * @param name       the piece's name, or {@code null} where the lending station sent none
     */
    public record RemoteLendingPiece(
            int line, @Nullable String internalId, @Nullable String name) {}

    /**
     * Word that a message was written on a request, so the other station's managers hear of it.
     *
     * @param senderName who wrote it
     */
    public record RemoteLendingNotice(String senderName) {}
}
