/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.KnowledgeBaseRefusal;
import dev.chojo.ember.conf.file.elements.Storage;
import dev.chojo.ember.feature.agent.entity.WikiDocumentRef;
import dev.chojo.ember.feature.cluster.repository.ClusterRepository;
import dev.chojo.ember.feature.cluster.service.ClusterAutoShareService;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.knowledgebase.entity.KbFileSummary;
import dev.chojo.ember.feature.knowledgebase.entity.KbFileType;
import dev.chojo.ember.feature.knowledgebase.entity.UrlMetadata;
import dev.chojo.ember.feature.knowledgebase.route.RemoteKnowledgeBaseRoutes.RemoteKbFile;
import dev.chojo.ember.feature.knowledgebase.service.KbAccessService;
import dev.chojo.ember.feature.knowledgebase.service.KbBrowseService;
import dev.chojo.ember.feature.knowledgebase.service.KbContentService;
import dev.chojo.ember.feature.knowledgebase.service.KbFileStorageService;
import dev.chojo.ember.feature.knowledgebase.service.KbLinkMetadataService;
import dev.chojo.ember.feature.knowledgebase.service.KbPresentationService;
import dev.chojo.ember.feature.knowledgebase.service.KbSearchService;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseFederationService;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseFederationService.FederatedKbBrowse;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseFederationService.FederatedKbFolder;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseFederationService.FederatedKbItem;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseFederationService.FederatedSearchResult;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseFederationService.PartnerEntry;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseService;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.restriction.RestrictionSelection;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.service.StationService;
import dev.chojo.ember.feature.storage.service.PdfCompressor;
import dev.chojo.ember.feature.storage.service.PresentationCompressor;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The wiki as the agent reads it: only what the member may see, partners' shares beside the station's own. */
class AgentWikiServiceTest extends RepositoryTestBase {
    private static final UUID PARTNER = UUID.fromString("0000000a-0000-0000-0000-00000000000b");

    private static KnowledgeBaseService wiki;
    private static KbAccessService access;
    private static KbSearchService search;
    private static KbContentService content;
    private static Station station;
    private static Station otherStation;
    private static StationMember member;
    private static StationMember otherMember;

    private final KnowledgeBaseFederationService partners = mock(KnowledgeBaseFederationService.class);
    private AgentWikiService service;

    @BeforeAll
    static void setup() {
        var fileStorage = mock(KbFileStorageService.class);
        var linkMetadata = mock(KbLinkMetadataService.class);
        when(linkMetadata.fetchUrlMetadata(anyString())).thenReturn(new UrlMetadata(null, null));
        var storageConfig = new Storage();
        search = new KbSearchService(knowledgeBaseRepo, stationRepo);
        content = new KbContentService(
                knowledgeBaseRepo, contentBlocks(), noCellDescriptions(), stationRepo, fileStorage, search);
        access = new KbAccessService(knowledgeBaseRepo, memberGroupRepo, userTagRepo, privateTags);
        wiki = new KnowledgeBaseService(
                knowledgeBaseRepo,
                fileStorage,
                content,
                access,
                new KbPresentationService(knowledgeBaseRepo, fileStorage, content, new TaskScheduler()),
                linkMetadata,
                new PresentationCompressor(storageConfig),
                new PdfCompressor(storageConfig),
                new ClusterAutoShareService(new ClusterRepository(), new FederationRepository()));
        station = stationRepo.create("AgentWikiStation");
        otherStation = stationRepo.create("AgentWikiOtherStation");
        member = stationMemberRepo.create(
                station.id(),
                accountRepo.create("agent-wiki@test.com", "Agent", "Leser").id());
        otherMember = stationMemberRepo.create(
                otherStation.id(),
                accountRepo
                        .create("agent-wiki-other@test.com", "Agent", "Fremd")
                        .id());
    }

    @BeforeEach
    void setUp() {
        when(partners.searchFederatedKb(anyInt(), anyString(), any())).thenReturn(List.of());
        when(partners.browseFederatedKb(anyInt(), any()))
                .thenReturn(new FederatedKbBrowse(List.of(), List.of(), List.of()));
        var browse = new KbBrowseService(wiki, access, partners, mock(StationService.class), search);
        service = new AgentWikiService(wiki, access, browse, content, partners);
    }

    private static StationSession session() {
        return stationSession(member);
    }

    @Test
    void aSearchFindsWhatTheMemberMayReadAndLeavesOutTheRest() {
        var folder = wiki.createFolder(station.id(), null, "Führung", "", member.id());
        var open = wiki.createMarkdownFile(
                station.id(), null, "Atemschutz offen", "", "Atemschutzgeräteträger prüfen", member.id());
        var hidden = wiki.createMarkdownFile(
                station.id(), folder.id(), "Atemschutz Führung", "", "Atemschutzgeräteträger einteilen", member.id());
        access.setRestrictions(
                folder.id(),
                null,
                new RestrictionSelection(List.of(StationUserType.MANAGER), List.of(), List.of(), List.of(), null));

        var hits = service.search(session(), "Atemschutzgeräteträger", 10);

        assertTrue(hits.stream().anyMatch(hit -> hit.ref().equals(WikiDocumentRef.own(open.id()))));
        assertFalse(hits.stream().anyMatch(hit -> hit.ref().equals(WikiDocumentRef.own(hidden.id()))));
        assertFalse(hits.getFirst().snippet().contains("<mark>"));
        assertEquals("/", hits.getFirst().path());
    }

    @Test
    void aSearchAddsWhatPartnersShare() {
        when(partners.searchFederatedKb(eq(station.id()), eq("Leiter"), any()))
                .thenReturn(List.of(new FederatedSearchResult(
                        new KbFileSummary(5, 99, null, "Leiterpark", "", KbFileType.PDF, Instant.now(), false),
                        "die <mark>Leiter</mark> von @[s/m:Anna Beispiel]",
                        "Nachbarwache",
                        PARTNER.toString(),
                        List.of())));

        var hits = service.search(session(), "Leiter", 10);

        var shared = hits.getLast();
        assertEquals(WikiDocumentRef.shared(PARTNER, 5), shared.ref());
        assertEquals("Nachbarwache", shared.stationName());
        assertEquals("die Leiter von A. B.", shared.snippet());
    }

    @Test
    void aDocumentIsReadWithItsTextAndMembersAsInitials() {
        var file = wiki.createMarkdownFile(
                station.id(), null, "Dienstplan", "", "Zuständig ist @[x/y:Max Mustermann] im Wechsel.", member.id());

        var document = service.document(session(), WikiDocumentRef.own(file.id()));

        assertEquals("Dienstplan", document.title());
        assertEquals("Zuständig ist M. M. im Wechsel.", document.text());
        assertEquals(KbFileType.MARKDOWN, document.type());
        assertNull(document.stationName());
        assertEquals("/", document.path());
        int before = document.version() == null ? 0 : document.version();
        content.updateMarkdownContent(file.id(), "Neu", member.id());
        assertEquals(
                before + 1,
                service.document(session(), WikiDocumentRef.own(file.id())).version());
    }

    @Test
    void aDocumentOfAnotherStationOrBeyondTheMembersRightsIsRefused() {
        var elsewhere = wiki.createMarkdownFile(otherStation.id(), null, "Fremd", "", "x", otherMember.id());
        var folder = wiki.createFolder(station.id(), null, "Geheim", "", member.id());
        var restricted = wiki.createMarkdownFile(station.id(), folder.id(), "Geheim", "", "y", member.id());
        access.setRestrictions(
                folder.id(),
                null,
                new RestrictionSelection(List.of(StationUserType.MANAGER), List.of(), List.of(), List.of(), null));

        assertRefused(
                KnowledgeBaseRefusal.KB_ENTRY_NOT_YOURS_TO_OPEN,
                () -> service.document(session(), WikiDocumentRef.own(elsewhere.id())));
        assertRefused(
                KnowledgeBaseRefusal.KB_ENTRY_NOT_YOURS_TO_OPEN,
                () -> service.document(session(), WikiDocumentRef.own(restricted.id())));
        assertRefused(
                KnowledgeBaseRefusal.KB_ENTRY_NOT_YOURS_TO_OPEN, () -> service.list(session(), null, folder.id()));
        assertRefused(
                KnowledgeBaseRefusal.KB_ENTRY_NOT_YOURS_TO_OPEN,
                () -> service.document(session(), WikiDocumentRef.own(999_999)));
    }

    @Test
    void aPartnersDocumentIsReadThroughTheFederation() {
        var remote = new RemoteKbFile(
                7,
                PARTNER,
                "Hydranten",
                "",
                KbFileType.MARKDOWN,
                null,
                0,
                null,
                null,
                Instant.now(),
                Instant.now(),
                null,
                List.of());
        when(partners.getFederatedKbFile(eq(station.id()), eq(PARTNER), eq(7), any()))
                .thenReturn(remote);
        when(partners.describe(station.id(), PARTNER, remote))
                .thenReturn(new PartnerEntry("Hydranten", "MARKDOWN", "Nachbarwache"));
        when(partners.getFederatedKbFileContent(eq(station.id()), eq(PARTNER), eq(7), any()))
                .thenReturn("Text von @[a/b:Eva Ort]");

        var document = service.document(session(), WikiDocumentRef.shared(PARTNER, 7));

        assertEquals("Nachbarwache", document.stationName());
        assertEquals("Text von E. O.", document.text());
        assertNull(document.version());
    }

    @Test
    void theTopLevelListsTheStationsOwnAndThePartnersShares() {
        var folder = wiki.createFolder(station.id(), null, "Ausbildung", "", member.id());
        var inside = wiki.createMarkdownFile(station.id(), folder.id(), "Knoten", "", "Kreuzknoten", member.id());
        when(partners.browseFederatedKb(station.id(), session().userType()))
                .thenReturn(new FederatedKbBrowse(
                        List.of(new FederatedKbFolder(
                                3, "Geteilt", "", "Nachbarwache", PARTNER.toString(), 1, List.of(), List.of())),
                        List.of(
                                new FederatedKbItem(
                                        4, "Lose", "", "Nachbarwache", PARTNER.toString(), 1, List.of(), List.of()),
                                new FederatedKbItem(5, "Verwaist", "", "Weg", null, 2, List.of(), List.of())),
                        List.of()));

        var top = service.list(session(), null, null);
        var opened = service.list(session(), null, folder.id());
        var partnerTop = service.list(session(), PARTNER, null);

        assertTrue(top.folders().stream().anyMatch(f -> f.id() == folder.id() && f.partner() == null));
        assertTrue(top.folders().stream().anyMatch(f -> f.id() == 3 && PARTNER.equals(f.partner())));
        assertEquals(1, top.documents().stream().filter(d -> d.ref().isShared()).count());
        assertEquals(
                List.of(WikiDocumentRef.own(inside.id())),
                opened.documents().stream().map(d -> d.ref()).toList());
        assertEquals(1, partnerTop.folders().size());
        assertEquals(1, partnerTop.documents().size());
    }

    @Test
    void aListingLeavesOutWhatTheMemberMayNotOpen() {
        var parent = wiki.createFolder(station.id(), null, "Gerätewart", "", member.id());
        var hiddenFolder = wiki.createFolder(station.id(), parent.id(), "Schlüssel", "", member.id());
        var hiddenFile = wiki.createMarkdownFile(station.id(), parent.id(), "Codes", "", "1234", member.id());
        var openFile = wiki.createMarkdownFile(station.id(), parent.id(), "Prüfplan", "", "monatlich", member.id());
        var managersOnly =
                new RestrictionSelection(List.of(StationUserType.MANAGER), List.of(), List.of(), List.of(), null);
        access.setRestrictions(hiddenFolder.id(), null, managersOnly);
        access.setRestrictions(null, hiddenFile.id(), managersOnly);

        var listing = service.list(session(), null, parent.id());

        assertTrue(listing.folders().isEmpty());
        assertEquals(
                List.of(WikiDocumentRef.own(openFile.id())),
                listing.documents().stream().map(d -> d.ref()).toList());
    }

    @Test
    void aSearchPutsTheStationsOwnFirstAndDropsPartnersItCannotAddress() {
        var own = wiki.createMarkdownFile(station.id(), null, "Strahlrohr", "", "Hohlstrahlrohr pflegen", member.id());
        var summary = new KbFileSummary(5, 99, null, "Rohr", "", KbFileType.PDF, Instant.now(), false);
        when(partners.searchFederatedKb(eq(station.id()), eq("Hohlstrahlrohr"), any()))
                .thenReturn(List.of(
                        new FederatedSearchResult(summary, "x", "Kaputt", "not-a-uuid", List.of()),
                        new FederatedSearchResult(summary, "y", "Nachbarwache", PARTNER.toString(), List.of()),
                        new FederatedSearchResult(summary, "z", "Nachbarwache", PARTNER.toString(), List.of())));

        var hits = service.search(session(), "Hohlstrahlrohr", 2);

        assertEquals(
                List.of(WikiDocumentRef.own(own.id()), WikiDocumentRef.shared(PARTNER, 5)),
                hits.stream().map(hit -> hit.ref()).toList());
        assertEquals("", hits.getLast().type());
    }

    @Test
    void aPartnersRefusalReachesTheCaller() {
        when(partners.getFederatedKbFile(eq(station.id()), eq(PARTNER), eq(9), any()))
                .thenThrow(KnowledgeBaseRefusal.KB_ENTRY_NOT_YOURS_TO_OPEN.raise());

        assertRefused(
                KnowledgeBaseRefusal.KB_ENTRY_NOT_YOURS_TO_OPEN,
                () -> service.document(session(), WikiDocumentRef.shared(PARTNER, 9)));
    }

    @Test
    void aPartnersFolderIsOpenedThroughTheFederation() {
        when(partners.browseFederatedKbFolder(
                        station.id(), PARTNER, 3, session().userType()))
                .thenReturn(new FederatedKbBrowse(
                        List.of(),
                        List.of(new FederatedKbItem(
                                8, "Innen", "", "Nachbarwache", PARTNER.toString(), 1, List.of(), List.of())),
                        List.of()));

        var listing = service.list(session(), PARTNER, 3);

        assertEquals(
                List.of(WikiDocumentRef.shared(PARTNER, 8)),
                listing.documents().stream().map(d -> d.ref()).toList());
    }
}
