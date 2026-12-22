/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.knowledgebase.service;

import dev.chojo.ember.api.MemberIdentity;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.KnowledgeBaseRefusal;
import dev.chojo.ember.api.refusal.Refusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.comment.entity.Comment;
import dev.chojo.ember.feature.comment.entity.CommentEntityType;
import dev.chojo.ember.feature.comment.entity.CommentFilter;
import dev.chojo.ember.feature.comment.entity.CommentOrigin;
import dev.chojo.ember.feature.comment.entity.CommentWriter;
import dev.chojo.ember.feature.comment.entity.NewComment;
import dev.chojo.ember.feature.comment.route.CommentResponse;
import dev.chojo.ember.feature.comment.route.CommentResponseMapper;
import dev.chojo.ember.feature.comment.service.CommentService;
import dev.chojo.ember.feature.events.repository.EventFederationRepository;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.ContentType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.entity.FederationShare;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationDisplayNames;
import dev.chojo.ember.feature.federation.service.FederationEntityResolver;
import dev.chojo.ember.feature.federation.service.FederationFanout;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federation.share.Reached;
import dev.chojo.ember.feature.federation.share.ReceivedGroups;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.federation.share.ShareReachSql;
import dev.chojo.ember.feature.federation.transport.FederationEndpoints;
import dev.chojo.ember.feature.federation.transport.FederationServer;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.knowledgebase.entity.KbAccessGrant;
import dev.chojo.ember.feature.knowledgebase.entity.KbFile;
import dev.chojo.ember.feature.knowledgebase.entity.KbFileSummary;
import dev.chojo.ember.feature.knowledgebase.entity.KbFileType;
import dev.chojo.ember.feature.knowledgebase.entity.KbFolder;
import dev.chojo.ember.feature.knowledgebase.entity.KbSearchResult;
import dev.chojo.ember.feature.knowledgebase.route.RemoteKnowledgeBaseRoutes;
import dev.chojo.ember.feature.knowledgebase.route.RemoteKnowledgeBaseRoutes.FileContentResponse;
import dev.chojo.ember.feature.knowledgebase.route.RemoteKnowledgeBaseRoutes.RemoteKbCommentDeleteRequest;
import dev.chojo.ember.feature.knowledgebase.route.RemoteKnowledgeBaseRoutes.RemoteKbCommentRequest;
import dev.chojo.ember.feature.knowledgebase.route.RemoteKnowledgeBaseRoutes.RemoteKbCommentUpdateRequest;
import dev.chojo.ember.feature.knowledgebase.route.RemoteKnowledgeBaseRoutes.RemoteKbFile;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Federated access to knowledge-base content: browsing and searching what partners share, reading
 * a single partner file, copying it into the local station, serving this station's shared files to
 * a requesting partner, and proxying comments across the partnership.
 * <p>
 * What a partner may read and write is decided by the serving functions registered in
 * {@link #serveOn}. A partner on another instance reaches them through the {@code /remote} routes, a
 * partner on this instance through the local transport, so neither this class nor the routes ever
 * ask where a partner lives.
 */
@Singleton
public class KnowledgeBaseFederationService implements FederationServer {
    private static final Logger log = LoggerFactory.getLogger(KnowledgeBaseFederationService.class);
    /** The user type that travels when the levels above an entry leave no type every one of them names. */
    static final String NOBODY = "NOBODY";
    /** How many folders up the restrictions of an entry are gathered, beyond any tree the wiki builds. */
    private static final int MAX_FOLDER_DEPTH = 64;

    private final KnowledgeBaseService knowledgeBaseService;
    private final KbContentService contentService;
    private final KbSearchService searchService;
    private final FederationService federationService;
    private final FederationRepository federationRepository;
    private final FederationTransport transport;
    private final StationRepository stationRepository;
    private final CommentService commentService;
    private final EventFederationRepository eventFederationRepository;
    private final MemberNameResolver memberNameResolver;
    private final FederationFanout fanout;
    private final FederationEntityResolver entityResolver;
    private final KbPdfExportService pdfExportService;
    private final KbAccessService accessService;
    private final ShareGroupTargets groupTargets;

    @Inject
    public KnowledgeBaseFederationService(
            KnowledgeBaseService knowledgeBaseService,
            KbContentService contentService,
            KbSearchService searchService,
            FederationService federationService,
            FederationRepository federationRepository,
            FederationTransport transport,
            StationRepository stationRepository,
            CommentService commentService,
            EventFederationRepository eventFederationRepository,
            MemberNameResolver memberNameResolver,
            FederationFanout fanout,
            FederationEntityResolver entityResolver,
            KbPdfExportService pdfExportService,
            KbAccessService accessService,
            ShareGroupTargets groupTargets) {
        this.groupTargets = groupTargets;
        this.knowledgeBaseService = knowledgeBaseService;
        this.contentService = contentService;
        this.searchService = searchService;
        this.federationService = federationService;
        this.federationRepository = federationRepository;
        this.transport = transport;
        this.stationRepository = stationRepository;
        this.commentService = commentService;
        this.eventFederationRepository = eventFederationRepository;
        this.memberNameResolver = memberNameResolver;
        this.fanout = fanout;
        this.entityResolver = entityResolver;
        this.pdfExportService = pdfExportService;
        this.accessService = accessService;
    }

    /**
     * Registers what this station serves a partner of the knowledge it shares: the top of what is
     * shared, one folder, a search, one file with or without its text, and the comments on a file.
     */
    @Override
    public void serveOn(FederationEndpoints endpoints) {
        endpoints.serve(
                RemoteKnowledgeBaseRoutes.BROWSE_KB, (partner, params, body) -> browseForPartner(partner.row()));
        endpoints.serve(
                RemoteKnowledgeBaseRoutes.BROWSE_KB_FOLDER,
                (partner, params, body) -> folderForPartner(partner.row(), params.integer("id")));
        endpoints.serve(
                RemoteKnowledgeBaseRoutes.SEARCH_KB,
                (partner, params, body) ->
                        searchForPartner(partner.row(), params.query("q").orElse(null)));
        endpoints.serve(
                RemoteKnowledgeBaseRoutes.GET_FILE,
                (partner, params, body) -> remoteFileForPartner(partner.row(), params.integer("id")));
        endpoints.serve(RemoteKnowledgeBaseRoutes.GET_FILE_CONTENT, (partner, params, body) -> {
            int fileId = params.integer("id");
            return new FileContentResponse(fileId, fileContentForPartner(partner.row(), fileId));
        });
        endpoints.serve(RemoteKnowledgeBaseRoutes.LIST_COMMENTS, (partner, params, body) -> {
            int fileId = params.integer("fileId");
            fileForPartner(partner.row(), fileId);
            return listComments(fileId);
        });
        endpoints.<RemoteKbCommentRequest, CommentResponse>serve(
                RemoteKnowledgeBaseRoutes.CREATE_COMMENT,
                (partner, params, body) -> serveNewComment(partner, params.integer("fileId"), body));
        endpoints.<RemoteKbCommentUpdateRequest, CommentResponse>serve(
                RemoteKnowledgeBaseRoutes.UPDATE_COMMENT,
                (partner, params, body) -> toCommentResponse(updateRemoteComment(
                        partner.row(),
                        params.integer("commentId"),
                        body.remoteMemberUid(),
                        requireText(body.content()))));
        endpoints.<RemoteKbCommentDeleteRequest, Void>serve(
                RemoteKnowledgeBaseRoutes.DELETE_COMMENT, (partner, params, body) -> {
                    serveCommentDeletion(partner, params.integer("commentId"), body);
                    return null;
                });
    }

    private CommentResponse serveNewComment(ServingPartner partner, int fileId, RemoteKbCommentRequest request) {
        fileForPartner(partner.row(), fileId);
        var comment = createRemoteComment(
                fileId,
                partner.partnerId(),
                request.remoteMemberUid(),
                request.displayName(),
                request.parentId(),
                requireText(request.content()));
        return toCommentResponse(comment);
    }

    private void serveCommentDeletion(ServingPartner partner, int commentId, RemoteKbCommentDeleteRequest request) {
        var comment = requireRemoteCommentAuthor(
                partner.row(),
                commentId,
                request.remoteMemberUid(),
                KnowledgeBaseRefusal.REMOTE_KB_COMMENT_NOT_YOURS_TO_DELETE);
        if (!commentService.delete(comment)) {
            throw KnowledgeBaseRefusal.REMOTE_KB_COMMENT_NOT_DELETED.raise();
        }
    }

    private static String requireText(String content) {
        if (content == null || content.isBlank()) throw KnowledgeBaseRefusal.REMOTE_KB_COMMENT_EMPTY.raise();
        return content;
    }

    /**
     * Browses every file shared with a station, enriched with the name of the station that serves
     * it. Local partners are read from the database, remote partners over signed HTTP, all in
     * parallel.
     *
     * @param stationId the browsing station ID
     * @return the shared files of all partners that answered
     */
    public FederatedKbBrowse browseFederatedKb(int stationId, @Nullable StationUserType readerUserType) {
        var gathered = browseSharedKb(stationId);
        return new FederatedKbBrowse(
                named(gathered.folders()).stream()
                        .filter(folder -> mayRead(folder.userTypes(), readerUserType))
                        .toList(),
                namedFiles(gathered.files()).stream()
                        .filter(file -> mayRead(file.userTypes(), readerUserType))
                        .toList(),
                List.of());
    }

    /**
     * Whether a reader's own user type is one an entry names.
     *
     * <p>An entry that names none is for everybody. One that names some is for the readers of those types
     * at the stations it reached, which is the whole of what a user type means across a share: the type is
     * the reader's, held at their own station.
     */
    private static boolean mayRead(@Nullable List<String> userTypes, @Nullable StationUserType readerUserType) {
        if (userTypes == null || userTypes.isEmpty()) return true;
        return readerUserType != null && userTypes.contains(readerUserType.name());
    }

    /**
     * What is inside one folder a partner shares.
     *
     * @param stationId         the reading station
     * @param partnerStationUid the partner serving the folder
     * @param folderId          the folder being opened
     */
    public FederatedKbBrowse browseFederatedKbFolder(
            int stationId, UUID partnerStationUid, int folderId, @Nullable StationUserType readerUserType) {
        var partner = entityResolver.requireActivePartner(stationId, partnerStationUid);
        var level =
                transport.get(partner, RemoteKnowledgeBaseRoutes.BROWSE_KB_FOLDER.at(folderId), RemoteKbBrowse.class);
        String stationName = FederationDisplayNames.partnerName(stationRepository, partner, "Unknown");
        String uid = partnerStationUid.toString();
        var accepted = ReceivedGroups.of(partner.id());
        return new FederatedKbBrowse(
                level.folders().stream()
                        .filter(folder -> mayRead(folder.userTypes(), readerUserType))
                        .map(folder -> new FederatedKbFolder(
                                folder.id(),
                                folder.name(),
                                folder.description(),
                                stationName,
                                uid,
                                partner.id(),
                                folder.userTypes(),
                                accepted.keep(folder.viaGroups())))
                        .toList(),
                level.files().stream()
                        .filter(file -> mayRead(file.userTypes(), readerUserType))
                        .map(file -> new FederatedKbItem(
                                file.id(),
                                file.name(),
                                file.description(),
                                stationName,
                                uid,
                                partner.id(),
                                file.userTypes(),
                                accepted.keep(file.viaGroups())))
                        .toList(),
                level.trail().stream()
                        .map(step -> new FederatedKbFolder(
                                step.id(),
                                step.name(),
                                step.description(),
                                stationName,
                                uid,
                                partner.id(),
                                step.userTypes(),
                                accepted.keep(step.viaGroups())))
                        .toList());
    }

    private List<FederatedKbFolder> named(List<SharedKbFolder> folders) {
        return folders.stream()
                .map(folder -> {
                    var partner = federationRepository
                            .findPartnerById(folder.partnerId())
                            .orElse(null);
                    return new FederatedKbFolder(
                            folder.id(),
                            folder.name(),
                            folder.description(),
                            FederationDisplayNames.partnerName(stationRepository, partner, "Unknown"),
                            partner != null ? partner.partnerStationId().toString() : null,
                            folder.partnerId(),
                            folder.userTypes(),
                            folder.viaGroups());
                })
                .toList();
    }

    private List<FederatedKbItem> namedFiles(List<SharedKbItem> items) {
        return items.stream()
                .map(item -> {
                    var partner = federationRepository
                            .findPartnerById(item.partnerId())
                            .orElse(null);
                    String stationName = FederationDisplayNames.partnerName(stationRepository, partner, "Unknown");
                    return new FederatedKbItem(
                            item.file().id(),
                            item.file().name(),
                            item.file().description() != null ? item.file().description() : "",
                            stationName,
                            partner != null ? partner.partnerStationId().toString() : null,
                            item.partnerId(),
                            item.userTypes(),
                            item.viaGroups());
                })
                .toList();
    }

    /**
     * Collects the files every active partner shares with a station.
     *
     * @param stationId the browsing station ID
     * @return the shared files with their owning station and partnership
     */
    public SharedKbLevel browseSharedKb(int stationId) {
        var levels = fanout.fanOut(sharedKbPartners(stationId), partner -> List.of(browsePartner(partner)))
                .items();
        return new SharedKbLevel(
                levels.stream().flatMap(level -> level.folders().stream()).toList(),
                levels.stream().flatMap(level -> level.files().stream()).toList());
    }

    /**
     * Runs a search across every active partner sharing knowledge-base content.
     *
     * @param stationId      the searching station ID
     * @param query          the search terms
     * @param readerUserType the reader's user type; a match restricted to other types is left out
     * @return the matches of all partners that answered
     */
    public List<FederatedSearchResult> searchFederatedKb(
            int stationId, String query, @Nullable StationUserType readerUserType) {
        if (query == null || query.isBlank()) return List.of();
        return fanout.fanOut(sharedKbPartners(stationId), partner -> searchPartner(partner, query, readerUserType))
                .items();
    }

    /**
     * Fetches a single knowledge-base file from a federated partner for a reader of this station.
     *
     * @param readerUserType the reader's user type at this station, which has to be one the partner's
     *                       restriction of the file names, if it names any
     * @throws RefusalResponse when the partner does not share the file with this station, or
     *                         {@link KnowledgeBaseRefusal#KB_ENTRY_NOT_YOURS_TO_OPEN} when the file is
     *                         restricted to user types the reader does not have
     */
    public RemoteKbFile getFederatedKbFile(
            int localStationId, UUID partnerStationUid, int fileId, @Nullable StationUserType readerUserType) {
        var file = fileAt(entityResolver.requireActivePartner(localStationId, partnerStationUid), fileId);
        if (!mayRead(file.userTypes(), readerUserType)) throw KnowledgeBaseRefusal.KB_ENTRY_NOT_YOURS_TO_OPEN.raise();
        return file;
    }

    /**
     * A partner's file as it answers for it.
     *
     * @throws RefusalResponse {@link FederationRefusal#FEDERATION_PARTNER_DID_NOT_ANSWER} for an empty answer
     */
    private RemoteKbFile fileAt(FederationPartner partner, int fileId) {
        RemoteKbFile file = transport.get(partner, RemoteKnowledgeBaseRoutes.GET_FILE.at(fileId), RemoteKbFile.class);
        if (file == null) throw FederationRefusal.FEDERATION_PARTNER_DID_NOT_ANSWER.raise();
        return file;
    }

    /**
     * What a partner says about one of its files, kept beside a favourite of it so its tile can be
     * drawn without asking the partner every time. Only the name and kind are kept, for a member who
     * opened the file to favourite it, so the reader's user type is not asked; opening it again is.
     *
     * @throws RefusalResponse when the partner does not share the file with this station
     */
    public PartnerEntry describePartnerFile(int stationId, UUID partnerStationUid, int fileId) {
        var partner = entityResolver.requireActivePartner(stationId, partnerStationUid);
        return describe(stationId, partnerStationUid, fileAt(partner, fileId));
    }

    /** A partner file already fetched, described for keeping beside a favourite of it. */
    public PartnerEntry describe(int stationId, UUID partnerStationUid, RemoteKbFile file) {
        String fileType = file.fileType() == null ? null : file.fileType().name();
        return new PartnerEntry(file.name(), fileType, partnerName(stationId, partnerStationUid));
    }

    /**
     * What a partner says about one of its folders, kept beside a favourite of it.
     *
     * @throws RefusalResponse when the partner does not share the folder with this station, or
     *     not with a reader of this kind
     */
    public PartnerEntry describePartnerFolder(
            int stationId, UUID partnerStationUid, int folderId, @Nullable StationUserType readerUserType) {
        var level = browseFederatedKbFolder(stationId, partnerStationUid, folderId, readerUserType);
        var folder = level.trail().stream()
                .filter(step -> step.remoteId() == folderId)
                .findFirst()
                .orElseThrow(KnowledgeBaseRefusal.PARTNER_KB_FOLDER_NOT_IN_ITS_TRAIL::raise);
        return new PartnerEntry(folder.title(), null, folder.stationName());
    }

    private String partnerName(int stationId, UUID partnerStationUid) {
        var partner = federationRepository
                .findPartnerByStationAndRemoteUid(stationId, partnerStationUid)
                .orElseThrow(KnowledgeBaseRefusal.KB_FAVOURITE_PARTNER_NOT_HERE::raise);
        return FederationDisplayNames.partnerName(stationRepository, partner, "Unknown");
    }

    /**
     * A partner's entry as the partner described it.
     *
     * @param fileType the file's kind, {@code null} for a folder
     */
    public record PartnerEntry(String title, @Nullable String fileType, String stationName) {}

    /**
     * Renders a partner's knowledge-base file as a PDF, headed with the partner's name.
     *
     * @param localStationId    the reading station ID
     * @param partnerStationUid the partner station UUID
     * @param fileId            the file to render
     * @param generatedBy       the name of the person requesting the export
     * @param readerUserType    the reader's user type, checked as {@link #getFederatedKbFile} does
     * @return the rendered PDF
     * @throws RefusalResponse when the file has no written body to render or the reader may not open it
     */
    public RenderedPdf renderFederatedKbFilePdf(
            int localStationId,
            UUID partnerStationUid,
            int fileId,
            String generatedBy,
            @Nullable StationUserType readerUserType)
            throws IOException, InterruptedException {
        var file = getFederatedKbFile(localStationId, partnerStationUid, fileId, readerUserType);
        if (!KbPdfExportService.isExportable(file.fileType())) {
            throw KnowledgeBaseRefusal.PARTNER_KB_ONLY_WRITTEN_AS_PDF.raise();
        }
        String content = contentAt(entityResolver.requireActivePartner(localStationId, partnerStationUid), fileId);
        var partner = federationRepository
                .findPartnerByStationAndRemoteUid(localStationId, partnerStationUid)
                .orElse(null);
        byte[] pdf = pdfExportService.renderFederated(
                new KbPdfExportService.ExportSource(
                        file.name(), file.description(), content, file.fileType() == KbFileType.MARKDOWN),
                FederationDisplayNames.partnerName(stationRepository, partner, "?"),
                stationRepository.findById(localStationId).orElse(null),
                generatedBy);
        return new RenderedPdf(file.name() + ".pdf", pdf);
    }

    /**
     * A rendered document together with the name it should be saved under.
     */
    public record RenderedPdf(String fileName, byte[] data) {}

    /**
     * Loads a file for a requesting partner in the shape the federation contract publishes, refusing
     * files that belong to another station.
     */
    public RemoteKbFile remoteFileForPartner(FederationPartner partner, int fileId) {
        var file = fileForPartner(partner, fileId);
        return RemoteKbFile.of(
                file, stationRepository.requireUid(file.stationId()), travellingUserTypes(null, file.id()));
    }

    /**
     * Fetches the text content of a knowledge-base file from a federated partner, transparently
     * handling partners on this instance and on another one. The file is asked for first, so a reader
     * the file is not for gets no text.
     *
     * @param readerUserType the reader's user type, checked as {@link #getFederatedKbFile} does
     */
    public String getFederatedKbFileContent(
            int localStationId, UUID partnerStationUid, int fileId, @Nullable StationUserType readerUserType) {
        getFederatedKbFile(localStationId, partnerStationUid, fileId, readerUserType);
        return contentAt(entityResolver.requireActivePartner(localStationId, partnerStationUid), fileId);
    }

    private String contentAt(FederationPartner partner, int fileId) {
        var answer = transport.get(
                partner, RemoteKnowledgeBaseRoutes.GET_FILE_CONTENT.at(fileId), FileContentResponse.class);
        return answer.content() == null ? "" : answer.content();
    }

    /**
     * Copies a partner's knowledge-base file into the target station, keeping a source reference.
     * Whether the copy inherits the caller's favourite of the original is the favourites' own
     * business, answered from that reference.
     *
     * <p>The file and its text are read from the partner over federation, the same way they are
     * shown, so only what the partner shares with this station can be copied.
     *
     * @param targetStationId   the station receiving the copy
     * @param partnerStationUid the partner station that shares the file
     * @param fileId            the file's number at the partner
     * @param createdBy         the member performing the copy
     * @param readerUserType    the member's user type, checked as {@link #getFederatedKbFile} does
     * @return the created copy
     */
    public KbFile copyKbFile(
            int targetStationId,
            UUID partnerStationUid,
            int fileId,
            int createdBy,
            @Nullable StationUserType readerUserType) {
        var partner = entityResolver.requireActivePartner(targetStationId, partnerStationUid);
        var source = fileAt(partner, fileId);
        if (!mayRead(source.userTypes(), readerUserType)) {
            throw KnowledgeBaseRefusal.KB_ENTRY_NOT_YOURS_TO_OPEN.raise();
        }
        String content = contentAt(partner, fileId);
        int sourceStationId = partnerStationId(partner);
        var copied = knowledgeBaseService.createMarkdownFile(
                targetStationId, null, source.name(), source.description(), content, createdBy);
        knowledgeBaseService.setSourceReference(copied.id(), fileId, sourceStationId);
        log.info(
                "KB file {} copied from file {} (station {}) into station {} by member {}",
                copied.id(),
                fileId,
                partnerStationUid,
                targetStationId,
                createdBy);
        return knowledgeBaseService.findFile(copied.id()).orElseThrow();
    }

    /**
     * Lists the files this station shares with a requesting partner.
     *
     * @param partner the verified requesting partner
     * @return the shared files in their list representation
     */
    public RemoteKbBrowse browseForPartner(FederationPartner partner) {
        return servedLevel(partner.stationId(), partner.id());
    }

    /**
     * Shares a knowledge folder or article, with everybody or with named stations.
     *
     * <p>Naming stations on a folder names them for everything under it, and an entry inside may narrow
     * that set but not widen it: a folder for two stations holding an article for a third is a
     * contradiction, and the answer to it is a refusal rather than a guess about which one wins.
     *
     * @param stationId  the station sharing
     * @param fileId     the article, or {@code null} when sharing a folder
     * @param folderId   the folder, or {@code null} when sharing an article
     * @param scope      everybody, or the named stations
     * @param partnerIds the partnerships it is for, read only with a specific scope
     */
    public FederationShare shareEntry(
            int stationId,
            @Nullable Integer fileId,
            @Nullable Integer folderId,
            ShareScope scope,
            List<Integer> partnerIds) {
        return shareEntry(stationId, fileId, folderId, scope, partnerIds, List.of());
    }

    /**
     * Shares a knowledge folder or article, with everybody or with named stations and federation groups,
     * under the same rule as {@link #shareEntry(int, Integer, Integer, ShareScope, List)}: an entry inside a
     * folder aimed at some may be aimed at a station the folder targets or one a group of the folder holds, and
     * only at groups the folder targets.
     *
     * @param groupIds the local ids of the federation groups it is for, read only with a specific scope
     */
    public FederationShare shareEntry(
            int stationId,
            @Nullable Integer fileId,
            @Nullable Integer folderId,
            ShareScope scope,
            List<Integer> partnerIds,
            List<Integer> groupIds) {
        var reachable = inheritedAim(stationId, parentOf(fileId, folderId));
        if (reachable != null) {
            if (scope != ShareScope.SPECIFIC) {
                throw KnowledgeBaseRefusal.KB_SHARE_WIDER_THAN_ITS_FOLDER.raise();
            }
            if (!reachable.covers(partnerIds, groupIds)) {
                throw KnowledgeBaseRefusal.KB_SHARE_NAMES_STATIONS_ITS_FOLDER_DOES_NOT.raise();
            }
        }
        return federationService.createKbShare(stationId, fileId, folderId, scope, partnerIds, groupIds);
    }

    private @Nullable Integer parentOf(@Nullable Integer fileId, @Nullable Integer folderId) {
        if (fileId != null) {
            return knowledgeBaseService.findFile(fileId).map(KbFile::folderId).orElse(null);
        }
        if (folderId != null) {
            return knowledgeBaseService
                    .findFolder(folderId)
                    .map(KbFolder::parentId)
                    .orElse(null);
        }
        return null;
    }

    /**
     * Whether putting entries into a target folder would let one of their shares reach further than
     * the folder above allows.
     *
     * <p>The same rule {@link #shareEntry} enforces when a share is created, asked the other way
     * round. Without it, moving is a second way past a refusal somebody set on purpose: a folder
     * open to every partner slid under one aimed at two stations would keep reaching everybody.
     *
     * @param stationId      the station the entries belong to
     * @param folderIds      the folders being moved, subfolders included
     * @param fileIds        the articles being moved, those inside the moved folders included
     * @param targetFolderId the folder they would go into, or {@code null} for the tree root
     * @return {@code true} when a share would end up wider than the target folder allows
     */
    public boolean wouldOverreach(
            int stationId, Set<Integer> folderIds, Set<Integer> fileIds, @Nullable Integer targetFolderId) {
        var reachable = inheritedAim(stationId, targetFolderId);
        if (reachable == null) return false;
        for (var share : federationRepository.findKbShares(stationId)) {
            Integer sharedFolderId = share.folderId();
            Integer sharedFileId = share.fileId();
            boolean moved = (sharedFolderId != null && folderIds.contains(sharedFolderId))
                    || (sharedFileId != null && fileIds.contains(sharedFileId));
            if (!moved) continue;
            if (share.shareScope() != ShareScope.SPECIFIC) return true;
            if (!reachable.covers(
                    federationRepository.findKbShareTargets(share.id()),
                    federationRepository.findKbShareGroupIds(share.id()))) return true;
        }
        return false;
    }

    /**
     * How far outside this station an entry would be read once it sat in a target folder.
     *
     * <p>Its own share decides where it has one, because sharing an entry shows something about that
     * entry. Where it has none, the nearest shared folder above the target decides, which is what
     * sharing a folder means.
     *
     * @param stationId      the station the entry belongs to
     * @param folderId       the folder being moved, or {@code null} when moving a file
     * @param fileId         the file being moved, or {@code null} when moving a folder
     * @param targetFolderId the folder it would go into, or {@code null} for the tree root
     * @return whether every partner, only named stations, or nobody outside would read it
     */
    public PartnerReach reachUnder(
            int stationId, @Nullable Integer folderId, @Nullable Integer fileId, @Nullable Integer targetFolderId) {
        var shares = federationRepository.findKbShares(stationId);
        for (var share : shares) {
            boolean own = fileId != null
                    ? Objects.equals(share.fileId(), fileId)
                    : Objects.equals(share.folderId(), folderId);
            if (own) return scopeReach(share.shareScope());
        }
        for (Integer id = targetFolderId; id != null; ) {
            for (var share : shares) {
                if (Objects.equals(share.folderId(), id)) return scopeReach(share.shareScope());
            }
            var folder = knowledgeBaseService.findFolder(id).orElse(null);
            if (folder == null) break;
            id = folder.parentId();
        }
        return PartnerReach.NOBODY;
    }

    private static PartnerReach scopeReach(ShareScope scope) {
        return scope == ShareScope.SPECIFIC ? PartnerReach.NAMED_STATIONS : PartnerReach.EVERY_PARTNER;
    }

    /**
     * How far an entry is read outside the station that owns it.
     */
    public enum PartnerReach {
        /** Nobody outside the station reads it. */
        NOBODY,
        /** Every partner station reads it. */
        EVERY_PARTNER,
        /** The stations it names read it, and no others. */
        NAMED_STATIONS
    }

    /**
     * The stations and federation groups the nearest shared folder above reaches, or {@code null} when nothing
     * above narrows anything: either no folder above is shared, or one is shared with everybody.
     */
    private @Nullable Aim inheritedAim(int stationId, @Nullable Integer folderId) {
        var shares = federationRepository.findKbShares(stationId);
        for (Integer id = folderId; id != null; ) {
            for (var share : shares) {
                if (!Objects.equals(share.folderId(), id)) continue;
                if (share.shareScope() != ShareScope.SPECIFIC) return null;
                var groups = federationRepository.findKbShareGroupIds(share.id());
                return new Aim(
                        Set.copyOf(federationRepository.findKbShareTargets(share.id())),
                        Set.copyOf(groups),
                        Set.copyOf(ShareReachSql.findHeldPartnerIds(stationId, groups)));
            }
            var folder = knowledgeBaseService.findFolder(id).orElse(null);
            if (folder == null) return null;
            id = folder.parentId();
        }
        return null;
    }

    /**
     * What a folder aimed at some reaches, which an entry inside it may narrow but not widen.
     *
     * <p>The narrowing is checked when an entry's share is saved or the entry is moved. A partner that leaves
     * one of the folder's groups later keeps reaching a nested entry aimed at it directly, until somebody saves
     * that entry's share again.
     *
     * @param partners     the partners the folder targets
     * @param groups       the local ids of the federation groups the folder targets
     * @param heldByGroups the station's partners those groups hold now
     */
    private record Aim(Set<Integer> partners, Set<Integer> groups, Set<Integer> heldByGroups) {
        boolean covers(Collection<Integer> partnerIds, Collection<Integer> groupIds) {
            return groups.containsAll(groupIds)
                    && partnerIds.stream().allMatch(id -> partners.contains(id) || heldByGroups.contains(id));
        }
    }

    /**
     * Which stations each entry of one station's wiki is for.
     *
     * @param stationId the station whose shares these are
     * @return one entry per share, with the stations it names
     */
    public List<EntryAudience> findAudiences(int stationId) {
        return federationRepository.findKbShares(stationId).stream()
                .map(share -> new EntryAudience(
                        share.id(),
                        share.fileId(),
                        share.folderId(),
                        share.shareScope(),
                        federationRepository.findKbShareTargets(share.id()),
                        federationRepository.findKbShareGroupUids(share.id())))
                .toList();
    }

    /**
     * Sets which stations one entry is for, replacing whatever it set before.
     *
     * <p>The old share goes only once the new one exists. A refusal in between, which the folder rule can
     * raise, would otherwise leave the entry shared with nobody: not what anybody asked for, and invisible
     * until somebody at a station notices an article has gone.
     *
     * @param stationId  the station sharing
     * @param fileId     the article, or {@code null} when it is a folder
     * @param folderId   the folder, or {@code null} when it is an article
     * @param scope      everybody, or the stations named
     * @param partnerIds the stations named, as the partnerships that address them
     */
    public void setAudience(
            int stationId,
            @Nullable Integer fileId,
            @Nullable Integer folderId,
            ShareScope scope,
            List<Integer> partnerIds) {
        setAudience(stationId, fileId, folderId, true, scope, partnerIds);
    }

    /**
     * Sets who one entry is for, replacing whatever it set before, including setting nobody.
     *
     * <p>Not being shared at all is a state of its own and the one most entries of a station are in. It is
     * not the same as being shared with an empty list of stations, and a screen that could only choose
     * between everybody and a chosen few would quietly share everything it saved.
     *
     * @param shared whether the entry leaves this station at all
     */
    public void setAudience(
            int stationId,
            @Nullable Integer fileId,
            @Nullable Integer folderId,
            boolean shared,
            ShareScope scope,
            List<Integer> partnerIds) {
        setAudience(stationId, fileId, folderId, shared, scope, partnerIds, null);
    }

    /**
     * Sets who one entry is for, with federation groups among the stations named.
     *
     * @param groupUids the federation groups named, each one the station is a member of
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the station is no member of a group named
     */
    public void setAudience(
            int stationId,
            @Nullable Integer fileId,
            @Nullable Integer folderId,
            boolean shared,
            ShareScope scope,
            List<Integer> partnerIds,
            @Nullable Collection<UUID> groupUids) {
        if ((fileId == null) == (folderId == null)) {
            throw KnowledgeBaseRefusal.KB_AUDIENCE_NEEDS_ONE_ENTRY.raise();
        }
        var existing = federationRepository.findKbShares(stationId).stream()
                .filter(share -> fileId != null
                        ? Objects.equals(share.fileId(), fileId)
                        : Objects.equals(share.folderId(), folderId))
                .toList();
        var stored = existing.stream()
                .flatMap(share -> federationRepository.findKbShareGroupUids(share.id()).stream())
                .toList();
        var groupIds =
                scope == ShareScope.SPECIFIC ? groupTargets.resolve(stationId, groupUids, stored) : List.<Integer>of();

        if (shared) shareEntry(stationId, fileId, folderId, scope, partnerIds, groupIds);
        for (var share : existing) {
            federationRepository.deleteKbShare(share.id(), stationId);
        }
        log.info(
                "Station {} shares knowledge {} {} with {}, dropping {} earlier share(s)",
                stationId,
                fileId != null ? "file" : "folder",
                fileId != null ? fileId : folderId,
                shared ? scope + " (" + partnerIds.size() + " partner(s), " + groupIds.size() + " group(s))" : "nobody",
                existing.size());
    }

    /**
     * The entries this station shares with named stations rather than with every partner.
     *
     * <p>An entry shared with everybody reaches past this station but shows nothing about who: it is
     * simply out there, which is not the same thing as being aimed. Only an aimed one is marked.
     *
     * @param stationId the station whose shares these are
     * @param folders   whether to answer about folders rather than articles
     */
    public Set<Integer> narrowlyShared(int stationId, boolean folders) {
        return sharedIds(stationId, folders, true);
    }

    /**
     * The entries this station shares with every one of its partners.
     *
     * <p>Distinct from sharing with a chosen few, and distinct again from keeping something to this
     * station. Without it the two ends of that look the same on a tile: an entry the whole federation
     * reads carried no mark at all, exactly like one nobody outside can see.
     *
     * @param stationId the station whose shares these are
     * @param folders   whether to answer about folders rather than articles
     */
    public Set<Integer> broadlyShared(int stationId, boolean folders) {
        return sharedIds(stationId, folders, false);
    }

    private Set<Integer> sharedIds(int stationId, boolean folders, boolean aimed) {
        return federationRepository.findKbShares(stationId).stream()
                .filter(share -> (share.shareScope() == ShareScope.SPECIFIC) == aimed)
                .map(share -> folders ? share.folderId() : share.fileId())
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    /**
     * One share of a wiki entry, with the stations and federation groups it targets.
     *
     * @param groupUids the federation groups named
     */
    public record EntryAudience(
            int id,
            @Nullable Integer fileId,
            @Nullable Integer folderId,
            ShareScope scope,
            List<Integer> partnerIds,
            List<UUID> groupUids) {}

    /**
     * The shares of one station that reach one reader.
     *
     * <p>A share for everybody reaches every partner. A share aimed at stations reaches the ones it targets and
     * the ones a targeted federation group holds, which is how an association marks an entry as for some of its
     * stations and not the rest.
     *
     * @param servingStationId  the station whose shares these are
     * @param readingPartnerId  the partnership the reader arrives on
     */
    private List<Reached<FederationShare>> sharesReaching(int servingStationId, int readingPartnerId) {
        return federationRepository.findKbSharesReaching(servingStationId, readingPartnerId);
    }

    /**
     * The top of what one station shares: its shared folders, and the articles shared in their own right.
     *
     * <p>Keyed by the serving station rather than by a partnership, because a partnership row means the
     * opposite thing on each side of it: serving a partner, {@code stationId} is this station, and reading
     * a partner it is the one doing the reading.
     *
     * <p>Only the outermost shared folders stand here, since a nested one is reached by opening its parent,
     * and an article inside a shared folder is left out so it does not show twice.
     */
    private RemoteKbBrowse servedLevel(int servingStationId, int readingPartnerId) {
        var reach = Via.of(sharesReaching(servingStationId, readingPartnerId));
        var sharedFolders = reach.folders().keySet();

        var folders = reach.folders().keySet().stream()
                .flatMap(id -> knowledgeBaseService.findFolder(id).stream())
                .filter(folder -> folder.stationId() == servingStationId)
                .filter(folder -> !isInsideAnyOf(folder.parentId(), sharedFolders))
                .map(folder -> summary(folder, reach.folders().get(folder.id())))
                .toList();

        var files = reach.files().keySet().stream()
                .flatMap(id -> knowledgeBaseService.findFile(id).stream())
                .filter(file -> file.stationId() == servingStationId)
                .filter(file -> !isInsideAnyOf(file.folderId(), sharedFolders))
                .map(file -> summary(file, reach.files().get(file.id())))
                .toList();

        return new RemoteKbBrowse(folders, files, List.of());
    }

    /**
     * The folders and articles shares reaching one reader name, each with the federation groups it reaches
     * the reader through.
     *
     * @param folders the group uids per shared folder
     * @param files   the group uids per article shared in its own right
     */
    private record Via(Map<Integer, List<UUID>> folders, Map<Integer, List<UUID>> files) {
        static Via of(List<Reached<FederationShare>> shares) {
            var folders = new LinkedHashMap<Integer, List<UUID>>();
            var files = new LinkedHashMap<Integer, List<UUID>>();
            for (var reached : shares) {
                Integer folderId = reached.share().folderId();
                Integer fileId = reached.share().fileId();
                if (folderId != null) folders.merge(folderId, reached.viaGroups(), Via::union);
                if (fileId != null) files.merge(fileId, reached.viaGroups(), Via::union);
            }
            return new Via(folders, files);
        }

        private static List<UUID> union(List<UUID> first, List<UUID> second) {
            return Stream.concat(first.stream(), second.stream())
                    .distinct()
                    .sorted()
                    .toList();
        }

        /** The groups the nearest shared folder at or above one folder reaches the reader through. */
        List<UUID> inherited(KnowledgeBaseService knowledge, @Nullable Integer folderId) {
            for (Integer id = folderId; id != null; ) {
                var via = folders.get(id);
                if (via != null) return via;
                var folder = knowledge.findFolder(id).orElse(null);
                if (folder == null) return List.of();
                id = folder.parentId();
            }
            return List.of();
        }
    }

    /**
     * What is inside one shared folder, for a partner that may open it.
     *
     * @param partner  the requesting partner
     * @param folderId the folder being opened
     * @return its subfolders and its articles
     */
    public RemoteKbBrowse folderForPartner(FederationPartner partner, int folderId) {
        return folderLevel(partner.stationId(), folderId, partner.id());
    }

    /** What is inside one shared folder of a serving station, refused unless a share reaching the reader covers it. */
    private RemoteKbBrowse folderLevel(int servingStationId, int folderId, int readingPartnerId) {
        var folder = knowledgeBaseService
                .findFolder(folderId)
                .orElseThrow(KnowledgeBaseRefusal.REMOTE_KB_FOLDER_NOT_SHARED::raise);
        var reach = Via.of(sharesReaching(servingStationId, readingPartnerId));
        if (folder.stationId() != servingStationId
                || !isInsideAnyOf(folderId, reach.folders().keySet())) {
            throw KnowledgeBaseRefusal.REMOTE_KB_FOLDER_NOT_SHARED.raise();
        }
        var inherited = reach.inherited(knowledgeBaseService, folderId);
        return new RemoteKbBrowse(
                knowledgeBaseService.findFolders(servingStationId, folderId).stream()
                        .map(child -> summary(child, reach.folders().getOrDefault(child.id(), inherited)))
                        .toList(),
                knowledgeBaseService.findFiles(servingStationId, folderId).stream()
                        .map(file -> summary(file, reach.files().getOrDefault(file.id(), inherited)))
                        .toList(),
                trailTo(folder, reach));
    }

    /**
     * The way back out of a shared folder: the outermost folder the reader was given, down to the one they
     * are standing in.
     *
     * <p>It stops at the outermost share rather than at the owning station's root. What lies above that is
     * not shared, and naming it in a trail would reveal more about the other station's wiki than it agreed to.
     */
    private List<RemoteKbFolderSummary> trailTo(KbFolder folder, Via reach) {
        var trail = new ArrayList<RemoteKbFolderSummary>();
        for (KbFolder step = folder; step != null; ) {
            trail.addFirst(summary(step, reach.inherited(knowledgeBaseService, step.id())));
            Integer parentId = step.parentId();
            if (parentId == null || !isInsideAnyOf(parentId, reach.folders().keySet())) break;
            step = knowledgeBaseService.findFolder(parentId).orElse(null);
        }
        return trail;
    }

    /** Whether a folder, or anything above it, is one of the given folders. */
    private boolean isInsideAnyOf(@Nullable Integer folderId, Set<Integer> folders) {
        if (folders.isEmpty()) return false;
        for (Integer id = folderId; id != null; ) {
            if (folders.contains(id)) return true;
            var folder = knowledgeBaseService.findFolder(id).orElse(null);
            if (folder == null) return false;
            id = folder.parentId();
        }
        return false;
    }

    private RemoteKbFolderSummary summary(KbFolder folder, List<UUID> viaGroups) {
        return new RemoteKbFolderSummary(
                folder.id(),
                folder.name(),
                folder.description() != null ? folder.description() : "",
                travellingUserTypes(folder.id(), null),
                viaGroups);
    }

    private RemoteKbFileSummary summary(KbFile file, List<UUID> viaGroups) {
        return new RemoteKbFileSummary(
                file.id(),
                file.name(),
                file.description() != null ? file.description() : "",
                file.fileType().name(),
                file.updatedAt().toString(),
                travellingUserTypes(null, file.id()),
                viaGroups);
    }

    /**
     * The user types an entry is restricted to, which travel with it to the station reading it.
     *
     * <p>The station serving an entry never learns who is reading it: it is handed a partnership, which is
     * a station, and the person behind the request does not cross the boundary. So the audience goes over
     * and the receiving station, where the reader is known, drops what does not match.
     *
     * <p>Only user types travel. A member group and a user tag are one station's own rows with no
     * counterpart at the next, so the receiving station could not apply them.
     *
     * <p>A restriction inherits downwards, as it does at home: a reader has to match the entry and every
     * folder above it, so the types that travel are those every restricting level names. Levels that name
     * none leave the set as it is. When no type is left that every level names, {@link #NOBODY} travels,
     * which no reader's type matches.
     *
     * @return the user types named, or empty when no level names any and the entry is therefore for
     *         everybody
     */
    private List<String> travellingUserTypes(@Nullable Integer folderId, @Nullable Integer fileId) {
        Set<String> allowed = narrowed(null, ownUserTypes(folderId, fileId));
        Integer level = fileId != null
                ? knowledgeBaseService.findFile(fileId).map(KbFile::folderId).orElse(null)
                : knowledgeBaseService
                        .findFolder(folderId)
                        .map(KbFolder::parentId)
                        .orElse(null);
        for (int depth = 0; level != null && depth < MAX_FOLDER_DEPTH; depth++) {
            allowed = narrowed(allowed, ownUserTypes(level, null));
            level = knowledgeBaseService
                    .findFolder(level)
                    .map(KbFolder::parentId)
                    .orElse(null);
        }
        if (allowed == null) return List.of();
        if (allowed.isEmpty()) return List.of(NOBODY);
        return allowed.stream().sorted().toList();
    }

    private Set<String> ownUserTypes(@Nullable Integer folderId, @Nullable Integer fileId) {
        return accessService.findRestrictions(folderId, fileId).stream()
                .map(KbAccessGrant::userType)
                .filter(Objects::nonNull)
                .map(Enum::name)
                .collect(Collectors.toSet());
    }

    /**
     * The types a reader may have after one more level: a level naming none changes nothing, one naming
     * some keeps only those of them that every level before named as well.
     *
     * @param allowed the types so far, or {@code null} while no level restricted
     */
    private static @Nullable Set<String> narrowed(@Nullable Set<String> allowed, Set<String> level) {
        if (level.isEmpty()) return allowed;
        if (allowed == null) return new HashSet<>(level);
        var kept = new HashSet<>(allowed);
        kept.retainAll(level);
        return kept;
    }

    /**
     * Searches the files this station shares with a requesting partner. Matches on files that are
     * not shared with that partner are dropped.
     *
     * @param partner the verified requesting partner
     * @param query   the search terms
     * @return the matching shared files
     */
    public List<RemoteKbSearchResultItem> searchForPartner(FederationPartner partner, String query) {
        if (query == null || query.isBlank()) return List.of();
        var reach = Via.of(sharesReaching(partner.stationId(), partner.id()));
        var results = sharedHits(reach, searchService.searchWithSnippets(partner.stationId(), query));
        return results.stream()
                .map(result -> new RemoteKbSearchResultItem(
                        result.file().id(),
                        result.file().name(),
                        result.file().description() != null ? result.file().description() : "",
                        result.snippet() != null ? result.snippet() : "",
                        travellingUserTypes(null, result.file().id()),
                        reach.files()
                                .getOrDefault(
                                        result.file().id(),
                                        reach.inherited(
                                                knowledgeBaseService,
                                                result.file().folderId()))))
                .toList();
    }

    /**
     * Keeps the search hits one station actually shares with one reader.
     *
     * <p>The same rule the single-file guard applies, only for a whole result set at once: an
     * article counts as shared when it is shared in its own right or sits anywhere below a shared
     * folder, and a share aimed at named stations reaches only those. The shares and the ancestry
     * of every hit are read once for the batch, so a search stays a fixed number of queries however
     * many articles match.
     *
     * @param reach            the folders and articles the shares reaching the reader target
     * @param hits             the unfiltered matches
     * @return the matches the reader may see
     */
    private List<KbSearchResult> sharedHits(Via reach, List<KbSearchResult> hits) {
        if (hits.isEmpty()) return List.of();
        var sharedFiles = reach.files().keySet();
        var sharedFolders = reach.folders().keySet();
        var ancestries = knowledgeBaseService.findFolderAncestries(hits.stream()
                .map(hit -> hit.file().folderId())
                .filter(Objects::nonNull)
                .distinct()
                .toList());
        return hits.stream()
                .filter(hit -> sharedFiles.contains(hit.file().id())
                        || ancestries.getOrDefault(hit.file().folderId(), Set.<Integer>of()).stream()
                                .anyMatch(sharedFolders::contains))
                .limit(KbSearchService.RESULT_LIMIT)
                .toList();
    }

    /**
     * Loads a file for a requesting partner, refusing everything the station has not shared.
     *
     * <p>Belonging to the station the partner is paired with is not the same as being shared with
     * it: file ids are sequential, so a check on ownership alone hands a partner the whole
     * knowledge base by counting. A file counts as shared when it is shared itself or sits in a
     * shared folder, which is what the same-instance browse treats as shared too.
     */
    public KbFile fileForPartner(FederationPartner partner, int fileId) {
        var file = knowledgeBaseService
                .findFile(fileId)
                .orElseThrow(KnowledgeBaseRefusal.REMOTE_KB_FILE_NOT_SHARED::raise);
        if (file.stationId() != partner.stationId() || !isSharedWithPartner(partner, file)) {
            throw KnowledgeBaseRefusal.REMOTE_KB_FILE_NOT_SHARED.raise();
        }
        return file;
    }

    /**
     * Whether the station shares the given file with the requesting partner, directly or through
     * the folder it sits in.
     */
    public boolean isSharedWithPartner(FederationPartner partner, KbFile file) {
        for (var reached : sharesReaching(partner.stationId(), partner.id())) {
            if (Integer.valueOf(file.id()).equals(reached.share().fileId())) return true;
        }
        return isFolderSharedWithPartner(partner, file.folderId());
    }

    /**
     * Whether a folder is shared with this partner, itself or through a folder above it.
     *
     * <p>Sharing a folder shares what is under it, to the bottom. The check used to match a direct parent
     * only, so an article one level deeper was refused, which is not what sharing a folder means to
     * anybody and disagrees with public visibility, which walks the whole ancestry.
     *
     * @param partner  the requesting partner
     * @param folderId the folder to ask about, or {@code null} for the root, which is never shared
     */
    public boolean isFolderSharedWithPartner(FederationPartner partner, @Nullable Integer folderId) {
        return isFolderShared(partner.stationId(), folderId, partner.id());
    }

    private boolean isFolderShared(int servingStationId, @Nullable Integer folderId, int readingPartnerId) {
        return isInsideAnyOf(
                folderId,
                Via.of(sharesReaching(servingStationId, readingPartnerId))
                        .folders()
                        .keySet());
    }

    /**
     * Loads a file's text content for a requesting partner, refusing files that belong to another
     * station.
     */
    public String fileContentForPartner(FederationPartner partner, int fileId) {
        var file = fileForPartner(partner, fileId);
        return contentService.getMarkdownContent(file.id()).orElse("");
    }

    /**
     * Maps a knowledge-base comment to its API response, resolving the author's display name for
     * local and federated authors alike.
     */
    private CommentResponse toCommentResponse(Comment comment) {
        return CommentResponseMapper.fromKb(memberNameResolver, comment);
    }

    /**
     * Lists the comments on a knowledge-base file held by this instance, with author names
     * resolved for local and federated authors alike.
     */
    public List<CommentResponse> listComments(int fileId) {
        return commentService.list(CommentEntityType.KB, fileId, CommentFilter.ALL).stream()
                .map(this::toCommentResponse)
                .toList();
    }

    /**
     * Lists the comments on a partner's knowledge-base file.
     */
    public List<CommentResponse> listFederatedComments(int stationId, UUID partnerStationUid, int fileId) {
        var partner = resolvePartner(stationId, partnerStationUid);
        return transport.getList(partner, RemoteKnowledgeBaseRoutes.LIST_COMMENTS.at(fileId), CommentResponse.class);
    }

    /**
     * Creates a comment on a partner's knowledge-base file on behalf of a local member.
     */
    public CommentResponse createFederatedComment(
            int stationId,
            UUID partnerStationUid,
            int fileId,
            UUID memberUid,
            String displayName,
            @Nullable Integer parentId,
            String content) {
        var partner = resolvePartner(stationId, partnerStationUid);
        var created = transport.send(
                partner,
                RemoteKnowledgeBaseRoutes.CREATE_COMMENT.at(fileId),
                new RemoteKbCommentRequest(memberUid, displayName, parentId, content),
                CommentResponse.class);
        log.info("Station {} commented on knowledge file {} at partner {}", stationId, fileId, partner.id());
        return created;
    }

    /**
     * Updates a comment a local member wrote on a partner's knowledge-base file.
     */
    public CommentResponse updateFederatedComment(
            int stationId, UUID partnerStationUid, int commentId, UUID memberUid, String content) {
        var partner = resolvePartner(stationId, partnerStationUid);
        var updated = transport.send(
                partner,
                RemoteKnowledgeBaseRoutes.UPDATE_COMMENT.at(commentId),
                new RemoteKbCommentUpdateRequest(memberUid, content),
                CommentResponse.class);
        log.info("Station {} edited its comment {} at partner {}", stationId, commentId, partner.id());
        return updated;
    }

    /**
     * Deletes a comment a local member wrote on a partner's knowledge-base file.
     */
    public void deleteFederatedComment(int stationId, UUID partnerStationUid, int commentId, UUID memberUid) {
        var partner = resolvePartner(stationId, partnerStationUid);
        try {
            transport.deliver(
                    partner,
                    RemoteKnowledgeBaseRoutes.DELETE_COMMENT.at(commentId),
                    new RemoteKbCommentDeleteRequest(memberUid));
        } catch (RefusalResponse e) {
            if (e.refusal() == FederationRefusal.FEDERATION_PARTNER_DID_NOT_ANSWER) {
                throw KnowledgeBaseRefusal.PARTNER_KB_COMMENT_NOT_DELETED.raise();
            }
            throw e;
        }
        log.info("Station {} deleted its comment {} at partner {}", stationId, commentId, partner.id());
    }

    /**
     * Stores a comment a federated member wrote on one of this station's files and caches their
     * display name for later renders. A comment from a partner notifies nobody here, which the file's
     * comment target decides.
     */
    public Comment createRemoteComment(
            int fileId,
            int partnerId,
            UUID remoteMemberUid,
            String displayName,
            @Nullable Integer parentId,
            String content) {
        var target = commentService
                .target(CommentEntityType.KB, fileId)
                .orElseThrow(GeneralRefusal.NOT_HERE_OR_NOT_YOURS::raise);
        var partnerStationUid = federationRepository
                .findPartnerById(partnerId)
                .map(FederationPartner::partnerStationId)
                .orElse(null);
        var author = partnerStationUid != null ? new MemberIdentity(partnerStationUid, remoteMemberUid) : null;
        var comment = commentService.createOn(
                target,
                new CommentWriter(author, displayName, CommentOrigin.PARTNER),
                new NewComment(parentId, null, content));
        eventFederationRepository.cacheName(partnerId, remoteMemberUid, displayName);
        log.info("KB remote comment {} created on file {} from partner {}", comment.id(), fileId, partnerId);
        return comment;
    }

    /**
     * Updates a comment a federated member wrote on one of this station's files, after verifying
     * they are its author. An edit from a partner notifies nobody here, as its comment did not either.
     */
    public Comment updateRemoteComment(FederationPartner partner, int commentId, UUID remoteMemberUid, String content) {
        var comment = requireRemoteCommentAuthor(
                partner, commentId, remoteMemberUid, KnowledgeBaseRefusal.REMOTE_KB_COMMENT_NOT_YOURS_TO_EDIT);
        var updated = commentService
                .update(comment, new CommentWriter(comment.author(), "", CommentOrigin.PARTNER), content)
                .orElseThrow(KnowledgeBaseRefusal.KB_COMMENT_NOT_HERE_AFTER_CHANGE::raise);
        log.info("KB remote comment {} edited from partner {}", commentId, partner.id());
        return updated;
    }

    /**
     * Loads a comment and verifies it was written by the given federated member, answering
     * {@code 404} when it is absent and {@code 403} on an author mismatch.
     *
     * @param notYours what refuses a member who did not write it, which names the change they tried
     */
    public Comment requireRemoteCommentAuthor(
            FederationPartner partner, int commentId, UUID remoteMemberUid, Refusal notYours) {
        var comment = requireComment(commentId);
        var expectedAuthor = new MemberIdentity(partner.partnerStationId(), remoteMemberUid);
        var author = comment.author();
        if (author == null || !author.sameMember(expectedAuthor)) {
            throw notYours.raise();
        }
        return comment;
    }

    /**
     * What one partner offers at the top of its shared wiki.
     *
     * <p>A shared folder arrives as a folder, and what is in it stays in it: the reader opens it the way
     * they open any other. An article whose folder is already shared is therefore not offered loose as
     * well, or it would stand twice, once at the top and once where it belongs.
     */
    private SharedKbLevel browsePartner(FederationPartner partner) {
        int sourceStationId = partnerStationId(partner);
        var served = transport.get(partner, RemoteKnowledgeBaseRoutes.BROWSE_KB.at(), RemoteKbBrowse.class);
        var accepted = ReceivedGroups.of(partner.id());
        var files = new ArrayList<SharedKbItem>();
        for (var remoteFile : served.files()) {
            var summary = new KbFileSummary(
                    remoteFile.id(),
                    sourceStationId,
                    null,
                    remoteFile.name(),
                    remoteFile.description(),
                    KbFileType.valueOf(remoteFile.fileType() != null ? remoteFile.fileType() : "MARKDOWN"),
                    updatedAt(remoteFile.updatedAt()),
                    false);
            files.add(new SharedKbItem(
                    summary,
                    sourceStationId,
                    partner.id(),
                    remoteFile.userTypes(),
                    accepted.keep(remoteFile.viaGroups())));
            federationRepository.upsertMetadataCache(
                    partner.id(), ContentType.KB, remoteFile.id(), remoteFile.name(), remoteFile.description());
        }
        var folders = served.folders().stream()
                .map(folder -> new SharedKbFolder(
                        folder.id(),
                        folder.name(),
                        folder.description(),
                        sourceStationId,
                        partner.id(),
                        folder.userTypes(),
                        accepted.keep(folder.viaGroups())))
                .toList();
        return new SharedKbLevel(folders, files);
    }

    private static Instant updatedAt(String servedAs) {
        try {
            return servedAs == null ? Instant.now() : Instant.parse(servedAs);
        } catch (DateTimeParseException e) {
            return Instant.now();
        }
    }

    /**
     * Runs a search at one partner, which answers only with what it shares with this station.
     */
    private List<FederatedSearchResult> searchPartner(
            FederationPartner partner, String query, @Nullable StationUserType readerUserType) {
        int remoteStationId = partnerStationId(partner);
        String stationName = FederationDisplayNames.partnerName(stationRepository, partner, "?");
        String stationUid = partner.partnerStationId().toString();
        var results = transport.getList(
                partner, RemoteKnowledgeBaseRoutes.SEARCH_KB.at().query("q", query), RemoteKbSearchResultItem.class);
        var accepted = ReceivedGroups.of(partner.id());
        return results.stream()
                .filter(Objects::nonNull)
                .filter(result -> mayRead(result.userTypes(), readerUserType))
                .map(result -> new FederatedSearchResult(
                        new KbFileSummary(
                                result.id(),
                                remoteStationId,
                                null,
                                result.name(),
                                result.description(),
                                KbFileType.MARKDOWN,
                                Instant.now(),
                                false),
                        result.snippet(),
                        stationName,
                        stationUid,
                        accepted.keep(result.viaGroups())))
                .toList();
    }

    private List<FederationPartner> sharedKbPartners(int stationId) {
        return federationService.findPartners(stationId).stream()
                .filter(partner -> partner.status() == FederationPartner.FederationStatus.ACTIVE)
                .filter(partner -> federationService.hasCapability(partner, CapabilityType.KB_SHARE, Direction.IMPORT))
                .toList();
    }

    /**
     * Resolves the partnership a station has with the given remote station. Answers {@code 404} for
     * an unknown pairing, which is what the comment endpoints report to their callers.
     */
    private FederationPartner resolvePartner(int stationId, UUID partnerStationUid) {
        return federationRepository
                .findPartnerByStationAndRemoteUid(stationId, partnerStationUid)
                .orElseThrow(KnowledgeBaseRefusal.KB_COMMENT_PARTNER_NOT_HERE::raise);
    }

    private Comment requireComment(int commentId) {
        return commentService
                .findById(CommentEntityType.KB, commentId)
                .orElseThrow(KnowledgeBaseRefusal.REMOTE_KB_COMMENT_NOT_HERE::raise);
    }

    private int partnerStationId(FederationPartner partner) {
        return stationRepository
                .findHereByUid(partner.partnerStationId())
                .map(Station::id)
                .orElse(0);
    }

    /**
     * A file shared by a partner, carrying the station that owns it and the partnership it came
     * through.
     */
    public record SharedKbItem(
            KbFileSummary file, int sourceStationId, int partnerId, List<String> userTypes, List<UUID> viaGroups) {}

    /**
     * A search match from a partner, carrying the name and UUID of the serving station.
     */
    public record FederatedSearchResult(
            KbFileSummary file, String snippet, String stationName, String stationUid, List<UUID> viaGroups) {}

    /**
     * A shared file as rendered for the federated browse response. The station UUID addresses the
     * serving station on the federated read routes and is null when the partnership behind the file
     * can no longer be resolved.
     */
    public record FederatedKbItem(
            int remoteId,
            String title,
            String description,
            String stationName,
            @Nullable String stationUid,
            int partnerId,
            List<String> userTypes,
            List<UUID> viaGroups) {}

    /**
     * A folder a partner shares, as offered to the station reading it. The station UUID is null when
     * the partnership behind the folder can no longer be resolved.
     */
    public record FederatedKbFolder(
            int remoteId,
            String title,
            String description,
            String stationName,
            @Nullable String stationUid,
            int partnerId,
            List<String> userTypes,
            List<UUID> viaGroups) {}

    /**
     * One level of what the partners share: their folders and the articles standing beside them.
     */
    public record FederatedKbBrowse(
            List<FederatedKbFolder> folders, List<FederatedKbItem> files, List<FederatedKbFolder> trail) {}

    /**
     * A folder a partner shares, as gathered before the partner's name is resolved.
     */
    public record SharedKbFolder(
            int id,
            String name,
            String description,
            int sourceStationId,
            int partnerId,
            List<String> userTypes,
            List<UUID> viaGroups) {}

    /**
     * One level of a partner's shared wiki, as gathered.
     */
    public record SharedKbLevel(List<SharedKbFolder> folders, List<SharedKbItem> files) {}

    /**
     * A shared file as served to a requesting partner.
     */
    public record RemoteKbFileSummary(
            int id,
            String name,
            String description,
            String fileType,
            String updatedAt,
            List<String> userTypes,
            @Nullable List<UUID> viaGroups) {}

    /**
     * A shared folder as served to a requesting partner.
     */
    public record RemoteKbFolderSummary(
            int id,
            String name,
            String description,
            List<String> userTypes,
            @Nullable List<UUID> viaGroups) {}

    /**
     * One level of a partner's shared wiki: the folders it offers and the articles standing beside them.
     */
    public record RemoteKbBrowse(
            List<RemoteKbFolderSummary> folders, List<RemoteKbFileSummary> files, List<RemoteKbFolderSummary> trail) {}

    /**
     * A search match as served to a requesting partner.
     *
     * @param userTypes the user types the file and the folders above it are restricted to, for the reading
     *                  station to apply; {@code null} from a partner on a version that did not send them
     */
    public record RemoteKbSearchResultItem(
            int id,
            String name,
            String description,
            String snippet,
            @Nullable List<String> userTypes,
            @Nullable List<UUID> viaGroups) {}
}
