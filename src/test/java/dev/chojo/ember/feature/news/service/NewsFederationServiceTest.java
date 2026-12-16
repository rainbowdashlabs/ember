/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.news.service;

import dev.chojo.ember.api.MemberIdentity;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.NewsRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.comment.entity.Comment;
import dev.chojo.ember.feature.comment.entity.CommentEntityType;
import dev.chojo.ember.feature.comment.entity.CommentWriter;
import dev.chojo.ember.feature.comment.entity.NewComment;
import dev.chojo.ember.feature.comment.route.CommentResponse;
import dev.chojo.ember.feature.comment.service.CommentService;
import dev.chojo.ember.feature.events.repository.EventFederationRepository;
import dev.chojo.ember.feature.federation.FederationTestTransport;
import dev.chojo.ember.feature.federation.contract.FederationRequest;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationEntityResolver;
import dev.chojo.ember.feature.federation.service.FederationFanout;
import dev.chojo.ember.feature.federation.service.FederationHttpClient;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.federationgroup.service.GroupFixture;
import dev.chojo.ember.feature.media.MediaTestSupport;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.news.entity.News;
import dev.chojo.ember.feature.news.entity.NewsVisibilityRole;
import dev.chojo.ember.feature.news.repository.NewsAttachmentRepository;
import dev.chojo.ember.feature.news.repository.NewsFederationRepository;
import dev.chojo.ember.feature.news.route.RemoteNewsRoutes;
import dev.chojo.ember.feature.news.route.RemoteNewsRoutes.RemoteNewsDetail;
import dev.chojo.ember.feature.news.route.RemoteNewsRoutes.RemoteNewsSummary;
import dev.chojo.ember.feature.news.service.NewsFederationService.FederatedCommentAuthor;
import dev.chojo.ember.feature.news.service.NewsFederationService.FederatedNewsData;
import dev.chojo.ember.feature.news.service.NewsFederationService.FederatedNewsItem;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.chojo.ember.feature.federation.FederationTestContracts.pathIs;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class NewsFederationServiceTest extends RepositoryTestBase {
    private static final UUID REMOTE_MEMBER_1 = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID REMOTE_MEMBER_2 = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private static NewsFederationService service;
    private static FederationRepository federationRepo;
    private static FederationService federationService;
    private static FederationHttpClient httpClient;
    private static FederationTestTransport transport;
    private static NewsService newsService;
    private static CommentService comments;

    private static Station stationA;
    private static Station stationB;
    private static Station stationC;
    private static Account accountA;
    private static StationMember memberA;
    private static int partnerIdAB;
    private static News news1;
    private static News news2;
    private static int commentId;

    @BeforeAll
    static void setup() {
        NewsFederationRepository fedRepo = new NewsFederationRepository();
        federationRepo = new FederationRepository();
        EventFederationRepository eventFederationRepo = new EventFederationRepository();
        federationService = TestFederationServices.of(federationRepo, stationRepo);
        httpClient = mock(FederationHttpClient.class);
        var eventBus = new DomainEventBus(Set.of());
        newsService = newNewsService(eventBus);
        comments = newCommentService(eventBus);

        when(httpClient.canSign(anyInt())).thenReturn(true);
        transport = new FederationTestTransport(httpClient, federationRepo, stationRepo);
        service = new NewsFederationService(
                fedRepo,
                federationService,
                federationRepo,
                stationRepo,
                newsService,
                comments,
                new NewsAttachmentService(
                        new NewsAttachmentRepository(),
                        MediaTestSupport.library(
                                localStorage(),
                                stationRepo,
                                contentContainerRepo,
                                mediaFileRepo,
                                mediaMetaRepo,
                                storageUsageRepo),
                        stationRepo,
                        new Api()),
                eventFederationRepo,
                memberNameResolver,
                new FederationFanout(new TaskScheduler()),
                new FederationEntityResolver(federationRepo),
                transport.transport(),
                new ShareGroupTargets());
        transport.serve(service);

        stationA = stationRepo.create("NewsFedSvcA");
        stationB = stationRepo.create("NewsFedSvcB");
        stationC = stationRepo.create("NewsFedSvcC");
        accountA = accountRepo.create("newsfed-svc@test.com", "Alice", "Smith");
        memberA = stationMemberRepo.create(stationA.id(), accountA.id());

        var keyPair = federationService.generateKeyPair();
        var partner = federationService.acceptInvite(
                stationA.id(), stationB.id(), federationService.encodePublicKey(keyPair), null, null);
        partnerIdAB = partner.id();

        var keyPairC = federationService.generateKeyPair();
        var partnerC = federationService.acceptInvite(
                stationA.id(),
                stationC.id(),
                federationService.encodePublicKey(keyPairC),
                "https://remote-news.example.com",
                null);
        int partnerIdAC = partnerC.id();

        var authorIdentity = stationMemberRepo.resolveIdentity(memberA.id());
        news1 = newsRepo.create(stationA.id(), "News One", "# One", "<h1>One</h1>", authorIdentity);
        news2 = newsRepo.create(stationA.id(), "News Two", "# Two", "<h1>Two</h1>", authorIdentity);
    }

    @AfterAll
    static void cleanup() {
        for (var p : federationService.findPartners(stationA.id())) federationRepo.deletePartner(p.id());
        for (var p : federationService.findPartners(stationB.id())) federationRepo.deletePartner(p.id());
        for (var p : federationService.findPartners(stationC.id())) federationRepo.deletePartner(p.id());
        stationRepo.delete(stationA.id());
        stationRepo.delete(stationB.id());
        stationRepo.delete(stationC.id());
        accountRepo.delete(accountA.id());
    }

    @Test
    @Order(1)
    void setShareAllPartners() {
        var share = service.setShare(news1.id(), ShareScope.ALL_PARTNERS, NewsVisibilityRole.MEMBER, List.of());
        assertNotNull(share);
        assertEquals(news1.id(), share.newsId());
        assertEquals(ShareScope.ALL_PARTNERS, share.scope());
        assertEquals(NewsVisibilityRole.MEMBER, share.visibilityRole());
    }

    @Test
    @Order(2)
    void findShareByNews() {
        var found = service.findShareByNews(news1.id());
        assertTrue(found.isPresent());
        assertEquals(ShareScope.ALL_PARTNERS, found.get().scope());
    }

    @Test
    @Order(3)
    void findShareByNewsMissing() {
        assertTrue(service.findShareByNews(99999).isEmpty());
    }

    @Test
    @Order(4)
    void setShareSpecificWithTargets() {
        var share = service.setShare(news1.id(), ShareScope.SPECIFIC, NewsVisibilityRole.TEAM, List.of(partnerIdAB));
        assertEquals(ShareScope.SPECIFIC, share.scope());
        assertEquals(NewsVisibilityRole.TEAM, share.visibilityRole());

        var targets = service.findShareTargets(share.id());
        assertEquals(1, targets.size());
        assertTrue(targets.contains(partnerIdAB));
    }

    @Test
    @Order(5)
    void findShareTargetsEmpty() {
        assertTrue(service.findShareTargets(99999).isEmpty());
    }

    @Test
    @Order(6)
    void findSharedNewsIds() {
        var ids = service.findSharedNewsIds(partnerIdAB, stationA.id());
        assertTrue(ids.contains(news1.id()));
    }

    @Test
    @Order(7)
    void findVisibilityRole() {
        var role = service.findVisibilityRole(news1.id());
        assertTrue(role.isPresent());
        assertEquals(NewsVisibilityRole.TEAM, role.get());
    }

    @Test
    @Order(8)
    void findVisibilityRoleMissing() {
        assertTrue(service.findVisibilityRole(99999).isEmpty());
    }

    @Test
    @Order(9)
    void removeShare() {
        service.removeShare(news1.id());
        assertTrue(service.findShareByNews(news1.id()).isEmpty());
    }

    @Test
    @Order(15)
    void createRemoteComment() {
        var comment = service.createRemoteComment(
                news1.id(), partnerIdAB, REMOTE_MEMBER_2, "Bob Jones", null, "Remote comment!");
        assertNotNull(comment);
        assertNotNull(comment.author());
        assertEquals("Remote comment!", comment.content());
    }

    @Test
    @Order(16)
    void createRemoteCommentWithParent() {
        var parent = writeLocally(news1.id(), "Parent");
        var child = service.createRemoteComment(
                news1.id(), partnerIdAB, REMOTE_MEMBER_1, "Alice Remote", parent.id(), "Reply");
        assertNotNull(child);
        assertEquals("Reply", child.content());
    }

    @Test
    @Order(20)
    void browseFederatedNewsLocalPartner() {
        service.setShare(news1.id(), ShareScope.ALL_PARTNERS, NewsVisibilityRole.MEMBER, List.of());

        when(httpClient.getList(anyString(), any(FederationRequest.class), any(), anyInt(), any()))
                .thenReturn(List.of());

        var items = service.browseFederatedNews(stationB.id());
        assertNotNull(items);
        assertTrue(
                items.stream().anyMatch(i -> i.news().id() == news1.id()),
                "Should find news1 shared via local partner");
    }

    @Test
    @Order(21)
    void browseFederatedNewsNoShares() {
        service.removeShare(news1.id());

        when(httpClient.getList(anyString(), any(FederationRequest.class), any(), anyInt(), any()))
                .thenReturn(List.of());

        var items = service.browseFederatedNews(stationB.id());
        assertTrue(items.stream().noneMatch(i -> i.news().id() == news1.id()), "Should NOT find unshared news");
    }

    @Test
    @Order(22)
    void browseFederatedNewsMultipleShared() {
        service.setShare(news1.id(), ShareScope.ALL_PARTNERS, NewsVisibilityRole.MEMBER, List.of());
        service.setShare(news2.id(), ShareScope.ALL_PARTNERS, NewsVisibilityRole.TEAM, List.of());

        when(httpClient.getList(anyString(), any(FederationRequest.class), any(), anyInt(), any()))
                .thenReturn(List.of());

        var items = service.browseFederatedNews(stationB.id());
        assertTrue(items.stream().anyMatch(i -> i.news().id() == news1.id()));
        assertTrue(items.stream().anyMatch(i -> i.news().id() == news2.id()));
    }

    @Test
    @Order(25)
    void browseFederatedNewsViaHttp() {
        service.setShare(news1.id(), ShareScope.ALL_PARTNERS, NewsVisibilityRole.MEMBER, List.of());

        var remoteEntry = new RemoteNewsSummary(
                9999,
                "Remote Title",
                "<p>content</p>",
                "Remote Author",
                "2026-01-01",
                5,
                NewsVisibilityRole.MEMBER,
                List.of(UUID.randomUUID()));

        when(httpClient.<RemoteNewsSummary>getList(
                        eq("https://remote-news.example.com"), pathIs("/remote/news"), any(), eq(stationA.id()), any()))
                .thenReturn(List.of(remoteEntry));

        var items = service.browseFederatedNews(stationA.id());
        assertFalse(items.isEmpty());

        verify(httpClient)
                .getList(
                        eq("https://remote-news.example.com"), pathIs("/remote/news"), any(), eq(stationA.id()), any());

        assertTrue(items.stream()
                .anyMatch(i ->
                        i.news().id() == 9999 && "Remote Title".equals(i.news().title())));
        assertTrue(
                items.stream()
                        .filter(i -> i.news().id() == 9999)
                        .allMatch(i -> i.news().viaGroups().isEmpty()),
                "a group that holds no pair with the partner is not taken from it");
    }

    @Test
    @Order(26)
    void browseFederatedNewsHttpReturnsEmpty() {
        when(httpClient.getList(
                        eq("https://remote-news.example.com"), pathIs("/remote/news"), any(), eq(stationA.id()), any()))
                .thenReturn(List.of());

        var items = service.browseFederatedNews(stationA.id());
        assertNotNull(items);
    }

    @Test
    @Order(30)
    void getFederatedNewsLocal() {
        service.setShare(news1.id(), ShareScope.ALL_PARTNERS, NewsVisibilityRole.MEMBER, List.of());

        var result = service.getFederatedNews(stationB.id(), stationA.uid(), news1.id());
        assertNotNull(result);
        assertEquals(news1.id(), result.id());
        assertEquals("News One", result.title());
        assertNotNull(result.authorName());
        assertEquals(NewsVisibilityRole.MEMBER, result.visibilityRole());
    }

    @Test
    @Order(31)
    void getFederatedNewsLocalNotShared() {
        service.removeShare(news1.id());
        assertThrows(Exception.class, () -> service.getFederatedNews(stationB.id(), stationA.uid(), news1.id()));
    }

    @Test
    @Order(32)
    void getFederatedNewsUnknownPartner() {
        assertThrows(
                RefusalResponse.class, () -> service.getFederatedNews(stationB.id(), UUID.randomUUID(), news1.id()));
    }

    @Test
    @Order(35)
    void getFederatedNewsRemote() {
        var remoteData = new RemoteNewsDetail(
                42,
                "Remote Single",
                "# md",
                "<p>html</p>",
                "Author",
                "2026-03-15",
                3,
                NewsVisibilityRole.TEAM,
                List.of());

        when(httpClient.get(
                        eq("https://remote-news.example.com"),
                        pathIs("/remote/news/42"),
                        any(),
                        eq(stationA.id()),
                        eq(RemoteNewsDetail.class)))
                .thenReturn(remoteData);

        var result = service.getFederatedNews(stationA.id(), stationC.uid(), 42);
        assertNotNull(result);
        assertEquals(42, result.id());
        assertEquals("Remote Single", result.title());
        assertEquals(NewsVisibilityRole.TEAM, result.visibilityRole());
    }

    @Test
    @Order(36)
    void getFederatedNewsRemoteReturnsNull() {
        when(httpClient.get(
                        eq("https://remote-news.example.com"),
                        pathIs("/remote/news/99"),
                        any(),
                        eq(stationA.id()),
                        eq(RemoteNewsDetail.class)))
                .thenReturn(null);

        assertThrows(RefusalResponse.class, () -> service.getFederatedNews(stationA.id(), stationC.uid(), 99));
    }

    @Test
    @Order(40)
    void getFederatedNewsSuspendedPartner() {
        var reversePartner = federationRepo
                .findPartnerByStationAndRemoteUid(stationA.id(), stationC.uid())
                .orElseThrow();

        federationRepo.updatePartnerStatus(reversePartner.id(), FederationPartner.FederationStatus.SUSPENDED);

        var refused =
                assertThrows(RefusalResponse.class, () -> service.getFederatedNews(stationA.id(), stationC.uid(), 42));
        assertEquals(FederationRefusal.FEDERATION_PARTNER_NOT_ACTIVE, refused.refusal());

        federationRepo.updatePartnerStatus(reversePartner.id(), FederationPartner.FederationStatus.ACTIVE);
    }

    @Test
    @Order(50)
    void federatedNewsItemRecord() {
        var data = new FederatedNewsData(
                1, "Title", "md", "html", "Author", "2026-01-01", 0, NewsVisibilityRole.MEMBER, List.of());
        var item = new FederatedNewsItem(10, "StationName", "uid-123", data);
        assertEquals(10, item.partnerId());
        assertEquals("StationName", item.partnerStationName());
        assertEquals("uid-123", item.partnerStationUid());
        assertEquals(data, item.news());
    }

    @Test
    @Order(51)
    void federatedNewsDataRecord() {
        var data = new FederatedNewsData(
                5,
                "Title",
                "# md",
                "<h1>html</h1>",
                "Author Name",
                "2026-06-15",
                10,
                NewsVisibilityRole.TEAM,
                List.of());
        assertEquals(5, data.id());
        assertEquals("Title", data.title());
        assertEquals("# md", data.contentMarkdown());
        assertEquals("<h1>html</h1>", data.contentHtml());
        assertEquals("Author Name", data.authorName());
        assertEquals("2026-06-15", data.publishedAt());
        assertEquals(10, data.commentCount());
        assertEquals(NewsVisibilityRole.TEAM, data.visibilityRole());
    }

    @Test
    @Order(52)
    void federatedNewsDataWithNulls() {
        var data = new FederatedNewsData(0, null, null, null, null, null, 0, null, null);
        assertEquals(0, data.id());
        assertNull(data.title());
        assertNull(data.contentMarkdown());
    }

    @Test
    @Order(55)
    void getFederatedNewsLocalWithComments() {
        service.setShare(news1.id(), ShareScope.ALL_PARTNERS, NewsVisibilityRole.MEMBER, List.of());

        var result = service.getFederatedNews(stationB.id(), stationA.uid(), news1.id());
        assertNotNull(result);
        assertTrue(result.commentCount() >= 0);
        assertNotNull(result.publishedAt());
        assertFalse(result.publishedAt().isEmpty());
    }

    @Test
    @Order(56)
    void browseFederatedNewsChecksPartnerStationName() {
        service.setShare(news1.id(), ShareScope.ALL_PARTNERS, NewsVisibilityRole.MEMBER, List.of());

        when(httpClient.getList(anyString(), any(FederationRequest.class), any(), anyInt(), any()))
                .thenReturn(List.of());

        var items = service.browseFederatedNews(stationB.id());
        var localItems = items.stream().filter(i -> i.news().id() == news1.id()).toList();
        assertFalse(localItems.isEmpty());
        assertEquals("NewsFedSvcA", localItems.getFirst().partnerStationName());
    }

    @Test
    @Order(60)
    void listFederatedCommentsLocal() {
        writeLocally(news2.id(), "Local listing");
        var comments = service.listFederatedComments(stationB.id(), stationA.uid(), news2.id());
        assertTrue(comments.stream().anyMatch(c -> "Local listing".equals(c.content())));
        transport.assertParity(
                partnerOfBForA(), RemoteNewsRoutes.LIST_COMMENTS.at(news2.id()), null, CommentResponse.class);
    }

    @Test
    @Order(61)
    void createFederatedCommentLocal() {
        var created = service.createFederatedComment(
                stationB.id(), stationA.uid(), news2.id(), memberOfB(), null, "Federated hello");
        assertNotNull(created);
        assertEquals("Federated hello", created.content());
    }

    @Test
    @Order(62)
    void updateFederatedCommentLocal() {
        var comment =
                service.createFederatedComment(stationB.id(), stationA.uid(), news2.id(), memberOfB(), null, "Before");
        var updated = service.updateFederatedComment(stationB.id(), stationA.uid(), comment.id(), memberOfB(), "After");
        assertEquals("After", updated.content());
    }

    @Test
    @Order(63)
    void updateFederatedCommentLocalRejectsForeignAuthor() {
        var comment = writeLocally(news2.id(), "Mine");
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.updateFederatedComment(
                        stationB.id(), stationA.uid(), comment.id(), memberOfB(), "Hijacked"));
        assertEquals(NewsRefusal.REMOTE_NEWS_COMMENT_NOT_YOURS_TO_EDIT, refused.refusal());
    }

    @Test
    @Order(64)
    void deleteFederatedCommentLocal() {
        var comment = service.createFederatedComment(
                stationB.id(), stationA.uid(), news2.id(), memberOfB(), null, "Disposable");
        service.deleteFederatedComment(stationB.id(), stationA.uid(), comment.id(), memberOfB());
        var remaining = comments.findById(CommentEntityType.NEWS, comment.id());
        assertTrue(remaining.isEmpty() || remaining.get().deleted());
    }

    @Test
    @Order(65)
    void deleteFederatedCommentLocalRejectsForeignAuthor() {
        var comment = writeLocally(news2.id(), "Protected");
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.deleteFederatedComment(stationB.id(), stationA.uid(), comment.id(), memberOfB()));
        assertEquals(NewsRefusal.REMOTE_NEWS_COMMENT_NOT_YOURS_TO_DELETE, refused.refusal());
    }

    /**
     * A partner on this instance used to read and write comments on any article of the station it
     * is paired with, shared or not, while a partner on another instance was refused.
     */
    @Test
    @Order(67)
    void commentsOnAnArticleNotSharedWithAPartnerHereAreRefused() {
        service.removeShare(news1.id());
        var listing = assertThrows(
                RefusalResponse.class, () -> service.listFederatedComments(stationB.id(), stationA.uid(), news1.id()));
        assertEquals(NewsRefusal.NEWS_NOT_SHARED_WITH_PARTNER, listing.refusal());
        assertThrows(
                RefusalResponse.class,
                () -> service.createFederatedComment(
                        stationB.id(), stationA.uid(), news1.id(), memberOfB(), null, "Uninvited"));
    }

    /**
     * An article shared with specific partners names the serving station's own partner rows. A
     * partner on this instance used to be looked up by its own row instead and never saw such an
     * article.
     */
    @Test
    @Order(68)
    void anArticleSharedWithSpecificPartnersReachesAPartnerHere() {
        var rowOfAForB = federationRepo
                .findPartnerByStationAndRemoteUid(stationA.id(), stationB.uid())
                .orElseThrow();
        service.setShare(news1.id(), ShareScope.SPECIFIC, NewsVisibilityRole.MEMBER, List.of(rowOfAForB.id()));

        assertTrue(service.browseFederatedNews(stationB.id()).stream()
                .anyMatch(i -> i.news().id() == news1.id()));
        assertEquals(
                "News One",
                service.getFederatedNews(stationB.id(), stationA.uid(), news1.id())
                        .title());
        transport.assertParity(partnerOfBForA(), RemoteNewsRoutes.LIST_NEWS.at(), null, RemoteNewsSummary.class);
        transport.assertParity(
                partnerOfBForA(), RemoteNewsRoutes.GET_NEWS.at(news1.id()), null, RemoteNewsDetail.class);

        var otherRow = federationRepo
                .findPartnerByStationAndRemoteUid(stationA.id(), stationC.uid())
                .orElseThrow();
        service.setShare(news1.id(), ShareScope.SPECIFIC, NewsVisibilityRole.MEMBER, List.of(otherRow.id()));
        assertTrue(service.browseFederatedNews(stationB.id()).stream()
                .noneMatch(i -> i.news().id() == news1.id()));

        var rowOfBForA = partnerOfBForA();
        service.setShare(news1.id(), ShareScope.SPECIFIC, NewsVisibilityRole.MEMBER, List.of(rowOfBForA.id()));
        assertTrue(
                service.browseFederatedNews(stationB.id()).stream()
                        .noneMatch(i -> i.news().id() == news1.id()),
                "the asking station's own row is not a target the sharing station ever chose");
        service.removeShare(news1.id());
    }

    @Test
    @Order(66)
    void federatedCommentsRejectUnknownPartner() {
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.listFederatedComments(stationB.id(), UUID.randomUUID(), news2.id()));
        assertEquals(NewsRefusal.NEWS_COMMENT_PARTNER_NOT_HERE, refused.refusal());
    }

    @Test
    @Order(70)
    void listFederatedCommentsRemote() {
        when(httpClient.getList(
                        eq("https://remote-news.example.com"),
                        pathIs("/remote/news/77/comments"),
                        any(),
                        eq(stationA.id()),
                        eq(CommentResponse.class)))
                .thenReturn(List.of(remoteComment("Remote listed")));

        var comments = service.listFederatedComments(stationA.id(), stationC.uid(), 77);
        assertEquals(1, comments.size());
        assertEquals("Remote listed", comments.getFirst().content());
    }

    @Test
    @Order(71)
    void createFederatedCommentRemote() {
        when(httpClient.post(
                        eq("https://remote-news.example.com"),
                        pathIs("/remote/news/77/comments"),
                        any(),
                        any(),
                        eq(stationA.id()),
                        eq(CommentResponse.class)))
                .thenReturn(remoteComment("Remote created"));

        var created =
                service.createFederatedComment(stationA.id(), stationC.uid(), 77, federatedAuthor(), null, "Hello");
        assertEquals("Remote created", created.content());
    }

    @Test
    @Order(72)
    void createFederatedCommentRemoteFailurePropagates() {
        when(httpClient.post(
                        eq("https://remote-news.example.com"),
                        pathIs("/remote/news/78/comments"),
                        any(),
                        any(),
                        eq(stationA.id()),
                        eq(CommentResponse.class)))
                .thenReturn(null);

        assertThrows(
                RefusalResponse.class,
                () -> service.createFederatedComment(
                        stationA.id(), stationC.uid(), 78, federatedAuthor(), null, "Hello"));
    }

    @Test
    @Order(73)
    void updateFederatedCommentRemote() {
        when(httpClient.put(
                        eq("https://remote-news.example.com"),
                        pathIs("/remote/news/comments/55"),
                        any(),
                        any(),
                        eq(stationA.id()),
                        eq(CommentResponse.class)))
                .thenReturn(remoteComment("Remote updated"));

        var updated = service.updateFederatedComment(stationA.id(), stationC.uid(), 55, federatedAuthor(), "New text");
        assertEquals("Remote updated", updated.content());
    }

    @Test
    @Order(74)
    void updateFederatedCommentRemoteFailurePropagates() {
        when(httpClient.put(
                        eq("https://remote-news.example.com"),
                        pathIs("/remote/news/comments/56"),
                        any(),
                        any(),
                        eq(stationA.id()),
                        eq(CommentResponse.class)))
                .thenReturn(null);

        assertThrows(
                RefusalResponse.class,
                () -> service.updateFederatedComment(stationA.id(), stationC.uid(), 56, federatedAuthor(), "New"));
    }

    /** The deletion names the member it is made for, which the partner checks the comment against. */
    @Test
    @Order(75)
    void deleteFederatedCommentRemote() {
        when(httpClient.delete(
                        eq("https://remote-news.example.com"),
                        pathIs("/remote/news/comments/57"),
                        eq(new RemoteNewsRoutes.RemoteNewsCommentDeleteRequest(REMOTE_MEMBER_1)),
                        any(),
                        eq(stationA.id())))
                .thenReturn(true);

        assertDoesNotThrow(() -> service.deleteFederatedComment(stationA.id(), stationC.uid(), 57, federatedAuthor()));
    }

    @Test
    @Order(76)
    void deleteFederatedCommentRemoteFailurePropagates() {
        when(httpClient.delete(
                        eq("https://remote-news.example.com"),
                        pathIs("/remote/news/comments/58"),
                        any(),
                        any(),
                        eq(stationA.id())))
                .thenReturn(false);

        assertThrows(
                RefusalResponse.class,
                () -> service.deleteFederatedComment(stationA.id(), stationC.uid(), 58, federatedAuthor()));
    }

    @Test
    @Order(77)
    void federatedCommentAuthorRecord() {
        var author = federatedAuthor();
        assertEquals(REMOTE_MEMBER_1, author.memberUid());
        assertEquals("Alice Smith", author.displayName());
        assertNotNull(author.identity());
    }

    @Test
    @Order(80)
    void newsSharedWithAFederationGroupReachesItsMembersAsTheyComeAndGo() {
        var groups = new GroupFixture(stationRepo, clusterRepo);
        var owner = stationRepo.create("NewsFedGroupOwner " + UUID.randomUUID());
        var member = stationRepo.create("NewsFedGroupMember " + UUID.randomUUID());
        var later = stationRepo.create("NewsFedGroupLater " + UUID.randomUUID());
        var excluded = stationRepo.create("NewsFedGroupExcluded " + UUID.randomUUID());
        var stranger = stationRepo.create("NewsFedGroupStranger " + UUID.randomUUID());
        var groupUid = groups.groupOf(owner, member, excluded);
        groups.exclude(groupUid, owner, excluded, true);
        var foreign = groups.groupOf(stranger);
        var news = newsRepo.create(owner.id(), "Kreisnachricht", "# Kreis", "<h1>Kreis</h1>", localAuthor());

        var share = service.setShare(
                owner.id(), news.id(), ShareScope.SPECIFIC, NewsVisibilityRole.MEMBER, List.of(), List.of(groupUid));

        assertEquals(List.of(groupUid), service.findShareGroups(share.id()));
        assertEquals(
                List.of(groupUid),
                servedNews(owner, member, news.id()).orElseThrow().viaGroups());
        assertEquals(
                List.of(groupUid),
                service.serveNews(servingTo(owner, member), news.id()).viaGroups());
        assertTrue(servedNews(owner, excluded, news.id()).isEmpty());
        assertEquals(
                List.of(groupUid),
                service.browseFederatedNews(member.id()).stream()
                        .filter(item -> item.news().id() == news.id())
                        .findFirst()
                        .orElseThrow()
                        .news()
                        .viaGroups());
        assertEquals(
                List.of(groupUid),
                service.getFederatedNews(member.id(), owner.uid(), news.id()).viaGroups());

        groups.join(groupUid, owner, later);
        assertTrue(servedNews(owner, later, news.id()).isPresent());
        groups.leave(groupUid, member);
        assertTrue(servedNews(owner, member, news.id()).isEmpty());

        var refusal = assertThrows(
                RefusalResponse.class,
                () -> service.setShare(
                        owner.id(),
                        news.id(),
                        ShareScope.SPECIFIC,
                        NewsVisibilityRole.MEMBER,
                        List.of(),
                        List.of(foreign)));
        assertEquals(FederationRefusal.SHARE_GROUP_NOT_JOINED, refusal.refusal());
    }

    private static ServingPartner servingTo(Station owner, Station reader) {
        return new ServingPartner(
                federationRepo
                        .findPartnerByStationAndRemoteUid(owner.id(), reader.uid())
                        .orElseThrow(),
                reader.uid());
    }

    private static Optional<RemoteNewsSummary> servedNews(Station owner, Station reader, int newsId) {
        if (federationRepo
                .findPartnerByStationAndRemoteUid(owner.id(), reader.uid())
                .isEmpty()) return Optional.empty();
        return service.serveNewsList(servingTo(owner, reader)).stream()
                .filter(summary -> summary.id() == newsId)
                .findFirst();
    }

    private static MemberIdentity localAuthor() {
        return stationMemberRepo.resolveIdentity(memberA.id());
    }

    private static Comment writeLocally(int newsId, String content) {
        var target = comments.target(CommentEntityType.NEWS, newsId).orElseThrow();
        return comments.createOn(
                target, CommentWriter.local(localAuthor(), "Alice"), new NewComment(null, null, content));
    }

    private static FederatedCommentAuthor federatedAuthor() {
        return new FederatedCommentAuthor(localAuthor(), REMOTE_MEMBER_1, "Alice Smith");
    }

    private static FederatedCommentAuthor memberOfB() {
        return new FederatedCommentAuthor(
                new MemberIdentity(stationB.uid(), REMOTE_MEMBER_2), REMOTE_MEMBER_2, "Bea Partner");
    }

    private static FederationPartner partnerOfBForA() {
        return federationRepo
                .findPartnerByStationAndRemoteUid(stationB.id(), stationA.uid())
                .orElseThrow();
    }

    private static CommentResponse remoteComment(String content) {
        return new CommentResponse(1, 77, null, null, null, null, "Remote Author", content, false, null, null, null);
    }
}
