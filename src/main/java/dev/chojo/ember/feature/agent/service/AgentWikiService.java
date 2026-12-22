/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.KnowledgeBaseRefusal;
import dev.chojo.ember.feature.agent.entity.WikiDocument;
import dev.chojo.ember.feature.agent.entity.WikiDocumentRef;
import dev.chojo.ember.feature.agent.entity.WikiHit;
import dev.chojo.ember.feature.agent.entity.WikiListing;
import dev.chojo.ember.feature.knowledgebase.entity.KbAccessLevel;
import dev.chojo.ember.feature.knowledgebase.entity.KbFile;
import dev.chojo.ember.feature.knowledgebase.service.KbAccessService;
import dev.chojo.ember.feature.knowledgebase.service.KbAccessService.MemberAccess;
import dev.chojo.ember.feature.knowledgebase.service.KbBrowseService;
import dev.chojo.ember.feature.knowledgebase.service.KbContentService;
import dev.chojo.ember.feature.knowledgebase.service.KbGuards;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseFederationService;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseFederationService.FederatedKbBrowse;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * The wiki as the agent reads it: what the member who started a run may see of the station's own documents and of
 * what partners share with the station, with the same checks the wiki routes make.
 *
 * <p>Member mentions in every text handed out are written as initials. A document that is not there and one the
 * member may not open are refused alike, so the agent cannot count documents it does not see.
 */
@Singleton
public class AgentWikiService {
    private final KnowledgeBaseService wiki;
    private final KbAccessService access;
    private final KbBrowseService browse;
    private final KbContentService content;
    private final KnowledgeBaseFederationService partners;

    @Inject
    public AgentWikiService(
            KnowledgeBaseService wiki,
            KbAccessService access,
            KbBrowseService browse,
            KbContentService content,
            KnowledgeBaseFederationService partners) {
        this.wiki = wiki;
        this.access = access;
        this.browse = browse;
        this.content = content;
        this.partners = partners;
    }

    /**
     * Searches the station's own documents and those partners share.
     *
     * @param limit how many hits at most, the station's own first
     */
    public List<WikiHit> search(StationSession session, String query, int limit) {
        if (query.isBlank() || limit <= 0) return List.of();
        var own = browse.readableHits(session.stationId(), query, KbGuards.accessOf(session, access), limit).stream()
                .map(hit -> new WikiHit(
                        WikiDocumentRef.own(hit.file().id()),
                        hit.file().name(),
                        hit.folderPath(),
                        hit.file().fileType().name(),
                        null,
                        plainSnippet(hit.snippet())));
        var shared = partners.searchFederatedKb(session.stationId(), query, session.userType()).stream()
                .flatMap(hit -> partnerUid(hit.stationUid()).stream()
                        .map(uid -> new WikiHit(
                                WikiDocumentRef.shared(uid, hit.file().id()),
                                hit.file().name(),
                                "",
                                "",
                                hit.stationName(),
                                plainSnippet(hit.snippet()))));
        return Stream.concat(own, shared).limit(limit).toList();
    }

    /**
     * One level of the wiki: the station's own top level with the partners' shared top level beside it, a folder of
     * the station's own, or a folder a partner shares.
     *
     * @param partner  the partner whose shared folder to open, or {@code null} for the station's own
     * @param folderId the folder to open, or {@code null} for the top level
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link KnowledgeBaseRefusal#KB_ENTRY_NOT_YOURS_TO_OPEN}
     *                                                     for a folder that is not there or the member may not open
     */
    public WikiListing list(StationSession session, @Nullable UUID partner, @Nullable Integer folderId) {
        if (partner != null) {
            if (folderId == null) return partnerTop(session, partner);
            return sharedListing(
                    partners.browseFederatedKbFolder(session.stationId(), partner, folderId, session.userType()));
        }
        var memberAccess = KbGuards.accessOf(session, access);
        if (folderId != null) requireReadableFolder(session, memberAccess, folderId);
        var listing = new WikiListing(
                browse.readableFolders(session.stationId(), folderId, memberAccess).stream()
                        .map(folder -> new WikiListing.Folder(folder.id(), null, null, folder.name()))
                        .toList(),
                browse.readableFiles(session.stationId(), folderId, memberAccess).stream()
                        .map(file -> new WikiListing.Document(
                                WikiDocumentRef.own(file.id()),
                                null,
                                file.name(),
                                file.fileType().name()))
                        .toList());
        if (folderId != null) return listing;
        var shared = sharedListing(partners.browseFederatedKb(session.stationId(), session.userType()));
        return new WikiListing(
                concat(listing.folders(), shared.folders()), concat(listing.documents(), shared.documents()));
    }

    private WikiListing partnerTop(StationSession session, UUID partner) {
        var shared = sharedListing(partners.browseFederatedKb(session.stationId(), session.userType()));
        return new WikiListing(
                shared.folders().stream()
                        .filter(folder -> partner.equals(folder.partner()))
                        .toList(),
                shared.documents().stream()
                        .filter(document -> partner.equals(document.ref().partner()))
                        .toList());
    }

    private void requireReadableFolder(StationSession session, MemberAccess memberAccess, int folderId) {
        boolean readable = wiki.findFolder(folderId)
                .filter(folder -> folder.stationId() == session.stationId())
                .map(folder ->
                        access.effectiveLevel(memberAccess, folderId, null).covers(KbAccessLevel.READ))
                .orElse(false);
        if (!readable) throw KnowledgeBaseRefusal.KB_ENTRY_NOT_YOURS_TO_OPEN.raise();
    }

    private static WikiListing sharedListing(FederatedKbBrowse browse) {
        var folders = browse.folders().stream()
                .flatMap(folder -> partnerUid(folder.stationUid()).stream()
                        .map(uid ->
                                new WikiListing.Folder(folder.remoteId(), uid, folder.stationName(), folder.title())))
                .toList();
        var documents = browse.files().stream()
                .flatMap(file -> partnerUid(file.stationUid()).stream()
                        .map(uid -> new WikiListing.Document(
                                WikiDocumentRef.shared(uid, file.remoteId()), file.stationName(), file.title(), "")))
                .toList();
        return new WikiListing(folders, documents);
    }

    /**
     * A document with its text, when the member may read it.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link KnowledgeBaseRefusal#KB_ENTRY_NOT_YOURS_TO_OPEN}
     *                                                     for a document of the station's own that is not there or
     *                                                     the member may not open; a partner refuses in its own words
     */
    public WikiDocument document(StationSession session, WikiDocumentRef ref) {
        UUID partner = ref.partner();
        if (partner != null) return sharedDocument(session, partner, ref);
        var file = wiki.findFile(ref.fileId())
                .filter(found -> found.stationId() == session.stationId())
                .filter(found -> access.effectiveLevel(KbGuards.accessOf(session, access), null, found.id())
                        .covers(KbAccessLevel.READ))
                .orElseThrow(KnowledgeBaseRefusal.KB_ENTRY_NOT_YOURS_TO_OPEN::raise);
        return new WikiDocument(
                ref,
                file.name(),
                pathOf(file),
                file.fileType(),
                null,
                currentVersion(file),
                MentionInitials.apply(content.getMarkdownContent(file.id()).orElse("")));
    }

    private WikiDocument sharedDocument(StationSession session, UUID partner, WikiDocumentRef ref) {
        var file = partners.getFederatedKbFile(session.stationId(), partner, ref.fileId(), session.userType());
        var described = partners.describe(session.stationId(), partner, file);
        String text =
                partners.getFederatedKbFileContent(session.stationId(), partner, ref.fileId(), session.userType());
        return new WikiDocument(
                ref, file.name(), "", file.fileType(), described.stationName(), null, MentionInitials.apply(text));
    }

    private String pathOf(KbFile file) {
        Integer folderId = file.folderId();
        if (folderId == null) return "/";
        return wiki.findFolderPaths(List.of(folderId)).getOrDefault(folderId, "/");
    }

    private @Nullable Integer currentVersion(KbFile file) {
        return content.currentVersion(file.id()).orElse(null);
    }

    private static String plainSnippet(String snippet) {
        return MentionInitials.apply(snippet.replace("<mark>", "").replace("</mark>", ""))
                .strip();
    }

    private static Optional<UUID> partnerUid(@Nullable String uid) {
        if (uid == null) return Optional.empty();
        try {
            return Optional.of(UUID.fromString(uid));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static <T> List<T> concat(List<T> first, List<T> second) {
        var all = new ArrayList<T>(first);
        all.addAll(second);
        return all;
    }
}
