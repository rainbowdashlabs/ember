/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.federation.FederationTestContracts;
import dev.chojo.ember.feature.federation.FederationTestTransport;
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
import dev.chojo.ember.feature.media.MediaLayoutFixtures;
import dev.chojo.ember.feature.media.service.ImageVariants;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.route.RemoteQuizRoutes;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.storage.backend.StorageBackendResolver;
import dev.chojo.ember.feature.storage.backend.local.LocalStorageBackend;
import dev.chojo.ember.feature.storage.service.StorageQuotaService;
import dev.chojo.ember.feature.storage.service.StorageService;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.chojo.ember.feature.federation.FederationTestContracts.pathIs;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class QuizFederationServiceTest extends RepositoryTestBase {
    private static QuizFederationService service;
    private static QuizCatalogService catalogService;
    private static QuizQuestionService questionService;
    private static FederationRepository federationRepo;
    private static FederationService federationService;
    private static FederationHttpClient httpClient;
    private static FederationTestTransport transport;
    private static QuizQuestionImageService imageService;
    private static QuizQuestionPictureService pictureService;
    private static QuizPictureFederationService pictureFederation;
    private static FederationEntityResolver resolver;
    private static Station station;
    private static Station localPartner;
    private static Station remotePartner;

    @BeforeAll
    static void setup() {
        federationRepo = new FederationRepository();
        federationService = TestFederationServices.of(federationRepo, stationRepo);
        httpClient = mock(FederationHttpClient.class);
        when(httpClient.canSign(anyInt())).thenReturn(true);
        transport = new FederationTestTransport(httpClient, federationRepo, stationRepo);
        questionService = new QuizQuestionService(quizCatalogRepo, quizQuestionPictureRepo);
        catalogService = new QuizCatalogService(quizCatalogRepo);
        LocalStorageBackend backend;
        try {
            backend = new LocalStorageBackend(Files.createTempDirectory("quiz-federation-pictures"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        var images = new ImageVariants(new StorageService(new StorageBackendResolver(backend), backend));
        imageService = new QuizQuestionImageService(images, stationRepo);
        pictureService = new QuizQuestionPictureService(quizQuestionPictureRepo, images, stationRepo);
        var shares = new QuizCatalogShareChecks(catalogService, federationRepo);
        resolver = new FederationEntityResolver(federationRepo);
        pictureFederation = new QuizPictureFederationService(
                shares, questionService, imageService, pictureService, transport.transport());
        service = new QuizFederationService(
                catalogService,
                questionService,
                federationService,
                federationRepo,
                stationRepo,
                new FederationFanout(new TaskScheduler()),
                resolver,
                transport.transport(),
                shares,
                pictureService,
                pictureFederation,
                new QuizArchivePictures(
                        new QuizImportStaging(Path.of("build", "quiz-import-staging-test"), Clock.systemUTC()),
                        imageService,
                        pictureService,
                        mock(StorageQuotaService.class),
                        new Api()),
                new ShareGroupTargets());
        transport.serve(service, pictureFederation);

        station = stationRepo.create("QuizFedStation");
        localPartner = stationRepo.create("QuizFedStationLocal");
        remotePartner = stationRepo.create("QuizFedStationRemote");

        federationService.acceptInvite(
                station.id(),
                localPartner.id(),
                federationService.encodePublicKey(federationService.generateKeyPair()),
                null,
                null);
        federationService.acceptInvite(
                station.id(),
                remotePartner.id(),
                federationService.encodePublicKey(federationService.generateKeyPair()),
                "https://remote-quiz.example.com",
                null);
        FederationTestContracts.storeCurrentContractOnRemotePartners(federationService, federationRepo, station.id());
    }

    @AfterAll
    static void cleanup() {
        for (var s : List.of(station, localPartner, remotePartner)) {
            for (var partner : federationService.findPartners(s.id())) federationRepo.deletePartner(partner.id());
            stationRepo.delete(s.id());
        }
    }

    @Test
    @Order(1)
    void browseSharedQuizWithoutSharesIsEmpty() {
        assertTrue(service.browseSharedQuiz(station.id()).isEmpty());
        assertTrue(service.browseSharedCatalogs(station.id()).isEmpty());
    }

    @Test
    @Order(2)
    void browseSharedQuizListsPartnerCatalogs() {
        var catalog = quizCatalogRepo.create(
                localPartner.id(), "FedCatalog", "Federated catalog", false, CatalogMetadata.none(), null);
        var share = federationRepo.createQuizShare(localPartner.id(), catalog.id(), ShareScope.ALL_PARTNERS);

        assertTrue(service.browseSharedQuiz(station.id()).stream().anyMatch(s -> s.id() == catalog.id()));

        federationRepo.deleteQuizShare(share.id(), localPartner.id());
        quizCatalogRepo.delete(catalog.id());
    }

    @Test
    @Order(3)
    void browseSharedCatalogsResolvesStationName() {
        var catalog = quizCatalogRepo.create(
                localPartner.id(), "FedNamed", "Federated catalog", false, CatalogMetadata.none(), null);
        var share = federationRepo.createQuizShare(localPartner.id(), catalog.id(), ShareScope.ALL_PARTNERS);

        var entry = service.browseSharedCatalogs(station.id()).stream()
                .filter(s -> s.id() == catalog.id())
                .findFirst();
        assertTrue(entry.isPresent());
        assertEquals(localPartner.name(), entry.get().stationName());
        assertEquals(localPartner.uid().toString(), entry.get().stationUid());

        federationRepo.deleteQuizShare(share.id(), localPartner.id());
        quizCatalogRepo.delete(catalog.id());
    }

    @Test
    @Order(10)
    void getFederatedQuizCatalogFromLocalPartner() {
        var catalog = quizCatalogRepo.create(
                localPartner.id(), "FedDetail", "Detailed catalog", false, CatalogMetadata.none(), null);
        var question = quizCatalogRepo.createQuestion(
                catalog.id(),
                null,
                QuizQuestionType.TRUE_FALSE,
                "FedQ1",
                "desc",
                null,
                2.0,
                false,
                "{\"correctAnswer\":true}",
                0);
        var share = federationRepo.createQuizShare(localPartner.id(), catalog.id(), ShareScope.ALL_PARTNERS);

        var result = service.getFederatedQuizCatalog(station.id(), localPartner.uid(), catalog.id());
        assertNotNull(result.catalog());
        assertNotNull(result.categories());
        assertEquals(1, result.questions().size());
        var asking = federationRepo
                .findPartnerByStationAndRemoteUid(station.id(), localPartner.uid())
                .orElseThrow();
        transport.assertParity(
                asking,
                RemoteQuizRoutes.GET_CATALOG.at(catalog.id()),
                null,
                RemoteQuizRoutes.RemoteCatalogDetail.class);
        transport.assertParity(
                asking, RemoteQuizRoutes.BROWSE_CATALOGS.at(), null, RemoteQuizRoutes.RemoteCatalogSummary.class);

        federationRepo.deleteQuizShare(share.id(), localPartner.id());
        quizCatalogRepo.deleteQuestion(question.id());
        quizCatalogRepo.delete(catalog.id());
    }

    @Test
    @Order(11)
    void getFederatedQuizCatalogRejectsForeignCatalog() {
        var catalog = quizCatalogRepo.create(
                station.id(), "LocalOnly", "Not on the partner", false, CatalogMetadata.none(), null);
        var share = federationRepo.createQuizShare(station.id(), catalog.id(), ShareScope.ALL_PARTNERS);
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.getFederatedQuizCatalog(station.id(), localPartner.uid(), catalog.id()));
        assertEquals(QuizRefusal.REMOTE_QUIZ_CATALOG_NOT_SHARED, refused.refusal());
        federationRepo.deleteQuizShare(share.id(), station.id());
        quizCatalogRepo.delete(catalog.id());
    }

    /**
     * A partner on this instance used to read any catalog of the station it is paired with, shared
     * or not, while a partner on another instance was refused. Both are refused now.
     */
    @Test
    @Order(12)
    void anUnsharedCatalogOfAPartnerHereIsRefusedLikeOneElsewhere() {
        var catalog = quizCatalogRepo.create(
                localPartner.id(), "NotShared", "Never shared", false, CatalogMetadata.none(), null);
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.getFederatedQuizCatalog(station.id(), localPartner.uid(), catalog.id()));
        assertEquals(QuizRefusal.REMOTE_QUIZ_CATALOG_NOT_SHARED, refused.refusal());
        quizCatalogRepo.delete(catalog.id());
    }

    /**
     * A partner gets a picture only of a question in a catalog shared with it: one of an unshared
     * catalog and one named through a shared catalog it does not belong to are refused alike.
     */
    @Test
    @Order(12)
    void aPictureIsHandedOutOnlyThroughTheSharedCatalogItBelongsTo() throws IOException {
        var hidden =
                quizCatalogRepo.create(localPartner.id(), "HiddenPictures", "", false, CatalogMetadata.none(), null);
        var shown = quizCatalogRepo.create(localPartner.id(), "ShownPictures", "", false, CatalogMetadata.none(), null);
        var question = quizCatalogRepo.createQuestion(
                hidden.id(),
                null,
                QuizQuestionType.TRUE_FALSE,
                "Hidden",
                "",
                null,
                1.0,
                false,
                "{\"correctAnswer\":true}",
                0);
        var picture =
                pictureService.add(localPartner.id(), question.id(), MediaLayoutFixtures.picture("picture.webp"), 0);
        var share = federationRepo.createQuizShare(localPartner.id(), shown.id(), ShareScope.ALL_PARTNERS);
        var partner = resolver.requireActivePartner(station.id(), localPartner.uid());

        var unshared = assertThrows(
                RefusalResponse.class, () -> pictureFederation.fetchPicture(partner, hidden.id(), picture.key()));
        var otherCatalog = assertThrows(
                RefusalResponse.class, () -> pictureFederation.fetchPicture(partner, shown.id(), picture.key()));
        var mainOfOtherCatalog = assertThrows(
                RefusalResponse.class, () -> pictureFederation.fetchQuestionImage(partner, shown.id(), question.id()));

        assertEquals(QuizRefusal.REMOTE_QUIZ_PICTURE_NOT_SHARED, unshared.refusal());
        assertEquals(QuizRefusal.REMOTE_QUIZ_PICTURE_NOT_SHARED, otherCatalog.refusal());
        assertEquals(QuizRefusal.REMOTE_QUIZ_PICTURE_NOT_SHARED, mainOfOtherCatalog.refusal());
        federationRepo.deleteQuizShare(share.id(), localPartner.id());
        quizCatalogRepo.delete(hidden.id());
        quizCatalogRepo.delete(shown.id());
    }

    /**
     * A share that names another station's catalog shows nothing, which only the partner on
     * another instance used to be protected by.
     */
    @Test
    @Order(13)
    void aShareNamingAnotherStationsCatalogShowsNothing() {
        var foreign = quizCatalogRepo.create(
                station.id(), "Foreign", "Owned by the asker", false, CatalogMetadata.none(), null);
        var share = federationRepo.createQuizShare(localPartner.id(), foreign.id(), ShareScope.ALL_PARTNERS);

        assertTrue(service.browseSharedQuiz(station.id()).stream().noneMatch(item -> item.id() == foreign.id()));
        assertThrows(
                RefusalResponse.class,
                () -> service.getFederatedQuizCatalog(station.id(), localPartner.uid(), foreign.id()));

        federationRepo.deleteQuizShare(share.id(), localPartner.id());
        quizCatalogRepo.delete(foreign.id());
    }

    @Test
    @Order(20)
    void copyQuizCatalogClonesCategoriesAndQuestions() {
        var source = quizCatalogRepo.create(
                localPartner.id(),
                "CopySrc",
                "Source for copy",
                true,
                CatalogMetadata.none(),
                new DifficultyRange(2, 4));
        var category = quizCatalogRepo.createCategory(localPartner.id(), "CopyCat", "Category to copy", 0);
        var question = quizCatalogRepo.createQuestion(
                source.id(),
                category.id(),
                QuizQuestionType.TRUE_FALSE,
                "CopyQ1",
                "desc",
                null,
                3.0,
                false,
                "{\"correctAnswer\":true}",
                0,
                QuizQuestionSource.AI_GENERATED_VERIFIED);

        quizCatalogRepo.setQuestionDifficulty(question.id(), 6);
        var share = federationRepo.createQuizShare(localPartner.id(), source.id(), ShareScope.ALL_PARTNERS);

        var copied = service.copyFederatedCatalog(station.id(), localPartner.uid(), source.id());
        federationRepo.deleteQuizShare(share.id(), localPartner.id());
        assertEquals("CopySrc", copied.name());
        assertEquals(new DifficultyRange(2, 4), copied.aiDifficulty());
        assertNotEquals(source.id(), copied.id());

        var copiedQuestions = questionService.findQuestions(copied.id());
        assertEquals(1, copiedQuestions.size());
        assertEquals("CopyQ1", copiedQuestions.getFirst().title());
        assertEquals(6, copiedQuestions.getFirst().difficulty());
        assertEquals(
                QuizQuestionSource.AI_GENERATED_VERIFIED,
                copiedQuestions.getFirst().source());

        var targetCategories = catalogService.findCategories(station.id());
        var copiedCategory = targetCategories.stream()
                .filter(c -> "CopyCat".equals(c.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("category was not copied into the target station"));
        assertNotEquals(category.id(), copiedCategory.id());
        assertEquals(
                copiedCategory.id(),
                copiedQuestions.getFirst().categoryId(),
                "the copied question must point at the copied category, not the source station's");

        for (var q : copiedQuestions) quizCatalogRepo.deleteQuestion(q.id());
        quizCatalogRepo.deleteCategory(copiedCategory.id());
        quizCatalogRepo.delete(copied.id());
        quizCatalogRepo.deleteQuestion(question.id());
        quizCatalogRepo.deleteCategory(category.id());
        quizCatalogRepo.delete(source.id());
    }

    /**
     * A copied question brings its main picture and its further pictures, each further picture under a
     * key of its own, so the copy never shares a key with its source.
     */
    @Test
    @Order(19)
    void copyQuizCatalogBringsThePicturesUnderNewKeys() throws IOException {
        var source = quizCatalogRepo.create(localPartner.id(), "CopyPictures", "", true, CatalogMetadata.none(), null);
        var question = quizCatalogRepo.createQuestion(
                source.id(),
                null,
                QuizQuestionType.IMAGE_TEXT,
                "Was ist das?",
                "",
                "uploaded",
                1.0,
                false,
                "{\"answer\":\"Hydrant\"}",
                0);
        byte[] png = MediaLayoutFixtures.picture("picture.webp");
        imageService.store(localPartner.id(), question.id(), png, 0);
        var further = pictureService.add(localPartner.id(), question.id(), png, 0);
        var share = federationRepo.createQuizShare(localPartner.id(), source.id(), ShareScope.ALL_PARTNERS);

        var copied = service.copyFederatedCatalog(station.id(), localPartner.uid(), source.id());
        federationRepo.deleteQuizShare(share.id(), localPartner.id());

        var copiedQuestion = questionService.findQuestions(copied.id()).getFirst();
        assertTrue(imageService.exists(station.id(), copiedQuestion.id()), "the main picture came along");
        var copiedPictures = pictureService.list(copiedQuestion.id());
        assertEquals(1, copiedPictures.size(), "the further picture came along");
        assertNotEquals(further.key(), copiedPictures.getFirst().key());
        assertTrue(pictureService
                .read(station.id(), copiedPictures.getFirst().key(), 0)
                .isPresent());

        quizCatalogRepo.delete(copied.id());
        quizCatalogRepo.delete(source.id());
    }

    /**
     * A category the copied questions never reference must not be dragged into the target station,
     * otherwise importing one catalog imports the source station's whole vocabulary.
     */
    @Test
    @Order(21)
    void copyQuizCatalogLeavesUnreferencedCategoriesBehind() {
        var source = quizCatalogRepo.create(
                localPartner.id(), "CopySrc2", "Source without categories", false, CatalogMetadata.none(), null);
        var unused = quizCatalogRepo.createCategory(localPartner.id(), "UnusedCat", "Never referenced", 0);

        var share = federationRepo.createQuizShare(localPartner.id(), source.id(), ShareScope.ALL_PARTNERS);

        var copied = service.copyFederatedCatalog(station.id(), localPartner.uid(), source.id());
        federationRepo.deleteQuizShare(share.id(), localPartner.id());

        assertTrue(catalogService.findCategories(station.id()).stream().noneMatch(c -> "UnusedCat".equals(c.name())));

        quizCatalogRepo.delete(copied.id());
        quizCatalogRepo.deleteCategory(unused.id());
        quizCatalogRepo.delete(source.id());
    }

    /** A catalog the partner does not share cannot be copied by its number, and nothing is created. */
    @Test
    @Order(22)
    void anUnsharedCatalogIsNotCopied() {
        var source = quizCatalogRepo.create(localPartner.id(), "Privat", "", false, CatalogMetadata.none(), null);
        int before = catalogService.findCatalogs(station.id()).size();

        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.copyFederatedCatalog(station.id(), localPartner.uid(), source.id()));
        assertEquals(QuizRefusal.REMOTE_QUIZ_CATALOG_NOT_SHARED, refused.refusal());
        assertEquals(before, catalogService.findCatalogs(station.id()).size());

        quizCatalogRepo.delete(source.id());
    }

    /** Sharing what is already shared, or unsharing what is not, changes nothing. */
    @Test
    @Order(23)
    void sharingACatalogIsAStateNotACount() {
        var catalog = quizCatalogRepo.create(localPartner.id(), "Geteilt", "", false, CatalogMetadata.none(), null);

        service.setShared(localPartner.id(), catalog.id(), true);
        service.setShared(localPartner.id(), catalog.id(), true);
        assertEquals(List.of(catalog.id()), service.findSharedCatalogIds(localPartner.id()));

        service.setShared(localPartner.id(), catalog.id(), false);
        service.setShared(localPartner.id(), catalog.id(), false);
        assertTrue(service.findSharedCatalogIds(localPartner.id()).isEmpty());

        quizCatalogRepo.delete(catalog.id());
    }

    @Test
    @Order(30)
    void browseSharedQuizFetchesRemotePartnerCatalogs() {
        when(httpClient.getList(
                        eq("https://remote-quiz.example.com"),
                        pathIs("/remote/quiz/catalogs"),
                        any(),
                        eq(station.id()),
                        eq(RemoteQuizRoutes.RemoteCatalogSummary.class)))
                .thenReturn(List.of(new RemoteQuizRoutes.RemoteCatalogSummary(
                        99, "RemoteCatalog", "remote desc", "2026-01-01", List.of())));

        var items = service.browseSharedQuiz(station.id());
        assertTrue(items.stream().anyMatch(i -> i.name().equals("RemoteCatalog")));
        assertEquals(
                "remote desc",
                items.stream()
                        .filter(i -> i.id() == 99)
                        .findFirst()
                        .orElseThrow()
                        .description());
    }

    @Test
    @Order(31)
    void getFederatedQuizCatalogFromRemotePartner() {
        var remoteResult = new RemoteQuizRoutes.RemoteCatalogDetail(
                new QuizCatalog(88, 0, "RemoteCatalog", "desc", false, false, CatalogMetadata.none(), null, null, null),
                List.of(),
                List.of(),
                null);
        when(httpClient.get(
                        eq("https://remote-quiz.example.com"),
                        pathIs("/remote/quiz/catalogs/88"),
                        any(),
                        eq(station.id()),
                        any()))
                .thenReturn(remoteResult);

        var result = service.getFederatedQuizCatalog(station.id(), remotePartner.uid(), 88);
        assertEquals("RemoteCatalog", result.catalog().name());
    }

    @Test
    @Order(40)
    void sharedQuizItemCarriesItsParts() {
        var item = new QuizFederationService.SharedQuizItem(42, "Test Catalog", "A description", 7, 3, List.of());
        assertEquals(42, item.id());
        assertEquals("Test Catalog", item.name());
        assertEquals("A description", item.description());
        assertEquals(7, item.sourceStationId());
        assertEquals(3, item.partnerId());
    }

    @Test
    @Order(90)
    void aCatalogSharedWithPartnersAndGroupsReachesOnlyThemAndKeepsItsDefault() {
        var groups = new GroupFixture(stationRepo, clusterRepo);
        var owner = stationRepo.create("QuizGroupOwner " + UUID.randomUUID());
        var fellow = stationRepo.create("QuizGroupMember " + UUID.randomUUID());
        var later = stationRepo.create("QuizGroupLater " + UUID.randomUUID());
        var excluded = stationRepo.create("QuizGroupExcluded " + UUID.randomUUID());
        var named = stationRepo.create("QuizGroupNamed " + UUID.randomUUID());
        var outsider = stationRepo.create("QuizGroupOutsider " + UUID.randomUUID());
        for (var partner : List.of(named, outsider)) {
            federationService.acceptInvite(
                    partner.id(), owner.id(), federationService.ensureStationKey(owner.id()), null, null);
        }
        var groupUid = groups.groupOf(owner, fellow, excluded);
        groups.exclude(groupUid, owner, excluded, true);
        var catalog = quizCatalogRepo.create(owner.id(), "Kreisfragen", "", false, CatalogMetadata.none(), null);

        service.setShared(owner.id(), catalog.id(), true);
        assertEquals(
                ShareScope.ALL_PARTNERS,
                service.findSharingAudiences(owner.id()).getFirst().scope());
        assertEquals(
                List.of(),
                servedCatalog(owner, outsider, catalog.id()).orElseThrow().viaGroups());

        service.setShared(
                owner.id(),
                catalog.id(),
                true,
                ShareScope.SPECIFIC,
                List.of(rowOf(owner, named).id(), rowOf(named, owner).id()),
                List.of(groupUid));

        assertEquals(1, federationRepo.findQuizShares(owner.id()).size());
        var audience = service.findSharingAudiences(owner.id()).getFirst();
        assertEquals(List.of(rowOf(owner, named).id()), audience.partnerIds(), "another station's row is left out");
        assertEquals(List.of(groupUid), audience.groupUids());
        service.setShared(owner.id(), catalog.id(), true);
        assertEquals(audience, service.findSharingAudiences(owner.id()).getFirst(), "no scope keeps the audience");
        assertEquals(
                List.of(groupUid),
                servedCatalog(owner, fellow, catalog.id()).orElseThrow().viaGroups());
        assertEquals(
                List.of(groupUid),
                service.browseSharedCatalogs(fellow.id()).stream()
                        .filter(shared -> shared.id() == catalog.id())
                        .findFirst()
                        .orElseThrow()
                        .viaGroups());
        assertEquals(
                List.of(),
                servedCatalog(owner, named, catalog.id()).orElseThrow().viaGroups());
        assertTrue(servedCatalog(owner, outsider, catalog.id()).isEmpty());
        assertThrows(RefusalResponse.class, () -> service.serveCatalog(servingTo(owner, outsider), catalog.id()));
        assertTrue(federationRepo
                .findPartnerByStationAndRemoteUid(owner.id(), excluded.uid())
                .isEmpty());

        groups.join(groupUid, owner, later);
        assertTrue(servedCatalog(owner, later, catalog.id()).isPresent());
        groups.leave(groupUid, fellow);
        assertTrue(federationRepo
                .findPartnerByStationAndRemoteUid(owner.id(), fellow.uid())
                .isEmpty());
    }

    private static FederationPartner rowOf(Station owner, Station reader) {
        return federationRepo
                .findPartnerByStationAndRemoteUid(owner.id(), reader.uid())
                .orElseThrow();
    }

    private static ServingPartner servingTo(Station owner, Station reader) {
        return new ServingPartner(rowOf(owner, reader), reader.uid());
    }

    private static Optional<RemoteQuizRoutes.RemoteCatalogSummary> servedCatalog(
            Station owner, Station reader, int catalogId) {
        return service.serveCatalogs(servingTo(owner, reader)).stream()
                .filter(summary -> summary.id() == catalogId)
                .findFirst();
    }
}
