/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.AgentRefusal;
import dev.chojo.ember.conf.file.elements.Storage;
import dev.chojo.ember.feature.agent.entity.AgentToolset;
import dev.chojo.ember.feature.agent.entity.WikiAgentRequest;
import dev.chojo.ember.feature.agent.entity.WikiBrief;
import dev.chojo.ember.feature.agent.repository.AgentConventionRepository;
import dev.chojo.ember.feature.agent.tool.WikiDraftTool;
import dev.chojo.ember.feature.cluster.repository.ClusterRepository;
import dev.chojo.ember.feature.cluster.service.ClusterAutoShareService;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.knowledgebase.entity.UrlMetadata;
import dev.chojo.ember.feature.knowledgebase.service.KbAccessService;
import dev.chojo.ember.feature.knowledgebase.service.KbBrowseService;
import dev.chojo.ember.feature.knowledgebase.service.KbContentService;
import dev.chojo.ember.feature.knowledgebase.service.KbFileStorageService;
import dev.chojo.ember.feature.knowledgebase.service.KbLinkMetadataService;
import dev.chojo.ember.feature.knowledgebase.service.KbPresentationService;
import dev.chojo.ember.feature.knowledgebase.service.KbSearchService;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseFederationService;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseService;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.service.AiService;
import dev.chojo.ember.feature.restriction.RestrictionSelection;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.service.StationService;
import dev.chojo.ember.feature.storage.service.PdfCompressor;
import dev.chojo.ember.feature.storage.service.PresentationCompressor;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.Json;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.node.ObjectNode;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The wiki writer against a real wiki: where a draft may go, what confirming it creates or changes and how it is
 * marked, how the run starts with its brief and convention, and the station's default convention.
 */
class WikiWriterTest extends RepositoryTestBase {
    private static KnowledgeBaseService wiki;
    private static KbAccessService access;
    private static KbContentService content;
    private static Station station;
    private static int accountCounter;

    private final AgentRunService runs = mock(AgentRunService.class);
    private final AiService ai = mock(AiService.class);
    private WikiTargets targets;
    private WikiDraftTool tool;
    private AgentConventionService conventions;
    private WikiAgentService agent;

    @BeforeAll
    static void setup() {
        var fileStorage = mock(KbFileStorageService.class);
        var linkMetadata = mock(KbLinkMetadataService.class);
        when(linkMetadata.fetchUrlMetadata(anyString())).thenReturn(new UrlMetadata(null, null));
        var storageConfig = new Storage();
        var search = new KbSearchService(knowledgeBaseRepo, stationRepo);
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
        station = stationRepo.create("WikiWriterStation");
    }

    @BeforeEach
    void setUp() {
        var search = new KbSearchService(knowledgeBaseRepo, stationRepo);
        var partners = mock(KnowledgeBaseFederationService.class);
        var browse = new KbBrowseService(wiki, access, partners, mock(StationService.class), search);
        var reader = new AgentWikiService(wiki, access, browse, content, partners);
        targets = new WikiTargets(wiki, access);
        tool = new WikiDraftTool(targets, wiki, content);
        conventions = new AgentConventionService(new AgentConventionRepository(), reader);
        agent = new WikiAgentService(runs, targets, conventions, ai);
        when(ai.promptTemplate("agent_wiki", "de")).thenReturn("{mode}\n{convention}");
        when(ai.promptTemplate("agent_wiki_request", "de"))
                .thenReturn("new=NEW\nupdate=UPDATE {title} {ref}\nmode_new=MODE NEW\nmode_update=MODE UPDATE\n"
                        + "topic=TOPIC {topic}\nno_convention=NO CONVENTION");
    }

    private static StationMember newMember() {
        var account = accountRepo.create("wiki-writer-" + (++accountCounter) + "@test.com", "Wiki", "Schreiber");
        return stationMemberRepo.create(station.id(), account.id());
    }

    private static StationSession editor(StationMember member) {
        return stationSession(member, StationPermission.KNOWLEDGE_EDIT, StationPermission.AI_AGENT_WIKI);
    }

    private static ObjectNode draft(@Nullable Integer folderId, @Nullable Integer fileId) {
        var draft = Json.MAPPER.createObjectNode().put("title", "Atemschutz").put("markdown", "## Alter\nAb 18.");
        if (folderId == null) draft.putNull("folderId");
        else draft.put("folderId", folderId);
        if (fileId == null) draft.putNull("fileId");
        else
            draft.put("fileId", fileId)
                    .put("baseVersion", content.currentVersion(fileId).orElse(0));
        return draft;
    }

    private int hiddenFolder(StationMember member) {
        var folder = wiki.createFolder(station.id(), null, "Führung", "", member.id());
        access.setRestrictions(
                folder.id(),
                null,
                new RestrictionSelection(List.of(StationUserType.MANAGER), List.of(), List.of(), List.of(), null));
        return folder.id();
    }

    private static WikiAgentRequest request(
            @Nullable Integer folderId, @Nullable Integer fileId, @Nullable String convention) {
        return new WikiAgentRequest("Atemschutz", List.of(), folderId, fileId, convention, null, AiVendor.CLAUDE, null);
    }

    @Test
    void aConfirmedDraftBecomesAnArticleMarkedAsWrittenByTheAi() {
        var member = newMember();
        var folder = wiki.createFolder(station.id(), null, "Lehrgänge", "", member.id());

        int fileId = tool.carryOut(editor(member), draft(folder.id(), null))
                .get("fileId")
                .asInt();

        var file = wiki.findFile(fileId).orElseThrow();
        assertEquals("Atemschutz", file.name());
        assertEquals(folder.id(), file.folderId());
        assertTrue(file.aiGenerated());
        assertEquals("## Alter\nAb 18.", content.getMarkdownContent(fileId).orElseThrow());
    }

    @Test
    void aConfirmedUpdateWritesANewVersionAndAPersonsEditTakesTheMarkAway() {
        var member = newMember();
        var file = wiki.createMarkdownFile(station.id(), null, "Atemschutz", "", "Alt.", member.id());

        tool.carryOut(editor(member), draft(null, file.id()));

        assertTrue(wiki.findFile(file.id()).orElseThrow().aiGenerated());
        assertEquals(2, content.findVersions(file.id()).size());
        content.updateMarkdownContent(file.id(), "Von Hand.", member.id());
        assertFalse(wiki.findFile(file.id()).orElseThrow().aiGenerated());

        tool.carryOut(editor(member), draft(null, file.id()));
        content.markChecked(file.id());
        assertFalse(wiki.findFile(file.id()).orElseThrow().aiGenerated());
    }

    @Test
    void anUpdateDraftedBeforeSomeonesEditIsRefused() {
        var member = newMember();
        var file = wiki.createMarkdownFile(station.id(), null, "Schläuche", "", "Alt.", member.id());
        var drafted = draft(null, file.id());

        content.updateMarkdownContent(file.id(), "Von Hand.", member.id());

        assertRefused(AgentRefusal.AGENT_WIKI_ARTICLE_CHANGED, () -> tool.carryOut(editor(member), drafted));
        assertEquals("Von Hand.", content.getMarkdownContent(file.id()).orElseThrow());
    }

    @Test
    void anEditedUpdateWithItsBaseVersionIsCarriedOut() {
        var member = newMember();
        var file = wiki.createMarkdownFile(station.id(), null, "Leitern", "", "Alt.", member.id());
        var edited = draft(null, file.id()).put("markdown", "Von der Person angepasst.");

        tool.carryOut(editor(member), edited);

        assertEquals(
                "Von der Person angepasst.",
                content.getMarkdownContent(file.id()).orElseThrow());
    }

    @Test
    void aDraftOnlyGoesWhereTheMemberMayWrite() {
        var member = newMember();
        int hidden = hiddenFolder(member);
        var rich = wiki.createMarkdownFile(station.id(), null, "Bausteine", "", "Text", member.id());
        content.switchToRich(rich.id());

        assertRefused(
                AgentRefusal.AGENT_WIKI_NEEDS_EDIT_RIGHT,
                () -> tool.carryOut(stationSession(member, StationPermission.AI_AGENT_WIKI), draft(null, null)));
        assertRefused(
                AgentRefusal.AGENT_WIKI_TARGET_NOT_HERE, () -> tool.carryOut(editor(member), draft(hidden, null)));
        assertRefused(
                AgentRefusal.AGENT_WIKI_TARGET_NOT_HERE, () -> tool.carryOut(editor(member), draft(null, 999_999)));
        assertRefused(
                AgentRefusal.AGENT_WIKI_ARTICLE_NOT_PLAIN, () -> tool.carryOut(editor(member), draft(null, rich.id())));
        var empty = draft(null, null).put("markdown", "  ");
        assertRefused(AgentRefusal.AGENT_DRAFT_DOES_NOT_FIT, () -> tool.carryOut(editor(member), empty));
    }

    @Test
    void anUpdateRunReadsTheArticleAndKeepsItsTargetInTheBrief() {
        var member = newMember();
        var file = wiki.createMarkdownFile(station.id(), null, "Hydranten", "", "Alt.", member.id());
        var started = ArgumentCaptor.forClass(AgentStart.class);

        agent.start(editor(member), request(null, file.id(), null));

        verify(runs).start(any(), started.capture());
        var start = started.getValue();
        assertEquals(AgentToolset.WIKI, start.toolset());
        assertEquals(List.of(new WikiBrief(null, file.id(), "Hydranten")), start.kept());
        assertTrue(start.task().userMessage().startsWith("UPDATE Hydranten wiki:" + file.id()));
        assertTrue(start.task().systemPrompt().contains("MODE UPDATE"));
        assertTrue(start.task().systemPrompt().contains("NO CONVENTION"));
    }

    @Test
    void aRunCannotStartForAPlaceTheMemberMayNotWrite() {
        var member = newMember();
        int hidden = hiddenFolder(member);

        assertRefused(
                AgentRefusal.AGENT_WIKI_TARGET_NOT_HERE,
                () -> agent.start(editor(member), request(hidden, null, null)));
        assertRefused(
                AgentRefusal.AGENT_NEEDS_A_VENDOR,
                () -> agent.start(editor(member), new WikiAgentRequest("x", null, null, null, null, null, null, null)));
    }

    @Test
    void aRunReadsTheConventionItWasGivenAndNoneWithoutOneEvenWithADefault() {
        var member = newMember();
        var rules = wiki.createMarkdownFile(station.id(), null, "Schreibregeln", "", "Kurze Sätze.", member.id());
        var other = wiki.createMarkdownFile(station.id(), null, "Planregeln", "", "Tabellen.", member.id());
        var session = editor(member);

        var set = conventions.set(session, AgentToolset.WIKI, "wiki:" + rules.id());
        agent.start(session, request(null, null, "wiki:" + other.id()));
        agent.start(session, request(null, null, null));

        assertEquals("Schreibregeln", set.orElseThrow().title());
        assertEquals(
                "wiki:" + rules.id(),
                conventions.defaultFor(session, AgentToolset.WIKI).orElseThrow().ref());
        var started = ArgumentCaptor.forClass(AgentStart.class);
        verify(runs, times(2)).start(any(), started.capture());
        assertTrue(started.getAllValues().get(0).task().systemPrompt().contains("Tabellen."));
        assertTrue(started.getAllValues().get(1).task().systemPrompt().contains("NO CONVENTION"));

        conventions.set(session, AgentToolset.WIKI, null);
        assertTrue(conventions.defaultFor(session, AgentToolset.WIKI).isEmpty());
    }

    @Test
    void aDefaultTheMemberMayNotReadIsNoDefaultForThem() {
        var manager = newMember();
        var reader = newMember();
        var folder = hiddenFolder(manager);
        var rules = wiki.createMarkdownFile(station.id(), folder, "Geheim", "", "Regeln.", manager.id());
        new AgentConventionRepository().set(station.id(), AgentToolset.WIKI, "wiki:" + rules.id());

        assertTrue(conventions.defaultFor(editor(reader), AgentToolset.WIKI).isEmpty());
        assertRefused(
                AgentRefusal.AGENT_DOCUMENT_NOT_KNOWN,
                () -> conventions.set(editor(reader), AgentToolset.WIKI, "nope"));
        new AgentConventionRepository().clear(station.id(), AgentToolset.WIKI);
    }
}
