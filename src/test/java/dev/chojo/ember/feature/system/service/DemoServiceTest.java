/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.api.auth.ClusterUserType;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.auth.PasswordHasher;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.conf.file.elements.Database;
import dev.chojo.ember.conf.file.elements.Demo;
import dev.chojo.ember.conf.file.elements.Federation;
import dev.chojo.ember.conf.file.elements.Storage;
import dev.chojo.ember.conf.file.elements.TwoFactorSettings;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.service.AccountInviteService;
import dev.chojo.ember.feature.account.service.AuthService;
import dev.chojo.ember.feature.account.service.AvatarService;
import dev.chojo.ember.feature.accountlink.service.TestAccountLinks;
import dev.chojo.ember.feature.attendance.service.AttendanceTemplateGuards;
import dev.chojo.ember.feature.board.repository.FederatedBoardRepository;
import dev.chojo.ember.feature.board.service.BoardAttachmentService;
import dev.chojo.ember.feature.board.service.BoardService;
import dev.chojo.ember.feature.board.service.BoardTicketService;
import dev.chojo.ember.feature.board.service.FederatedBoardService;
import dev.chojo.ember.feature.checklist.repository.ChecklistRepository;
import dev.chojo.ember.feature.checklist.service.ChecklistService;
import dev.chojo.ember.feature.cluster.service.ClusterApplicationService;
import dev.chojo.ember.feature.cluster.service.ClusterAutoShareService;
import dev.chojo.ember.feature.cluster.service.ClusterContentService;
import dev.chojo.ember.feature.content.service.CellDescriptions;
import dev.chojo.ember.feature.equipment.repository.EquipmentAvailabilityRepository;
import dev.chojo.ember.feature.equipment.repository.EquipmentNeedRepository;
import dev.chojo.ember.feature.equipment.service.EquipmentAvailabilityService;
import dev.chojo.ember.feature.events.entity.AppointmentField;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.feature.events.repository.EventAttachmentRepository;
import dev.chojo.ember.feature.events.repository.EventFederationRepository;
import dev.chojo.ember.feature.events.repository.EventFieldRepository;
import dev.chojo.ember.feature.events.repository.EventGroupRegistrationRepository;
import dev.chojo.ember.feature.events.repository.EventGroupRepository;
import dev.chojo.ember.feature.events.repository.EventGroupSettingsRepository;
import dev.chojo.ember.feature.events.repository.EventRegistrationFieldRepository;
import dev.chojo.ember.feature.events.repository.EventTemplateRepository;
import dev.chojo.ember.feature.events.repository.PartnerAnswerRepository;
import dev.chojo.ember.feature.events.repository.RegistrationQueueRepository;
import dev.chojo.ember.feature.events.service.EventAttachmentService;
import dev.chojo.ember.feature.events.service.EventCategoryService;
import dev.chojo.ember.feature.events.service.EventFieldService;
import dev.chojo.ember.feature.events.service.EventGroupPartFactory;
import dev.chojo.ember.feature.events.service.EventGroupQuestionService;
import dev.chojo.ember.feature.events.service.EventGroupRegistrationService;
import dev.chojo.ember.feature.events.service.EventGroupService;
import dev.chojo.ember.feature.events.service.EventGroupSettingsService;
import dev.chojo.ember.feature.events.service.EventRegistrationFieldService;
import dev.chojo.ember.feature.events.service.EventTemplateService;
import dev.chojo.ember.feature.events.service.PartnerQuestionService;
import dev.chojo.ember.feature.federation.FederationTestTransport;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.repository.InventoryShareRepository;
import dev.chojo.ember.feature.federation.repository.LendingRepository;
import dev.chojo.ember.feature.federation.service.FederationContractRefreshService;
import dev.chojo.ember.feature.federation.service.FederationEntityResolver;
import dev.chojo.ember.feature.federation.service.FederationFanout;
import dev.chojo.ember.feature.federation.service.FederationHttpClient;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federation.service.InventoryShareService;
import dev.chojo.ember.feature.federation.service.LendingService;
import dev.chojo.ember.feature.federation.service.OutboundHttp;
import dev.chojo.ember.feature.federation.service.RemoteUrlValidator;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.service.GroupFixture;
import dev.chojo.ember.feature.federationgroup.transport.GroupDeparture;
import dev.chojo.ember.feature.feed.entity.StationFeedLevel;
import dev.chojo.ember.feature.feed.repository.StationCalendarFeedRepository;
import dev.chojo.ember.feature.feed.service.FeedCategoryFilter;
import dev.chojo.ember.feature.feed.service.FeedTokenService;
import dev.chojo.ember.feature.feed.service.StationCalendarFeedService;
import dev.chojo.ember.feature.finance.entity.ClaimState;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceOnboardingRepository;
import dev.chojo.ember.feature.finance.repository.FinancePartnerRepository;
import dev.chojo.ember.feature.finance.repository.FinanceShareRepository;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository;
import dev.chojo.ember.feature.finance.service.FinanceOnboardingService;
import dev.chojo.ember.feature.finance.service.ReimbursementHandlers;
import dev.chojo.ember.feature.form.entity.Form;
import dev.chojo.ember.feature.form.entity.FormPurpose;
import dev.chojo.ember.feature.generator.service.EventRequirementService;
import dev.chojo.ember.feature.inventory.entity.ItemCustody;
import dev.chojo.ember.feature.inventory.entity.ItemPresentation;
import dev.chojo.ember.feature.inventory.repository.InventorySearchRepository;
import dev.chojo.ember.feature.inventory.repository.InventorySetRepository;
import dev.chojo.ember.feature.inventory.service.InventoryContainerService;
import dev.chojo.ember.feature.inventory.service.InventoryFieldDefinitionService;
import dev.chojo.ember.feature.inventory.service.InventoryPictureService;
import dev.chojo.ember.feature.inventory.service.InventorySearchService;
import dev.chojo.ember.feature.inventory.service.InventoryService;
import dev.chojo.ember.feature.inventory.service.InventorySetService;
import dev.chojo.ember.feature.inventory.service.ItemDefectService;
import dev.chojo.ember.feature.inventory.service.ProcurementService;
import dev.chojo.ember.feature.knowledgebase.service.KbAccessService;
import dev.chojo.ember.feature.knowledgebase.service.KbAuthorNameService;
import dev.chojo.ember.feature.knowledgebase.service.KbContentService;
import dev.chojo.ember.feature.knowledgebase.service.KbFileStorageService;
import dev.chojo.ember.feature.knowledgebase.service.KbLinkMetadataService;
import dev.chojo.ember.feature.knowledgebase.service.KbPdfExportService;
import dev.chojo.ember.feature.knowledgebase.service.KbPresentationService;
import dev.chojo.ember.feature.knowledgebase.service.KbSearchService;
import dev.chojo.ember.feature.knowledgebase.service.KbTrashService;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseFederationService;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseService;
import dev.chojo.ember.feature.knowledgebase.service.TextCompressionPolicy;
import dev.chojo.ember.feature.lostandfound.service.LostAndFoundImageService;
import dev.chojo.ember.feature.lostandfound.service.LostAndFoundService;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.maps.entity.GeocodingProvider;
import dev.chojo.ember.feature.maps.entity.MapsGeocodingConfig;
import dev.chojo.ember.feature.maps.service.MapsConfigService;
import dev.chojo.ember.feature.media.MediaTestSupport;
import dev.chojo.ember.feature.media.service.ImageVariants;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.media.service.MediaReferenceRegistry;
import dev.chojo.ember.feature.media.service.MediaStorageService;
import dev.chojo.ember.feature.members.repository.MemberGroupSetRepository;
import dev.chojo.ember.feature.members.repository.StationFieldSetRepository;
import dev.chojo.ember.feature.members.service.FieldReader;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.members.service.StationMemberInviteService;
import dev.chojo.ember.feature.members.service.UserTagService;
import dev.chojo.ember.feature.news.repository.NewsAttachmentRepository;
import dev.chojo.ember.feature.news.repository.NewsFederationRepository;
import dev.chojo.ember.feature.news.service.NewsAttachmentService;
import dev.chojo.ember.feature.news.service.NewsFederationService;
import dev.chojo.ember.feature.notifications.entity.HiddenNotifications;
import dev.chojo.ember.feature.notifications.entity.Recipient;
import dev.chojo.ember.feature.notifications.service.Notifier;
import dev.chojo.ember.feature.page.entity.PageVisibility;
import dev.chojo.ember.feature.page.service.PageService;
import dev.chojo.ember.feature.procedure.service.DocumentStepSigning;
import dev.chojo.ember.feature.procedure.service.ProcedureService;
import dev.chojo.ember.feature.procedure.service.SuitableDocuments;
import dev.chojo.ember.feature.protocol.service.TestProtocolService;
import dev.chojo.ember.feature.question.QuestionValues;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.service.QuizAnswerGrader;
import dev.chojo.ember.feature.quiz.service.QuizAttemptService;
import dev.chojo.ember.feature.quiz.service.QuizCatalogService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionImageService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionPictureService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionSelector;
import dev.chojo.ember.feature.quiz.service.QuizQuestionService;
import dev.chojo.ember.feature.quiz.service.QuizService;
import dev.chojo.ember.feature.quiz.service.QuizTestService;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.feature.station.service.StationService;
import dev.chojo.ember.feature.storage.backend.StorageBackendResolver;
import dev.chojo.ember.feature.storage.service.PdfCompressor;
import dev.chojo.ember.feature.storage.service.PresentationCompressor;
import dev.chojo.ember.feature.storage.service.StorageQuotaService;
import dev.chojo.ember.feature.storage.service.StorageService;
import dev.chojo.ember.feature.twofactor.repository.TwoFactorRepository;
import dev.chojo.ember.feature.twofactor.service.TotpService;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.util.TestEventFederation;
import dev.chojo.ember.util.TestFederationServices;
import dev.chojo.ember.util.TestStationKeys;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class DemoServiceTest extends DemoTestBase {

    private static final ZoneId STATION_ZONE = ZoneId.of("Europe/Berlin");

    /**
     * Half past midnight at the demo stations, when the server's UTC clock still reads yesterday. The
     * whole demo is seeded at this moment, because it is the one where asking the server for today
     * puts today's appointments on the wrong day.
     */
    private static final Instant JUST_AFTER_MIDNIGHT =
            LocalDate.now(STATION_ZONE).atTime(0, 30).atZone(STATION_ZONE).toInstant();

    private static DemoService demoService;
    private static QuizQuestionImageService quizImageService;
    private static FinanceDemo finance;
    private static FederationService federation;

    /**
     * Wires the demo service by hand. The two-factor seeder's TOTP service is set to run on a demo
     * instance, which is what lets it work without a configured encryption key and the same reason the
     * seeder only ever runs on one.
     */
    @BeforeAll
    static void setup() {
        var demoClock = new DemoClock(Clock.fixed(JUST_AFTER_MIDNIGHT, ZoneOffset.UTC));
        var noOpBus = new DomainEventBus(Set.of());
        var passwordHasher = new PasswordHasher();
        var demoConfig = new Demo();
        var apiConfig = new Api();
        var databaseConfig = new Database();

        var federationRepo = new FederationRepository();
        var eventFederationRepo = new EventFederationRepository();
        var eventTemplateRepo = new EventTemplateRepository();
        var newsFederationRepo = new NewsFederationRepository();
        var lendingRepo = new LendingRepository();

        var federationService =
                TestFederationServices.of(federationRepo, stationRepo, TestStationKeys.store(), apiConfig);
        federation = federationService;
        finance = financeDemo(
                stationRepo.create("Demo Finance Wiring"),
                Clock.fixed(JUST_AFTER_MIDNIGHT, ZoneOffset.UTC),
                mock(EmailService.class),
                federationService,
                new FederationTestTransport(mock(FederationHttpClient.class), federationRepo, stationRepo));
        var contractRefreshRef = new AtomicReference<FederationContractRefreshService>();
        var federationHttpClient = new FederationHttpClient(
                TestStationKeys.signer(),
                stationRepo,
                new OutboundHttp(new RemoteUrlValidator(new Federation(), new Demo())),
                contractRefreshRef::get);
        contractRefreshRef.set(
                new FederationContractRefreshService(federationRepo, federationHttpClient, new TaskScheduler()));
        var federationFanout = new FederationFanout(new TaskScheduler());
        var federationEntityResolver = new FederationEntityResolver(federationRepo);
        var federationTransport = mock(FederationTransport.class);

        var eventServices = newEventServices(noOpBus);
        var newsService = newNewsService(noOpBus);
        var inventoryService = new InventoryService(
                inventoryRepo,
                artRepo,
                fieldDefinitionService,
                itemCustodyService,
                clusterRepo,
                clusterStationGroupRepo);
        var procurementService = new ProcurementService(
                procurementRepo,
                inventoryService,
                inventoryRepo,
                clusterRepo,
                itemCustodyService,
                itemMovementService,
                stationMemberRepo,
                accountRepo,
                noOpBus,
                newItemLossService());
        var eventTemplateService = new EventTemplateService(
                eventTemplateRepo, attendanceRepo, memberEligibility, new AttendanceTemplateGuards(attendanceRepo));
        var feedTokenService = new FeedTokenService(feedTokenRepo);

        var memberSvc = newStationMemberService(accountRepo, mock(AuthService.class));
        var commentService = newCommentService(noOpBus);
        var kbStorageConfig = new Storage();
        var kbBackend = localStorage();
        var kbResolver = new StorageBackendResolver(kbBackend);
        var kbStorageSvc = new StorageService(kbResolver, kbBackend);
        var kbCompression = new TextCompressionPolicy(kbStorageConfig);
        var kbFileStorage = new KbFileStorageService(kbStorageSvc, stationRepo, kbBackend, kbCompression);
        var kbSearchService = new KbSearchService(knowledgeBaseRepo, stationRepo);
        var kbContentService = new KbContentService(
                knowledgeBaseRepo, contentBlocks(), noCellDescriptions(), stationRepo, kbFileStorage, kbSearchService);
        var kbService = new KnowledgeBaseService(
                knowledgeBaseRepo,
                kbFileStorage,
                kbContentService,
                new KbAccessService(knowledgeBaseRepo, memberGroupRepo, userTagRepo, privateTags),
                new KbPresentationService(knowledgeBaseRepo, kbFileStorage, kbContentService, new TaskScheduler()),
                new KbLinkMetadataService(new OutboundHttp(new RemoteUrlValidator(new Federation(), new Demo()))),
                new PresentationCompressor(kbStorageConfig),
                new PdfCompressor(kbStorageConfig),
                new ClusterAutoShareService(clusterRepo, new FederationRepository()));
        var kbTrashService = new KbTrashService(
                knowledgeBaseRepo,
                kbFileStorage,
                kbContentService,
                kbSearchService,
                new KbAccessService(knowledgeBaseRepo, memberGroupRepo, userTagRepo, privateTags),
                new KbAuthorNameService(stationMemberRepo, accountRepo),
                pageRepo);
        var kbFederationService = new KnowledgeBaseFederationService(
                kbService,
                kbContentService,
                kbSearchService,
                federationService,
                federationRepo,
                federationTransport,
                stationRepo,
                commentService,
                eventFederationRepo,
                memberNameResolver,
                federationFanout,
                federationEntityResolver,
                mock(KbPdfExportService.class),
                new KbAccessService(knowledgeBaseRepo, memberGroupRepo, userTagRepo, privateTags),
                new ShareGroupTargets());
        var quizQuestionService = new QuizQuestionService(quizCatalogRepo, quizQuestionPictureRepo);
        var quizService = new QuizService(
                new QuizCatalogService(quizCatalogRepo),
                quizQuestionService,
                new QuizTestService(
                        quizTestRepo, new QuizQuestionSelector(quizCatalogRepo, quizTestRepo), restrictionService),
                new QuizAttemptService(quizTestRepo, quizQuestionService, new QuizAnswerGrader()));
        var protocolService = new TestProtocolService(
                testProtocolRepo,
                federationService,
                federationRepo,
                stationRepo,
                federationFanout,
                federationEntityResolver,
                federationTransport,
                new ShareGroupTargets());
        var imageVariantStorage = new StorageService(new StorageBackendResolver(kbBackend), kbBackend);
        var imageVariantWriter = new ImageVariants(imageVariantStorage);
        var avatarService = new AvatarService(imageVariantWriter);
        quizImageService = new QuizQuestionImageService(imageVariantWriter, stationRepo);
        var authService = mock(AuthService.class);
        var stationService = new StationService(
                stationRepo,
                stationMemberRepo,
                accountRepo,
                federationService,
                new StationMemberInviteService(
                        stationMemberRepo,
                        newGroupMemberships(),
                        new AccountInviteService(accountRepo, authService),
                        TestAccountLinks.service(accountRepo, stationRepo, stationMemberRepo),
                        new DomainEventBus(Set.of())),
                clusterRepo,
                new ModuleAvailability(stationRepo, clusterRepo),
                new DomainEventBus(Set.of()),
                mock(GroupDeparture.class));

        var groupService = newMemberGroupService();
        var tagService = new UserTagService(
                userTagRepo, memberGroupRepo, memberRuleRepo, newGroupMemberships(), new DomainEventBus(Set.of()));
        var memberNameResolver = new MemberNameResolver(
                newStationMemberService(accountRepo, mock(AuthService.class)),
                accountRepo,
                eventFederationRepo,
                federationRepo,
                stationRepo,
                groupService,
                tagService);
        var eventFederationService = TestEventFederation.of(new TestEventFederation.Parts(
                eventFederationRepo,
                federationService,
                federationTransport,
                federationRepo,
                stationRepo,
                eventServices.crud(),
                commentService,
                memberNameResolver,
                federationFanout,
                federationEntityResolver,
                new EventAttachmentService(new EventAttachmentRepository(), mock(MediaLibraryService.class)),
                new EventFieldService(
                        eventFieldRepo,
                        stationMemberRepo,
                        memberEligibility,
                        eventRepo,
                        attendanceRepo,
                        eventFieldRegistrationService,
                        new EventGroupRepository(),
                        occurrenceCalendar),
                occurrenceCalendar,
                mock(MediaLibraryService.class),
                new Api(),
                new EventGroupRepository(),
                eventServices.registration(),
                new PartnerQuestionService(
                        new EventRegistrationFieldRepository(), new PartnerAnswerRepository(), memberEligibility),
                mock(EventRequirementService.class)));
        var newsFederationService = new NewsFederationService(
                newsFederationRepo,
                federationService,
                federationRepo,
                stationRepo,
                newsService,
                commentService,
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
                federationFanout,
                federationEntityResolver,
                federationTransport,
                new ShareGroupTargets());
        var lendingService = new LendingService(
                lendingRepo,
                federationTransport,
                federationService,
                stationRepo,
                inventoryRepo,
                clusterRepo,
                itemCustodyService,
                borrowedGearService,
                new InventoryShareService(
                        new InventoryShareRepository(),
                        federationService,
                        inventoryRepo,
                        artRepo,
                        new ShareGroupTargets()),
                artRepo,
                lineTargetService,
                new EquipmentAvailabilityService(
                        new EquipmentAvailabilityRepository(),
                        new EquipmentNeedRepository(),
                        eventRepo,
                        occurrenceCalendar),
                noOpBus,
                new InventorySearchService(new InventorySearchRepository(), stationRepo));
        var federatedBoardService = new FederatedBoardService(federatedBoardRepo, privateTags, new ShareGroupTargets());

        var lostAndFoundService =
                new LostAndFoundService(lostAndFoundRepo, mock(Notifier.class), mock(LostAndFoundImageService.class));
        var boardService = new BoardService(boardRepo, memberSvc, groupService, tagService, privateTags);
        var boardAttachmentSvc = new BoardAttachmentService(kbStorageSvc, stationRepo, kbBackend);
        var boardTicketService = new BoardTicketService(
                boardTicketRepo,
                boardRepo,
                boardService,
                noOpBus,
                memberSvc,
                memberIdentityFactory,
                memberNameResolver,
                boardAttachmentSvc);
        var procedureService = new ProcedureService(
                procedureRepo,
                noOpBus,
                restrictionService,
                SuitableDocuments.NONE,
                mock(DocumentStepSigning.class),
                stationMemberRepo);

        var memberSeeder = new DemoMemberSeeder(
                accountRepo,
                stationMemberRepo,
                memberLookupService,
                memberGroupRepo,
                new MemberGroupSetRepository(),
                profileFieldRepo,
                profileFieldChangeRepo,
                userTagRepo,
                stationRepo,
                new StationFieldSetRepository(),
                memberRuleRepo,
                fieldCareRepo);
        var eventSeeder = new DemoEventSeeder(
                eventCategoryRepo,
                eventRegistrationRepo,
                eventFieldRepo,
                attendanceRepo,
                eventServices.crud(),
                eventTemplateService,
                eventServices.restriction(),
                new EventRegistrationFieldService(new EventRegistrationFieldRepository(), memberEligibility),
                eventServices.registration(),
                demoClock,
                new StationCalendarFeedService(
                        new StationCalendarFeedRepository(),
                        new FeedCategoryFilter(new EventCategoryService(eventCategoryRepo, restrictionService))),
                new EventCategoryService(eventCategoryRepo, restrictionService));
        var attendanceSeeder = new DemoAttendanceSeeder(attendanceRepo, stationMemberRepo, demoClock);
        var eventGroupQuestions =
                new EventGroupQuestionService(new EventRegistrationFieldRepository(), memberEligibility);
        var eventGroupRepository = new EventGroupRepository();
        var eventGroupService = new EventGroupService(
                eventGroupRepository,
                eventRepo,
                restrictionService,
                occurrenceCalendar,
                eventGroupQuestions,
                newEventFieldService());
        var eventGroupSeeder = new DemoEventGroupSeeder(
                eventGroupService,
                new EventGroupRegistrationService(
                        eventGroupRepository,
                        new EventGroupRegistrationRepository(),
                        eventRegistrationRepo,
                        eventServices.registration(),
                        noOpBus,
                        memberNameResolver,
                        eventGroupQuestions,
                        newEventGroupSignUpRules(),
                        newEventGroupQueue(eventServices.registration(), noOpBus),
                        new RegistrationQueueRepository()),
                eventGroupQuestions,
                new EventGroupPartFactory(eventServices.crud(), eventGroupService),
                new EventGroupSettingsService(
                        eventGroupService,
                        eventGroupRepository,
                        new EventGroupSettingsRepository(),
                        eventReminderRepo,
                        eventServices.fieldDefault(),
                        attendanceRepo,
                        new AttendanceTemplateGuards(attendanceRepo),
                        eventCategoryRepo,
                        eventFieldRepo),
                new EventFieldService(
                        eventFieldRepo,
                        stationMemberRepo,
                        memberEligibility,
                        eventRepo,
                        attendanceRepo,
                        eventFieldRegistrationService,
                        new EventGroupRepository(),
                        occurrenceCalendar),
                demoClock);
        var containerSvc =
                new InventoryContainerService(containerRepo, containerKindRepo, inventoryRepo, itemCustodyService);
        var fieldDefSvc = new InventoryFieldDefinitionService(fieldDefinitionRepo, artRepo, inventoryRepo);
        var inventorySeeder = new DemoInventorySeeder(
                inventoryRepo,
                artRepo,
                inventoryTagRepo,
                inventoryCheckRepo,
                accountRepo,
                containerSvc,
                fieldDefSvc,
                itemMovementService,
                procurementService,
                itemCustodyService,
                new ItemDefectService(
                        inventoryRepo,
                        itemMovementService,
                        stationService,
                        stationMemberRepo,
                        accountRepo,
                        procurementRepo,
                        new DomainEventBus(Set.of())));
        var clusterSeeder = new DemoClusterSeeder(
                accountRepo,
                passwordHasher,
                clusterService,
                clusterMemberService,
                clusterInventoryService,
                clusterProfileFieldService,
                profileFieldCore,
                clusterStationGroupService,
                new ClusterContentService(clusterRepo, stationRepo, stationMemberRepo, kbService, kbTrashService),
                new ClusterApplicationService(
                        clusterApplicationRepo, clusterRepo, stationRepo, clusterService, noOpBus),
                clusterStorageQuotaService,
                stationRepo,
                inventoryRepo,
                fieldDefSvc,
                itemCustodyService,
                itemMovementService,
                movementFlowService,
                newsService,
                eventServices.crud(),
                eventRegistrationRepo,
                newNotifier());
        var formSeeder = new DemoFormSeeder(formRepo, restrictionService);
        var notificationSeeder = new DemoNotificationSeeder(
                newNotifier(),
                inventoryRepo,
                boardService,
                boardTicketService,
                procedureService,
                lendingService,
                demoClock);
        var waitingListSeeder =
                new DemoWaitingListSeeder(waitingListRepo, memberGroupRepo, stationMemberRepo, accountRepo);
        var quizSeeder = new DemoQuizSeeder(
                quizCatalogRepo,
                quizTestRepo,
                quizService,
                quizImageService,
                new QuizQuestionPictureService(quizQuestionPictureRepo, imageVariantWriter, stationRepo));
        var kbSeeder = new DemoKnowledgeBaseSeeder(kbService, kbContentService, knowledgeBaseRepo);
        var protocolSeeder = new DemoProtocolSeeder(testProtocolRepo, demoClock);
        var avatarSeeder = new DemoAvatarSeeder(avatarService, accountRepo, storageRoot.resolve("demo-avatars"));
        var federationSeeder = new DemoFederationSeeder(
                stationRepo,
                federationService,
                kbService,
                kbFederationService,
                quizService,
                protocolService,
                eventServices.crud(),
                eventServices.category(),
                eventFederationService.shares(),
                eventFederationService.comments(),
                eventFederationRepo,
                accountRepo,
                stationMemberRepo,
                memberLookupService,
                passwordHasher,
                newsService,
                newsFederationService,
                commentService,
                memberIdentityFactory,
                demoConfig,
                apiConfig,
                demoClock,
                new FinanceOnboardingRepository());
        var equipmentSeeder = new DemoEquipmentSeeder(equipmentNeedRepo, eventRepo, inventoryRepo, artRepo);
        var inventoryPictures = new InventoryPictureService(
                imageVariantWriter, inventoryRepo, artRepo, new InventorySetRepository(), stationRepo);
        var lendingSeeder = new DemoLendingSeeder(
                lendingService,
                new InventoryShareService(
                        new InventoryShareRepository(),
                        federationService,
                        inventoryRepo,
                        artRepo,
                        new ShareGroupTargets()),
                inventoryRepo,
                artRepo,
                new InventorySetService(new InventorySetRepository(), inventoryRepo, artRepo, inventoryPictures),
                inventoryPictures,
                demoClock);
        var boardSeeder = new DemoBoardSeeder(
                boardRepo,
                boardTicketRepo,
                commentService,
                federatedBoardService,
                federationService,
                memberIdentityFactory,
                demoClock);
        var federationGroupSeeder = new DemoFederationGroupSeeder(
                new GroupFixture(stationRepo, clusterRepo).service(),
                stationRepo,
                stationMemberRepo,
                eventServices.crud(),
                eventFederationService.shares(),
                newsService,
                newsFederationService,
                boardService,
                federatedBoardService,
                demoClock);
        var procedureSeeder = new DemoProcedureSeeder(procedureRepo, restrictionService, procedureService);
        var selfCheckSeeder = new DemoSelfCheckSeeder(selfCheckRepo, inventoryRepo, itemCustodyService, demoClock);
        var demoStorageConfig = new Storage();
        var demoBackend = localStorage();
        var demoResolver = new StorageBackendResolver(demoBackend);
        var demoStorageSvc = new StorageService(demoResolver, demoBackend);
        var demoStorage = new MediaStorageService(demoStorageSvc, stationRepo, demoBackend);
        var demoMediaLibrary = new MediaLibraryService(
                mediaFileRepo,
                mediaMetaRepo,
                demoStorage,
                new ImageVariants(demoStorageSvc),
                new MediaReferenceRegistry(contentContainerRepo),
                new StorageQuotaService(storageUsageRepo, demoStorageConfig, noOpBus));
        var pageSeeder = new DemoPageSeeder(
                new PageService(
                        pageRepo,
                        contentBlocks(),
                        demoMediaLibrary,
                        new CellDescriptions(demoMediaLibrary, (stationId, pageUid) -> Optional.empty()),
                        stationMemberRepo,
                        avatarService,
                        stationRepo),
                pageRepo,
                demoMediaLibrary,
                formRepo,
                quizCatalogRepo);
        var newsSeeder = new DemoNewsSeeder(newsService, commentService, stationMemberRepo);
        var lostAndFoundSeederLocal = new DemoLostAndFoundSeeder(lostAndFoundService, demoClock);
        var checklistService = new ChecklistService(
                new ChecklistRepository(),
                stationMemberRepo,
                memberGroupRepo,
                userTagRepo,
                eventRegistrationRepo,
                privateTags,
                new FinanceDuesRepository());
        var checklistSeederLocal = new DemoChecklistSeeder(checklistService);
        var stationSeeder = new DemoStationSeeder(accountRepo, stationRepo, new FinanceOnboardingRepository());
        var mirrorStationSeeder = new DemoMirrorStationSeeder(
                stationRepo,
                stationMemberRepo,
                memberLookupService,
                accountRepo,
                federationService,
                demoConfig,
                apiConfig);
        var sessionSeeder = new DemoSessionSeeder(accountRepo);
        var settingsSeeder = new DemoSettingsSeeder(
                feedTokenService, stationRepo, applicationSettingRepo, new MapsConfigService(applicationSettingRepo));
        var setupSeeder = new DemoSetupSeeder(stationRepo);
        var freshStationSeeder = new DemoFreshStationSeeder(stationRepo, accountRepo, stationMemberRepo);
        var demoInstance = mock(Demo.class);
        when(demoInstance.dev()).thenReturn(true);
        var twoFactorSeeder = new DemoTwoFactorSeeder(
                new TwoFactorRepository(), new TotpService(new TwoFactorSettings(), demoInstance));
        var videoSeeder = new DemoVideoSeeder(
                attendanceRepo,
                inventoryRepo,
                itemMovementService,
                eventServices.crud(),
                stationMailProviderRepo,
                lostAndFoundService,
                new LostAndFoundImageService(imageVariantWriter, stationRepo),
                formRepo,
                quizTestRepo,
                new QuizTestService(
                        quizTestRepo, new QuizQuestionSelector(quizCatalogRepo, quizTestRepo), restrictionService),
                accountRepo,
                stationMemberRepo,
                itemCustodyService,
                demoClock);

        demoService = new DemoService(
                demoConfig,
                databaseConfig,
                dataSource,
                passwordHasher,
                Set.of(
                        stationSeeder,
                        memberSeeder,
                        mirrorStationSeeder,
                        eventSeeder,
                        eventGroupSeeder,
                        newsSeeder,
                        lostAndFoundSeederLocal,
                        attendanceSeeder,
                        inventorySeeder,
                        clusterSeeder,
                        formSeeder,
                        sessionSeeder,
                        waitingListSeeder,
                        quizSeeder,
                        kbSeeder,
                        protocolSeeder,
                        procedureSeeder,
                        selfCheckSeeder,
                        avatarSeeder,
                        federationSeeder,
                        settingsSeeder,
                        checklistSeederLocal,
                        boardSeeder,
                        federationGroupSeeder,
                        pageSeeder,
                        lendingSeeder,
                        finance.seeder(),
                        finance.partnerSeeder(),
                        equipmentSeeder,
                        notificationSeeder,
                        setupSeeder,
                        freshStationSeeder,
                        twoFactorSeeder,
                        videoSeeder),
                stationRepo,
                clusterRepo,
                new StorageBackendResolver(localStorage()),
                () -> memberNameResolver,
                () -> memberLookupService,
                new TaskScheduler());
    }

    /**
     * On start up the primary station's accounts are there, its setup done, before the rest is seeded in the
     * background; once that is through the data is complete and what follows the seed runs. This is the seed every
     * later check here reads: the test database cannot be wiped, so it is seeded once.
     */
    @Test
    @Order(1)
    void theAccountsComeFirstAndTheRestFollowsInTheBackground() {
        var finished = new AtomicInteger();

        var rest = demoService.seedAccountsFirst(finished::incrementAndGet);

        assertTrue(accountRepo.findByEmail("admin@ember.local").isPresent());
        var primary = stationRepo.findAll().stream()
                .filter(station -> "Jugendfeuerwehr Musterstadt".equals(station.name()))
                .findFirst()
                .orElseThrow();
        assertNotNull(primary.setupCompletedAt());

        rest.join();

        assertEquals(1, finished.get());
        assertTrue(stationRepo.findAll().size() > 1);
    }

    /**
     * Nothing that changes who is a member may run in the band that reads the roster.
     *
     * <p>Everything in {@link DemoSeeder#MODULES} runs at the same time. The waiting list ends with a
     * withdrawn applicant being deleted again, member and account both, and beside a seeder listing
     * the station's members that deletion lands between the listing and the write that follows it.
     * The write then points at somebody who is no longer there and the whole seed fails, which is
     * what it did: rarely, on whichever machine happened to interleave them that way.
     */
    @Test
    @Order(1)
    void theRosterSettlesBeforeTheParallelBand() {
        assertTrue(
                DemoSeeder.WAITING_LIST < DemoSeeder.MODULES,
                "the waiting list changes the roster, so it belongs before everything that reads it");
        var seeder = new DemoWaitingListSeeder(waitingListRepo, memberGroupRepo, stationMemberRepo, accountRepo);
        assertEquals(DemoSeeder.WAITING_LIST, seeder.order());
    }

    /**
     * The first station's giro account is shared as manager with its federation partner, which switched the
     * sharing of finances on both ways and named one member to keep its books and another to read it. Sharing again
     * leaves the one share.
     */
    @Test
    @Order(2)
    void theGiroAccountIsSharedWithThePartner() {
        var primary = stationNamed("Jugendfeuerwehr Musterstadt");
        var partner = stationNamed("JF Partnerwache");
        var giro = new FinanceAccountRepository()
                .findByStation(primary.id()).stream()
                        .filter(account -> "Girokonto".equals(account.name()))
                        .findFirst()
                        .orElseThrow();
        var shares = finance.shares().sharesOf(giro);
        assertEquals(1, shares.size());
        assertEquals(FinanceShareLevel.MANAGER, shares.getFirst().level());
        for (var row : List.of(partnerRow(primary, partner), partnerRow(partner, primary))) {
            assertTrue(federation.hasCapability(row, CapabilityType.FINANCE_SHARE, Direction.IMPORT));
            assertTrue(federation.hasCapability(row, CapabilityType.FINANCE_SHARE, Direction.EXPORT));
        }
        var shared = new FinancePartnerRepository()
                .accountsOf(partner.id()).stream()
                        .filter(account -> "Girokonto".equals(account.name()))
                        .findFirst()
                        .orElseThrow();
        assertTrue(restrictionService.restrictedTo(
                RestrictionType.FINANCE_PARTNER_ACCOUNT_BOOKKEEPERS,
                shared.id(),
                memberOf(partner, DemoFinancePartnerSeeder.PARTNER_BOOKKEEPER)));
        assertTrue(restrictionService.restrictedTo(
                RestrictionType.FINANCE_PARTNER_ACCOUNT_VIEWERS,
                shared.id(),
                memberOf(partner, DemoFinancePartnerSeeder.PARTNER_VIEWER)));

        var giroFunds = new FinanceFundRepository().findByAccount(giro.id());
        assertEquals(
                3,
                giroFunds.size(),
                "the giro account is split into the association's fund, the youth fire brigade's and the youth warden's");
        var youthFund = giroFunds.stream()
                .filter(fund -> "Jugendfeuerwehr".equals(fund.name()))
                .findFirst()
                .orElseThrow();
        var fundShares = new FinanceShareRepository().sharesOfFund(youthFund.id());
        assertEquals(1, fundShares.size());
        assertEquals(FinanceShareLevel.MANAGER, fundShares.getFirst().level());
        var youthMirror = new FinancePartnerRepository()
                .accountsOf(partner.id()).stream()
                        .filter(account -> account.name().endsWith(" · Jugendfeuerwehr"))
                        .findFirst()
                        .orElseThrow();
        var campPlans = new FinanceDuesRepository()
                .findPlans(partner.id(), List.of(), List.of(), List.of(youthMirror.id()), false);
        assertEquals(1, campPlans.size(), "the Partnerwache collects its camp into the shared youth fund");
        assertEquals(
                2, campPlans.getFirst().paidCount(), "one member paid through the share, one by a statement there");
        var copies = new FinanceClaimRepository().copiesOn(giro.id());
        assertEquals(campPlans.getFirst().entryCount(), copies.size());
        assertTrue(copies.stream().allMatch(payment -> payment.fundId() != null && payment.fundId() == youthFund.id()));
        assertEquals(
                2,
                copies.stream().filter(payment -> payment.paidCents() > 0).count(),
                "one copy paid by hand, one booked by its reference from the association's statement");
        var statementRepo = new FinanceStatementRepository();
        var lines = statementRepo.findOpen(giro.id()).stream()
                .map(statement -> statementRepo.lines(statement.id()))
                .filter(found ->
                        found.stream().anyMatch(line -> line.purpose().equals(DemoFinancePartnerSeeder.INTEREST)))
                .findFirst()
                .orElseThrow();
        assertTrue(
                lines.stream()
                        .anyMatch(line -> line.open() && line.purpose().equals(DemoFinancePartnerSeeder.INTEREST)),
                "the interest waits for review");
        var settled = lines.stream()
                .filter(line -> line.byReference() && line.bookingId() != null)
                .map(line -> line.bookingId())
                .toList();
        var paid = new FinanceClaimRepository().paidBy(settled).values();
        assertTrue(
                paid.stream().anyMatch(claim -> claim.originPartnerId() != null), "a partner's camp fee by reference");
        assertTrue(
                paid.stream().anyMatch(claim -> claim.duesEntryId() != null && claim.state() == ClaimState.SETTLED),
                "an own member's dues by reference");
        assertTrue(restrictionService.restrictedTo(
                RestrictionType.FINANCE_PARTNER_ACCOUNT_BOOKKEEPERS,
                youthMirror.id(),
                memberOf(partner, DemoFinancePartnerSeeder.PARTNER_BOOKKEEPER)));

        assertFalse(
                finance.partnerSeeder().share(primary.id(), partner.id()), "a second seed shares and reads nothing");

        assertEquals(1, finance.shares().sharesOf(giro).size());
        assertEquals(3, new FinanceFundRepository().findByAccount(giro.id()).size());
    }

    private static Station stationNamed(String name) {
        return stationRepo.findAll().stream()
                .filter(station -> name.equals(station.name()))
                .findFirst()
                .orElseThrow();
    }

    private static FederationPartner partnerRow(Station station, Station other) {
        return federation.findPartners(station.id()).stream()
                .filter(row -> other.uid().equals(row.partnerStationId()))
                .findFirst()
                .orElseThrow();
    }

    private static int memberOf(Station station, String email) {
        int account = accountRepo.findByEmail(email).orElseThrow().id();
        return stationMemberRepo
                .findByStationAndAccount(station.id(), account)
                .orElseThrow()
                .id();
    }

    @Test
    @Order(2)
    void verifyAdminAccountCreated() {
        var admin = accountRepo.findByEmail("admin@ember.local");
        assertTrue(admin.isPresent(), "Admin account admin@ember.local should exist");
    }

    @Test
    @Order(3)
    void verifyStationCreated() {
        var stations = stationRepo.findAll();
        assertNotNull(stations);
        assertFalse(stations.isEmpty(), "At least one station should exist");
        assertTrue(
                stations.stream().anyMatch(s -> "Jugendfeuerwehr Musterstadt".equals(s.name())),
                "Station 'Jugendfeuerwehr Musterstadt' should exist");
    }

    /**
     * The full demo stations and the partner keep their finances, switched on as if before, so switching finance off
     * and on in a story grants nothing, and the partner's checklist takes the shared giro account as its own; the
     * mirror, the third station and the station left for the wizard start without them, like every new station.
     */
    @Test
    @Order(3)
    void financeIsOnWhereTheDemoKeepsIt() {
        var onboarding = new FinanceOnboardingRepository();
        for (String name : List.of("Jugendfeuerwehr Musterstadt", "JF Partnerwache")) {
            var station = stationNamed(name);
            assertFalse(stationRepo.findDisabledModules(station.id()).contains(StationModule.FINANCE), name);
            assertTrue(onboarding.wasGranted(station.id()), name);
        }
        var financeAccounts = new FinanceAccountRepository();
        var checklist = new FinanceOnboardingService(
                        onboarding,
                        financeAccounts,
                        new FinancePartnerRepository(),
                        new ReimbursementHandlers(financeAccounts, new FinanceFundRepository(), restrictionService),
                        restrictionService)
                .checklist(stationNamed("JF Partnerwache").id());
        assertTrue(
                checklist.holder() && checklist.account() && checklist.bookkeepers(),
                "the partner keeps its money on the shared giro account, kept by one of its own: " + checklist);
        for (String name : List.of("FF Musterstadt", "JF Nachbarstadt", "Wache Neuhausen (Einrichtung)")) {
            assertTrue(stationRepo.findDisabledModules(stationNamed(name).id()).contains(StationModule.FINANCE), name);
        }
    }

    /** Every demo station holds a calendar feed for a shared screen, showing what all members may see. */
    @Test
    @Order(3)
    void verifyTheDemoStationHasACalendarFeed() {
        var station = stationRepo.findAll().stream()
                .filter(s -> "Jugendfeuerwehr Musterstadt".equals(s.name()))
                .findFirst()
                .orElseThrow();
        var feeds = new StationCalendarFeedRepository().findByStation(station.id());
        assertEquals(1, feeds.size());
        assertEquals("Bildschirm Fahrzeughalle", feeds.getFirst().name());
        assertEquals(StationFeedLevel.MEMBERS, feeds.getFirst().level());
        assertNotNull(feeds.getFirst().createdBy());
    }

    /** The showcase catalog carries its picture questions, each with the pictures it names. */
    @Test
    @Order(3)
    void verifyTheShowcaseCatalogHasPictureQuestions() {
        var station = stationRepo.findAll().stream()
                .filter(s -> "Jugendfeuerwehr Musterstadt".equals(s.name()))
                .findFirst()
                .orElseThrow();
        var showcase = quizCatalogRepo.findByStation(station.id()).stream()
                .filter(catalog -> "Showcase-Katalog".equals(catalog.name()))
                .findFirst()
                .orElseThrow();
        var questions = quizCatalogRepo.findQuestions(showcase.id());
        var label = questions.stream()
                .filter(question -> question.quizQuestionType() == QuizQuestionType.IMAGE_LABEL)
                .findFirst()
                .orElseThrow();
        var match = questions.stream()
                .filter(question -> question.quizQuestionType() == QuizQuestionType.IMAGE_MATCH)
                .findFirst()
                .orElseThrow();

        assertEquals("uploaded", label.imageUrl());
        assertTrue(quizImageService.exists(station.id(), label.id()));
        var imageText = questions.stream()
                .filter(question -> question.quizQuestionType() == QuizQuestionType.IMAGE_TEXT)
                .findFirst()
                .orElseThrow();
        assertEquals("uploaded", imageText.imageUrl());
        assertTrue(
                quizImageService.exists(station.id(), imageText.id()), "the picture-and-text question has its picture");
        var ownKeys = new HashSet<String>();
        quizQuestionPictureRepo
                .findByQuestion(match.id())
                .forEach(picture -> ownKeys.add(picture.key().toString()));
        var configuredKeys = new HashSet<String>();
        match.configNode()
                .get("items")
                .forEach(item -> configuredKeys.add(item.get("pictureKey").asString()));
        assertEquals(3, configuredKeys.size());
        assertEquals(ownKeys, configuredKeys);
    }

    /** The demo looks addresses up on the public Photon server, so places can be found on the map right away. */
    @Test
    @Order(3)
    void verifyTheAddressSearchIsOn() {
        var geocoding = new MapsConfigService(applicationSettingRepo).geocodingConfig();
        assertEquals(GeocodingProvider.PHOTON, geocoding.provider());
        assertEquals(MapsGeocodingConfig.DEFAULT_BASE_URL, geocoding.resolvedBaseUrl());
    }

    /** The demo station runs a Jugendflamme event group with people signed up, one of them short of the rules. */
    @Test
    @Order(4)
    void verifyTheJugendflammeEventGroup() {
        var station = stationRepo.findAll().stream()
                .filter(s -> "Jugendfeuerwehr Musterstadt".equals(s.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The demo station should exist"));
        var eventGroupRepository = new EventGroupRepository();
        var eventGroup = eventGroupRepository.findByStation(station.id()).stream()
                .filter(c -> c.details().name().startsWith("Jugendflamme"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The demo should have a Jugendflamme event group"));

        assertEquals(4, eventGroupRepository.findParts(eventGroup.id()).size());
        var grundlehrgang = eventGroupRepository.findByStation(station.id()).stream()
                .filter(c -> c.details().name().equals("Grundlehrgang"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The demo should have the Grundlehrgang as an event group"));
        assertEquals(8, eventGroupRepository.findParts(grundlehrgang.id()).size());
        assertTrue(eventRepo.findByStation(station.id()).stream()
                .noneMatch(event -> event.name().equals("Grundlehrgang")));
        var signUps = new EventGroupRegistrationRepository().findByEventGroup(eventGroup.id());
        assertEquals(7, signUps.size());
        assertEquals(
                1,
                signUps.stream()
                        .filter(signUp -> signUp.status() == RegistrationStatus.PENDING)
                        .count());
        var teamSignUp = signUps.stream()
                .filter(signUp -> signUp.createdBy() != null)
                .findFirst()
                .orElseThrow(() -> new AssertionError("The team should have signed somebody up past the rules"));
        assertEquals(
                2, eventRegistrationRepo.findLinkedToEventGroup(teamSignUp.id()).size());
        assertTrue(signUps.stream()
                .anyMatch(signUp -> eventRegistrationRepo
                                .findLinkedToEventGroup(signUp.id())
                                .size()
                        == 4));
    }

    /**
     * The demo station has a drill whose places are all taken, with a short waiting list that is a
     * real one: every waiting sign-up holds a place in line, first come first in line.
     */
    @Test
    @Order(4)
    void verifyTheFullDrillHasAWaitingList() {
        var station = demoStation();
        var drill = eventRepo.findByStation(station.id()).stream()
                .filter(event -> event.name().equals(DemoEventSeeder.FULL_DRILL))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The demo should have the full drill"));
        var registrations = eventRegistrationRepo.findByEvent(drill.id());
        assertEquals(
                DemoEventSeeder.FULL_DRILL_PLACES,
                registrations.stream()
                        .filter(registration -> registration.status() == RegistrationStatus.ACCEPTED)
                        .count());
        var waiting = registrations.stream()
                .filter(registration -> registration.status() == RegistrationStatus.QUEUED)
                .toList();
        assertEquals(DemoEventSeeder.FULL_DRILL_WAITING, waiting.size());
        var date = waiting.getFirst().eventDate();
        var queue = new RegistrationQueueRepository().entries(RegistrationQueueRepository.ofDate(drill.id(), date));
        assertEquals(
                waiting.stream().map(registration -> registration.id()).sorted().toList(),
                queue.stream().map(entry -> entry.localId()).toList());
    }

    /**
     * The first aid course offers exactly one of two dates with three places each: the Saturday is full
     * and somebody waits for it on the event group's waiting list, the Sunday still has a free place.
     */
    @Test
    @Order(4)
    void verifyTheFirstAidCourseHasAFullAlternative() {
        var station = demoStation();
        var eventGroupRepository = new EventGroupRepository();
        var course = eventGroupRepository.findByStation(station.id()).stream()
                .filter(group -> group.details().name().equals(DemoEventGroupSeeder.ERSTE_HILFE))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The demo should have the first aid course"));
        assertEquals(DemoEventGroupSeeder.ERSTE_HILFE_PLACES, course.details().partRegistrationLimit());
        var set = eventGroupRepository.findSets(course.id()).getFirst();
        assertEquals(1, set.minimum());
        assertEquals(1, set.maximum());

        var accepted = new HashMap<String, Long>();
        for (var part : eventGroupRepository.findParts(course.id())) {
            var name = eventRepo.findById(part.eventId()).orElseThrow().name();
            accepted.put(
                    name,
                    eventRegistrationRepo.findByEvent(part.eventId()).stream()
                            .filter(registration -> registration.status() == RegistrationStatus.ACCEPTED)
                            .count());
        }
        assertEquals(
                (long) DemoEventGroupSeeder.ERSTE_HILFE_PLACES, accepted.get(DemoEventGroupSeeder.ERSTE_HILFE_FULL));
        assertTrue(accepted.get(DemoEventGroupSeeder.ERSTE_HILFE_FREE) < DemoEventGroupSeeder.ERSTE_HILFE_PLACES);

        var waiting = new EventGroupRegistrationRepository()
                .findByEventGroup(course.id()).stream()
                        .filter(signUp -> signUp.status() == RegistrationStatus.QUEUED)
                        .toList();
        assertEquals(1, waiting.size());
        var queue = new RegistrationQueueRepository().entries(RegistrationQueueRepository.ofEventGroup(course.id()));
        assertEquals(
                List.of(waiting.getFirst().id()),
                queue.stream().map(entry -> entry.localId()).toList());
    }

    private Station demoStation() {
        return stationRepo.findAll().stream()
                .filter(s -> "Jugendfeuerwehr Musterstadt".equals(s.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The demo station should exist"));
    }

    /**
     * The Jugendflamme hands its dates a "Betreuer" field the team put itself into, and its practice
     * attendance sheet: every date names the supervisors it has and takes the event group's sheet.
     */
    @Test
    @Order(4)
    void verifyTheJugendflammeHandsItsDatesSupervisorsAndASheet() {
        var station = stationRepo.findAll().stream()
                .filter(s -> "Jugendfeuerwehr Musterstadt".equals(s.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The demo station should exist"));
        var eventGroupRepository = new EventGroupRepository();
        var eventGroup = eventGroupRepository.findByStation(station.id()).stream()
                .filter(c -> c.details().name().startsWith("Jugendflamme"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The demo should have a Jugendflamme event group"));
        var team = eventGroupRepository.findParts(eventGroup.id()).stream()
                .map(part -> supervisorsOn(part.eventId()))
                .toList();
        var sunday = team.get(1);
        var exam = team.get(3);

        assertEquals(2, team.getFirst().size(), "two supervisors come to the first practice");
        assertEquals(3, sunday.size(), "one more comes on Sunday only");
        assertEquals(1, exam.size(), "one supervisor misses the test");
        assertTrue(sunday.containsAll(exam));

        var practiceSheet = attendanceRepo.findTemplatesByStation(station.id()).stream()
                .filter(template -> template.name().equals("Übung"))
                .findFirst()
                .orElseThrow();
        eventGroupRepository
                .findParts(eventGroup.id())
                .forEach(part -> assertEquals(
                        practiceSheet.id(),
                        eventRepo.findById(part.eventId()).orElseThrow().templateId(),
                        "every date takes the event group's attendance sheet"));
    }

    private static List<Integer> supervisorsOn(int eventId) {
        return new EventFieldRepository()
                .findInherited(List.of(eventId), false).stream()
                        .filter(field -> field.name().equals("Betreuer"))
                        .map(AppointmentField::value)
                        .map(QuestionValues::memberIds)
                        .findFirst()
                        .orElseThrow();
    }

    /**
     * The demo has something to look at for both halves of sending a link.
     *
     * <p>Seeding without throwing shows nothing about whether a link opens anything, and a fixed
     * token that nobody fetches is a string in a seeder rather than a demonstration. This opens both
     * the way a stranger would.
     */
    @Test
    @Order(4)
    void verifyThereIsSomethingToSend() {
        var station = stationRepo.findAll().stream()
                .filter(s -> "Jugendfeuerwehr Musterstadt".equals(s.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The demo station should exist"));

        var invitation = pageRepo.findByStation(station.id()).stream()
                .filter(p -> p.visibility() == PageVisibility.UNLISTED)
                .findFirst()
                .orElseThrow(() -> new AssertionError("The demo should have a page reached by its link alone"));
        assertNull(invitation.parentId(), "a page reached by its link stands outside the tree");
        assertTrue(
                pageRepo.findListedByStation(station.id()).stream().noneMatch(p -> p.id() == invitation.id()),
                "and it is in no menu");

        var token = pageRepo.findShareToken(invitation.id())
                .orElseThrow(() -> new AssertionError("becoming reachable by a link mints one"));
        assertTrue(token.length() >= 40, "and it is a real one, not something anybody could type: " + token);
        assertEquals(
                invitation.id(), pageRepo.findByShareToken(token).orElseThrow().id(), "and the link opens that page");

        var poll = formRepo.findByStationAndPurpose(station.id(), FormPurpose.POLL).stream()
                .findFirst()
                .orElseThrow(() -> new AssertionError("The demo should have a survey that can be sent"));
        assertEquals(Form.FormStatus.OPEN, poll.status(), "a survey nobody can answer demonstrates nothing");
    }

    @Test
    @Order(4)
    void verifyMembersCreated() {
        var stations = stationRepo.findAll();
        var station = stations.stream()
                .filter(s -> "Jugendfeuerwehr Musterstadt".equals(s.name()))
                .findFirst()
                .orElseThrow();
        var members = stationMemberRepo.findByStation(station.id());
        assertTrue(members.size() >= 10, "At least 10 members should exist, found: " + members.size());
    }

    /**
     * The Betreuer manage the competitions, so the demo shows a member who runs the appointments of one
     * category without the station-wide right to edit appointments: Lisa Weber, who logs in like every Betreuer.
     */
    @Test
    @Order(4)
    void verifyTheBetreuerManageTheCompetitions() {
        var station = demoStation();
        var categories = new EventCategoryService(eventCategoryRepo, restrictionService);
        var competitions = categories.findByStation(station.id()).stream()
                .filter(category -> "Wettbewerbe".equals(category.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The demo should have the Wettbewerbe category"));
        var lisa = stationMemberRepo.findByStation(station.id()).stream()
                .filter(member -> member.accountId() != null
                        && accountRepo
                                .findById(member.accountId())
                                .filter(account ->
                                        "Lisa".equals(account.firstName()) && "Weber".equals(account.lastName()))
                                .isPresent())
                .findFirst()
                .orElseThrow(() -> new AssertionError("The demo should have Lisa Weber"));

        assertTrue(categories.managedBy(station.id(), lisa.id()).contains(competitions.id()));
        assertFalse(memberPermissionResolver.resolve(lisa).contains(StationPermission.EVENT_EDIT));
    }

    /** Nina Krüger looks after the JuLeiCa and reads nothing else of the members' profiles. */
    @Test
    @Order(4)
    void verifyTheJuleicaCaretakerReadsOnlyTheirFields() {
        var station = demoStation();
        var nina = stationMemberRepo.findRichMembers(station.id(), false).stream()
                .filter(member -> "Nina".equals(member.firstName()) && "Krüger".equals(member.lastName()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The demo should have Nina Krüger"));
        var permissions = memberPermissionResolver.resolve(nina.id());

        assertFalse(permissions.contains(StationPermission.MEMBER_READ));
        assertEquals(
                List.of("JuLeiCa", "JuLeiCa Ablaufdatum"),
                fieldAccess.readableFields(new FieldReader(station.id(), nina.id(), permissions, true)).stream()
                        .map(field -> field.name())
                        .toList());
    }

    /**
     * The demo shows field groups and the questions shown behind a yes, so a visitor meets both without
     * building them first: the JuLeiCa date stands in the JuLeiCa group and only once the card is there.
     */
    @Test
    @Order(4)
    void verifyFieldGroupsAndDependenciesSeeded() {
        var station = stationRepo.findAll().stream()
                .filter(s -> "Jugendfeuerwehr Musterstadt".equals(s.name()))
                .findFirst()
                .orElseThrow();
        var fields = profileFieldRepo.findByStation(station.id());
        var card = fields.stream()
                .filter(f -> "JuLeiCa".equals(f.name()))
                .findFirst()
                .orElseThrow();
        var expiry = fields.stream()
                .filter(f -> "JuLeiCa Ablaufdatum".equals(f.name()))
                .findFirst()
                .orElseThrow();

        assertEquals(card.id(), expiry.shownIfFieldId(), "The expiry date is shown only behind the card");
        assertNotNull(card.fieldSetId(), "The card stands in a group");
        assertEquals(card.fieldSetId(), expiry.fieldSetId(), "together with its expiry date");
        assertTrue(
                new StationFieldSetRepository()
                        .findByOwner(station.id()).stream()
                                .anyMatch(set -> "Kontakt".equals(set.name()) && set.nameAsSection()),
                "and the phone numbers stand under the heading of their own group");
    }

    @Test
    @Order(5)
    void verifyPartnerStationCreated() {
        var stations = stationRepo.findAll();
        assertTrue(
                stations.stream().anyMatch(s -> "JF Partnerwache".equals(s.name())),
                "Partner station 'JF Partnerwache' should exist");
    }

    /**
     * The partner lends beer tent sets of one table and two benches, each drawn with a picture, and the
     * second full station borrowing from the same partner does not make the set twice.
     */
    @Test
    @Order(3)
    void verifyThePartnerLendsBeerTentSetsWithPictures() {
        var partner = stationRepo.findAll().stream()
                .filter(s -> "JF Partnerwache".equals(s.name()))
                .findFirst()
                .orElseThrow();
        var shelf = inventoryRepo.findByStation(partner.id()).stream()
                .filter(inventory -> "Bierzeltgarnituren".equals(inventory.name()))
                .findFirst()
                .orElseThrow();
        var table = artRepo.findByName(shelf.id(), "Biertisch").orElseThrow();
        var bench = artRepo.findByName(shelf.id(), "Bierbank").orElseThrow();
        var sets = new InventorySetRepository().findByInventory(shelf.id());

        assertEquals(1, sets.size());
        var set = sets.getFirst();
        assertEquals("Bierzeltgarnitur", set.name());
        assertEquals(2, set.parts().size());
        assertTrue(set.parts().stream()
                .anyMatch(part -> Integer.valueOf(table.id()).equals(part.artId()) && part.quantity() == 1));
        assertTrue(set.parts().stream()
                .anyMatch(part -> Integer.valueOf(bench.id()).equals(part.artId()) && part.quantity() == 2));
        assertNotNull(set.pictureKey(), "the set has its picture");
        assertNotNull(table.pictureKey(), "the table has its picture");
        assertNotNull(bench.pictureKey(), "the bench has its picture");
        assertNotNull(shelf.pictureKey(), "the shelf has its picture");
    }

    /**
     * Everything the partner lends carries a description: each shelf, each kind, each set and each loose
     * piece. The shelf of gear it borrowed itself is not lent on.
     */
    @Test
    @Order(3)
    void verifyEverythingThePartnerLendsIsDescribed() {
        var partner = stationRepo.findAll().stream()
                .filter(s -> "JF Partnerwache".equals(s.name()))
                .findFirst()
                .orElseThrow();
        var shelves = inventoryRepo.findByStation(partner.id());

        assertFalse(shelves.isEmpty());
        for (var shelf : shelves) {
            if (shelf.borrowed()) continue;
            assertFalse(shelf.description().isBlank(), shelf.name() + " is described");
            for (var kind : artRepo.findByInventory(shelf.id())) {
                assertFalse(kind.description().isBlank(), kind.name() + " is described");
            }
            for (var set : new InventorySetRepository().findByInventory(shelf.id())) {
                assertFalse(set.description().isBlank(), set.name() + " is described");
            }
            var presentations = inventoryRepo.findItemPresentations(shelf.id()).stream()
                    .collect(Collectors.toMap(ItemPresentation::itemId, ItemPresentation::description));
            for (var piece : inventoryRepo.findItems(shelf.id())) {
                if (piece.artId() != null) continue;
                assertFalse(presentations.getOrDefault(piece.id(), "").isBlank(), piece.name() + " is described");
            }
        }
    }

    /**
     * The two full stations, which is what lets a feature be looked at inside an association and outside it.
     *
     * <p>They are seeded by the same seeders from the same data, so what is asserted is that the second one
     * really was built rather than half built, that it is the one inside the association, and that the same
     * person exists at both without the two colliding.
     */
    @Test
    @Order(6)
    void verifyBothFullStationsSeeded() {
        var musterstadt = stationByName("Jugendfeuerwehr Musterstadt");
        var nordstadt = stationByName("Jugendfeuerwehr Nordstadt");

        assertNull(musterstadt.clusterId(), "Musterstadt answers to nobody");
        assertNotNull(nordstadt.clusterId(), "Nordstadt answers to the association");

        assertTrue(accountRepo.findByEmail("max@mustermann.local").isPresent(), "Max at the first station");
        assertTrue(accountRepo.findByEmail("max@mustermann.nord.local").isPresent(), "Max at the second");

        assertEquals(
                stationMemberRepo.findByStation(musterstadt.id()).size(),
                stationMemberRepo.findByStation(nordstadt.id()).size(),
                "Both stations should carry the same members");
        assertTrue(
                inventoryRepo.findByStation(nordstadt.id()).size()
                        >= inventoryRepo.findByStation(musterstadt.id()).size(),
                "The twin should carry what the first carries, and the association's store on top");

        var federations = new FederationRepository();
        assertFalse(federations.findPartners(musterstadt.id()).isEmpty(), "Musterstadt has its partner");
        assertFalse(federations.findPartners(nordstadt.id()).isEmpty(), "Nordstadt has the same partner");
    }

    /**
     * The appointment seeded for today lands on the station's today, at the hour its clock shows, even
     * when the seed runs just after midnight there and the server's clock still reads yesterday.
     */
    @Test
    @Order(7)
    void todaysAppointmentIsOnTheStationsToday() {
        var stationToday = LocalDate.ofInstant(JUST_AFTER_MIDNIGHT, STATION_ZONE);
        assertNotEquals(
                LocalDate.ofInstant(JUST_AFTER_MIDNIGHT, ZoneOffset.UTC),
                stationToday,
                "the seed runs while the server's clock is still on the day before");

        var musterstadt = stationByName("Jugendfeuerwehr Musterstadt");
        var theorieabend = eventRepo.findByStation(musterstadt.id()).stream()
                .filter(event -> "Theorieabend".equals(event.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The demo should have an appointment today"));

        var start = theorieabend.startTime().atZone(STATION_ZONE);
        assertEquals(stationToday, start.toLocalDate(), "today's appointment falls on the station's today");
        assertEquals(LocalTime.of(16, 0), start.toLocalTime(), "at the hour the station's clock shows");
        assertTrue(
                eventRegistrationRepo.findByEvent(theorieabend.id()).stream()
                        .allMatch(registration -> stationToday.equals(registration.eventDate())),
                "and its answers are for that day");
    }

    private static Station stationByName(String name) {
        return stationRepo.findAll().stream()
                .filter(station -> name.equals(station.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The station '" + name + "' should exist"));
    }

    /**
     * The cluster seeder skips a lot of itself when the pieces it builds on are missing, which is right at
     * run time and useless in a test: a silent skip and a working seeder look identical from outside. These
     * assertions name the things that only exist if it ran the whole way through.
     *
     * <p>The federation partner and the mirror stay outside the cluster. Its storage room is checked in
     * all four places a station gets its numbers from, since a storage screen with none of them shows
     * nothing.
     */
    @Test
    void verifyClusterSeeded() {
        var cluster = clusterRepo.findAll().stream()
                .filter(c -> "Kreisverband Musterstadt".equals(c.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The demo cluster should exist"));

        assertTrue(cluster.usesInventory(), "The demo cluster should keep gear of its own");
        assertEquals(3, clusterRepo.findStationIds(cluster.id()).size(), "Three stations should be in the cluster");
        assertFalse(
                clusterApplicationRepo.findByCluster(cluster.id()).isEmpty(),
                "A station should be waiting to join the cluster");
        var questions = clusterProfileFieldRepo.findByCluster(cluster.id());
        assertEquals(3, questions.size(), "The cluster should ask three questions of its members");
        var breathingCheck = questions.stream()
                .filter(q -> "G26.3 gültig bis".equals(q.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The cluster should ask when the breathing check runs out"));
        assertNotNull(breathingCheck.fieldSetId(), "and keep it in the breathing apparatus group");
        assertNotNull(breathingCheck.shownIfFieldId(), "shown only to whoever is fit for breathing apparatus");

        var room = clusterStorageQuotaService.findOverview(cluster.id());
        assertEquals(100L * 1024 * 1024 * 1024, room.poolBytes(), "The instance should have granted a pool");
        assertNotNull(room.defaults().quotaBytes(), "The cluster should say what a station it granted nothing gets");
        assertEquals(2, room.presets().size(), "The cluster should keep two tiers");
        assertEquals(
                41L * 1024 * 1024 * 1024,
                room.handedOut(),
                "Its own store and two of its stations should have been granted room");
        assertTrue(
                room.stations().stream()
                        .anyMatch(s -> s.ownStore() && s.granted().totalBytes() != null),
                "The cluster's own store should be granted room like any other station");

        var gear = inventoryRepo.findItemsOwnedByCluster(cluster.id());
        for (String code : List.of("KV-0001", "KV-0002", "KV-0003", "KV-0004", "KV-0005", "KV-0006")) {
            assertTrue(
                    gear.stream().anyMatch(item -> code.equals(item.internalId())),
                    "The cluster should own the piece of gear " + code);
        }
        assertTrue(
                gear.size() > 6,
                "The gear the demo station already kept for the body above it should have found its owner "
                        + "when the station joined");
        for (ItemCustody custody : List.of(
                ItemCustody.WITH_OWNER, ItemCustody.AT_STATION, ItemCustody.WITH_MEMBER, ItemCustody.IN_TRANSIT)) {
            assertTrue(
                    gear.stream().anyMatch(item -> item.custody() == custody),
                    "The cluster's gear should show a piece that is " + custody);
        }

        var admin = clusterRepo.findMembers(cluster.id()).stream()
                .filter(m -> m.userType() == ClusterUserType.CLUSTER_ADMIN)
                .findFirst()
                .orElseThrow(() -> new AssertionError("The cluster should have an administrator"));
        assertEquals(
                3,
                notificationRepo
                        .findRecent(Recipient.clusterMember(admin.id()), HiddenNotifications.NONE)
                        .size(),
                "The administrator should have been told about the cluster's own business");
    }

    /**
     * The demo stations and the partner station form a federation group with one pair of members marked as not
     * paired, and an appointment, a news entry and a board shared with the group reach its members through it.
     */
    @Test
    @Order(8)
    void theDemoFederationGroupSharesWithItsMembers() {
        var groups = new FederationGroupRepository();
        var group = groups.findAll().stream()
                .filter(candidate -> DemoFederationGroupSeeder.GROUP_NAME.equals(candidate.name()))
                .findFirst()
                .orElseThrow();
        var memberships = new GroupMembershipRepository();
        assertEquals(4, memberships.findMembers(group.id()).size());
        assertEquals(1, memberships.findExclusions(group.id()).size());

        var host = stationRepo.findByUid(group.hostStationUid()).orElseThrow();
        var partner = stationRepo.findByUid(DemoUids.station("jf-partnerwache")).orElseThrow();
        var row = new FederationRepository()
                .findPartnerByStationAndRemoteUid(host.id(), partner.uid())
                .orElseThrow();
        assertTrue(groups.findHolding(row.id()).stream().anyMatch(holding -> holding.id() == group.id()));

        var events = new EventFederationRepository().findSharedEventGroups(row.id(), host.id());
        assertTrue(events.values().stream().anyMatch(via -> via.contains(group.uid())));
        var news = new NewsFederationRepository().findSharedNewsGroups(row.id(), host.id());
        assertTrue(news.values().stream().anyMatch(via -> via.contains(group.uid())));
        var boards = new FederatedBoardRepository();
        assertTrue(boards.findSharedBoardIds(row.id()).stream().anyMatch(boardId -> boards.findReach(boardId, row.id())
                .map(reach -> reach.viaGroups().contains(group.uid()))
                .orElse(false)));
    }
}
