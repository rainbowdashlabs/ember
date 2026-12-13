/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.repository;

import de.chojo.sadu.core.configuration.DatabaseConfig;
import de.chojo.sadu.datasource.DataSourceCreator;
import de.chojo.sadu.mapper.RowMapperRegistry;
import de.chojo.sadu.postgresql.databases.PostgreSql;
import de.chojo.sadu.postgresql.mapper.PostgresqlMapper;
import de.chojo.sadu.queries.api.configuration.QueryConfiguration;
import de.chojo.sadu.updater.QueryReplacement;
import de.chojo.sadu.updater.SqlUpdater;
import dev.chojo.ember.TestContainers;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.UserSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StepUpGuard;
import dev.chojo.ember.api.refusal.Refusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.auth.TokenHasher;
import dev.chojo.ember.conf.file.elements.Storage;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.account.service.AccountInviteService;
import dev.chojo.ember.feature.account.service.AccountReach;
import dev.chojo.ember.feature.account.service.AuthService;
import dev.chojo.ember.feature.account.service.AvatarService;
import dev.chojo.ember.feature.accountlink.service.TestAccountLinks;
import dev.chojo.ember.feature.attendance.repository.AttendanceRepository;
import dev.chojo.ember.feature.attendance.service.AttendanceTemplateGuards;
import dev.chojo.ember.feature.board.repository.BoardRepository;
import dev.chojo.ember.feature.board.repository.BoardTicketRepository;
import dev.chojo.ember.feature.board.repository.FederatedBoardRepository;
import dev.chojo.ember.feature.board.route.BoardRouteGuards;
import dev.chojo.ember.feature.board.service.BoardAttachmentService;
import dev.chojo.ember.feature.board.service.BoardService;
import dev.chojo.ember.feature.board.service.BoardTicketService;
import dev.chojo.ember.feature.board.service.TicketCommentTarget;
import dev.chojo.ember.feature.checklist.repository.ChecklistRepository;
import dev.chojo.ember.feature.cluster.repository.ClusterApplicationRepository;
import dev.chojo.ember.feature.cluster.repository.ClusterFieldSetRepository;
import dev.chojo.ember.feature.cluster.repository.ClusterInventoryTagRepository;
import dev.chojo.ember.feature.cluster.repository.ClusterProfileFieldRepository;
import dev.chojo.ember.feature.cluster.repository.ClusterRepository;
import dev.chojo.ember.feature.cluster.repository.ClusterStationGroupRepository;
import dev.chojo.ember.feature.cluster.service.AssociationProfileFields;
import dev.chojo.ember.feature.cluster.service.ClusterDispatchService;
import dev.chojo.ember.feature.cluster.service.ClusterGovernanceService;
import dev.chojo.ember.feature.cluster.service.ClusterInventoryService;
import dev.chojo.ember.feature.cluster.service.ClusterInventoryTagService;
import dev.chojo.ember.feature.cluster.service.ClusterMemberService;
import dev.chojo.ember.feature.cluster.service.ClusterProfileFieldService;
import dev.chojo.ember.feature.cluster.service.ClusterService;
import dev.chojo.ember.feature.cluster.service.ClusterStationGroupService;
import dev.chojo.ember.feature.cluster.service.ClusterStorageBackendService;
import dev.chojo.ember.feature.cluster.service.ClusterStorageQuotaService;
import dev.chojo.ember.feature.comment.entity.CommentEntityType;
import dev.chojo.ember.feature.comment.repository.CommentRepository;
import dev.chojo.ember.feature.comment.repository.NoteRepository;
import dev.chojo.ember.feature.comment.service.CommentMentions;
import dev.chojo.ember.feature.comment.service.CommentService;
import dev.chojo.ember.feature.comment.service.CommentTarget;
import dev.chojo.ember.feature.content.repository.ContentContainerRepository;
import dev.chojo.ember.feature.content.service.CellDescriptions;
import dev.chojo.ember.feature.content.service.ContentBlockService;
import dev.chojo.ember.feature.discovery.repository.DiscoveryBlocklistRepository;
import dev.chojo.ember.feature.discovery.repository.DiscoveryGroupCacheRepository;
import dev.chojo.ember.feature.discovery.repository.DiscoveryPeerRepository;
import dev.chojo.ember.feature.discovery.repository.DiscoveryPingRepository;
import dev.chojo.ember.feature.discovery.repository.DiscoveryStationCacheRepository;
import dev.chojo.ember.feature.documents.repository.DocumentRepository;
import dev.chojo.ember.feature.documents.repository.SealedVersionRepository;
import dev.chojo.ember.feature.documents.service.DocumentIntake;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.equipment.repository.EquipmentAvailabilityRepository;
import dev.chojo.ember.feature.equipment.repository.EquipmentNeedRepository;
import dev.chojo.ember.feature.equipment.service.EquipmentAvailabilityService;
import dev.chojo.ember.feature.equipment.service.EquipmentNeedService;
import dev.chojo.ember.feature.equipment.service.EquipmentReleaseService;
import dev.chojo.ember.feature.events.repository.EventBreakRepository;
import dev.chojo.ember.feature.events.repository.EventCategoryRepository;
import dev.chojo.ember.feature.events.repository.EventDateCancellationRepository;
import dev.chojo.ember.feature.events.repository.EventDetachedDateRepository;
import dev.chojo.ember.feature.events.repository.EventFederationRepository;
import dev.chojo.ember.feature.events.repository.EventFieldDefaultRepository;
import dev.chojo.ember.feature.events.repository.EventFieldRepository;
import dev.chojo.ember.feature.events.repository.EventGroupPartnerRepository;
import dev.chojo.ember.feature.events.repository.EventGroupRegistrationRepository;
import dev.chojo.ember.feature.events.repository.EventGroupRepository;
import dev.chojo.ember.feature.events.repository.EventGroupSettingsRepository;
import dev.chojo.ember.feature.events.repository.EventRegistrationFieldRepository;
import dev.chojo.ember.feature.events.repository.EventRegistrationRepository;
import dev.chojo.ember.feature.events.repository.EventReminderRepository;
import dev.chojo.ember.feature.events.repository.EventRepository;
import dev.chojo.ember.feature.events.repository.EventTemplateRepository;
import dev.chojo.ember.feature.events.repository.PartnerPlacesRepository;
import dev.chojo.ember.feature.events.repository.RegistrationQueueRepository;
import dev.chojo.ember.feature.events.route.EventVisibility;
import dev.chojo.ember.feature.events.service.AwaitingAnswers;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventBlockReferences;
import dev.chojo.ember.feature.events.service.EventBreakService;
import dev.chojo.ember.feature.events.service.EventCancellationService;
import dev.chojo.ember.feature.events.service.EventCapacity;
import dev.chojo.ember.feature.events.service.EventCategoryService;
import dev.chojo.ember.feature.events.service.EventCommentTarget;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventFieldDefaultService;
import dev.chojo.ember.feature.events.service.EventFieldRegistrationService;
import dev.chojo.ember.feature.events.service.EventFieldService;
import dev.chojo.ember.feature.events.service.EventGroupCommentTarget;
import dev.chojo.ember.feature.events.service.EventGroupGuards;
import dev.chojo.ember.feature.events.service.EventGroupQuestionService;
import dev.chojo.ember.feature.events.service.EventGroupQueue;
import dev.chojo.ember.feature.events.service.EventGroupService;
import dev.chojo.ember.feature.events.service.EventGroupSignUpRules;
import dev.chojo.ember.feature.events.service.EventOccurrenceService;
import dev.chojo.ember.feature.events.service.EventRegistrationService;
import dev.chojo.ember.feature.events.service.EventReminderService;
import dev.chojo.ember.feature.events.service.EventRestrictionService;
import dev.chojo.ember.feature.events.service.EventRunners;
import dev.chojo.ember.feature.events.service.OccurrenceCalendar;
import dev.chojo.ember.feature.events.service.PartnerPlacesService;
import dev.chojo.ember.feature.events.service.QueuePlacement;
import dev.chojo.ember.feature.federation.FederationTestTransport;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederatedLendingService;
import dev.chojo.ember.feature.federation.service.FederationFanout;
import dev.chojo.ember.feature.federation.service.FederationHttpClient;
import dev.chojo.ember.feature.federation.service.LendingCatalogService;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.feed.repository.FeedMetricsRepository;
import dev.chojo.ember.feature.feed.repository.FeedTokenRepository;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceBankReads;
import dev.chojo.ember.feature.finance.service.FinanceBookingService;
import dev.chojo.ember.feature.finance.service.FinanceCategoryService;
import dev.chojo.ember.feature.finance.service.FinanceChangeLog;
import dev.chojo.ember.feature.finance.service.FinanceClaimPayments;
import dev.chojo.ember.feature.finance.service.FinanceClaimService;
import dev.chojo.ember.feature.finance.service.FinanceDuesService;
import dev.chojo.ember.feature.finance.service.FinanceInvoicePaymentService;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceService;
import dev.chojo.ember.feature.finance.service.FinancePartnerClaimService;
import dev.chojo.ember.feature.finance.service.InvoicePaymentCodes;
import dev.chojo.ember.feature.finance.service.PaymentCodeService;
import dev.chojo.ember.feature.finance.service.ReimbursementClosing;
import dev.chojo.ember.feature.form.repository.FormRepository;
import dev.chojo.ember.feature.generator.repository.DocumentFontRepository;
import dev.chojo.ember.feature.generator.repository.LetterEdgeRepository;
import dev.chojo.ember.feature.generator.service.PlaceholderCatalogue;
import dev.chojo.ember.feature.generator.service.PlaceholderResolver;
import dev.chojo.ember.feature.generator.service.font.DefaultFont;
import dev.chojo.ember.feature.generator.service.font.FontFileCache;
import dev.chojo.ember.feature.generator.service.font.FontLibrary;
import dev.chojo.ember.feature.generator.service.store.OwnerStores;
import dev.chojo.ember.feature.insights.repository.PageHitRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryArtRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryCheckRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryContainerKindRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryContainerRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryFieldDefinitionRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.repository.InventorySearchRepository;
import dev.chojo.ember.feature.inventory.repository.InventorySetRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryTagRepository;
import dev.chojo.ember.feature.inventory.repository.ItemLossRepository;
import dev.chojo.ember.feature.inventory.repository.ItemMovementDocumentRepository;
import dev.chojo.ember.feature.inventory.repository.ItemMovementItemRepository;
import dev.chojo.ember.feature.inventory.repository.ItemMovementRepository;
import dev.chojo.ember.feature.inventory.repository.MovementFlowRepository;
import dev.chojo.ember.feature.inventory.repository.ProcurementRepository;
import dev.chojo.ember.feature.inventory.repository.SelfCheckRepository;
import dev.chojo.ember.feature.inventory.service.BorrowedGearService;
import dev.chojo.ember.feature.inventory.service.ClusterItemHandoverService;
import dev.chojo.ember.feature.inventory.service.InventoryArtService;
import dev.chojo.ember.feature.inventory.service.InventoryCheckService;
import dev.chojo.ember.feature.inventory.service.InventoryContainerService;
import dev.chojo.ember.feature.inventory.service.InventoryFieldDefinitionService;
import dev.chojo.ember.feature.inventory.service.InventoryPictureService;
import dev.chojo.ember.feature.inventory.service.InventorySearchService;
import dev.chojo.ember.feature.inventory.service.InventoryService;
import dev.chojo.ember.feature.inventory.service.InventoryTagService;
import dev.chojo.ember.feature.inventory.service.ItemCustodyService;
import dev.chojo.ember.feature.inventory.service.ItemLossService;
import dev.chojo.ember.feature.inventory.service.ItemMovementService;
import dev.chojo.ember.feature.inventory.service.LeavingMemberGear;
import dev.chojo.ember.feature.inventory.service.LineTargetService;
import dev.chojo.ember.feature.inventory.service.LossReportService;
import dev.chojo.ember.feature.inventory.service.MovementFlowService;
import dev.chojo.ember.feature.inventory.service.MovementTargeting;
import dev.chojo.ember.feature.inventory.service.SelfCheckReviewService;
import dev.chojo.ember.feature.inventory.service.SelfCheckService;
import dev.chojo.ember.feature.knowledgebase.repository.KnowledgeBaseRepository;
import dev.chojo.ember.feature.knowledgebase.service.KbAccessService;
import dev.chojo.ember.feature.knowledgebase.service.KbCommentTarget;
import dev.chojo.ember.feature.legal.service.GdprDeletionService;
import dev.chojo.ember.feature.lending.TestLending;
import dev.chojo.ember.feature.lending.repository.InventoryShareRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LendingSettingsRepository;
import dev.chojo.ember.feature.lending.service.InventoryShareService;
import dev.chojo.ember.feature.lending.service.LendingCatalog;
import dev.chojo.ember.feature.lending.service.LendingPeriods;
import dev.chojo.ember.feature.lending.service.LoanBorrowers;
import dev.chojo.ember.feature.lending.service.LoanService;
import dev.chojo.ember.feature.lostandfound.repository.LostAndFoundRepository;
import dev.chojo.ember.feature.mail.repository.EmailQueueRepository;
import dev.chojo.ember.feature.mail.repository.StationMailProviderRepository;
import dev.chojo.ember.feature.mailimport.repository.MailRuleRepository;
import dev.chojo.ember.feature.media.repository.MediaFileRepository;
import dev.chojo.ember.feature.media.repository.MediaMetaRepository;
import dev.chojo.ember.feature.media.service.ImageVariants;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.members.entity.FieldOrigin;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.FieldCareRepository;
import dev.chojo.ember.feature.members.repository.MemberGroupRepository;
import dev.chojo.ember.feature.members.repository.MemberRuleRepository;
import dev.chojo.ember.feature.members.repository.ProfileFieldChangeRepository;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.repository.RegistrationCodeRepository;
import dev.chojo.ember.feature.members.repository.SavedFilterRepository;
import dev.chojo.ember.feature.members.repository.StationFieldSetRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.repository.UserSettingsRepository;
import dev.chojo.ember.feature.members.repository.UserTagRepository;
import dev.chojo.ember.feature.members.service.FieldAccess;
import dev.chojo.ember.feature.members.service.FieldReader;
import dev.chojo.ember.feature.members.service.GenderFields;
import dev.chojo.ember.feature.members.service.GroupMembershipService;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.members.service.MemberGroupService;
import dev.chojo.ember.feature.members.service.MemberIdentityFactory;
import dev.chojo.ember.feature.members.service.MemberLookupService;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.members.service.MemberPermissionResolver;
import dev.chojo.ember.feature.members.service.PrivateTags;
import dev.chojo.ember.feature.members.service.ProfileFieldCore;
import dev.chojo.ember.feature.members.service.ProfileFieldService;
import dev.chojo.ember.feature.members.service.SelfAnsweredRules;
import dev.chojo.ember.feature.members.service.StationMemberEligibility;
import dev.chojo.ember.feature.members.service.StationMemberService;
import dev.chojo.ember.feature.members.service.StationProfileFields;
import dev.chojo.ember.feature.members.service.UserTagService;
import dev.chojo.ember.feature.messages.repository.ConversationRepository;
import dev.chojo.ember.feature.messages.service.MessageErasure;
import dev.chojo.ember.feature.news.repository.NewsRepository;
import dev.chojo.ember.feature.news.service.NewsBlockReferences;
import dev.chojo.ember.feature.news.service.NewsCommentTarget;
import dev.chojo.ember.feature.news.service.NewsService;
import dev.chojo.ember.feature.notifications.repository.NotificationRepository;
import dev.chojo.ember.feature.notifications.repository.NotificationSettingsRepository;
import dev.chojo.ember.feature.notifications.service.Notifier;
import dev.chojo.ember.feature.page.repository.PageRepository;
import dev.chojo.ember.feature.procedure.repository.ProcedureRepository;
import dev.chojo.ember.feature.protocol.repository.TestProtocolRepository;
import dev.chojo.ember.feature.question.MemberEligibility;
import dev.chojo.ember.feature.quiz.repository.AiProviderRepository;
import dev.chojo.ember.feature.quiz.repository.QuizCatalogRepository;
import dev.chojo.ember.feature.quiz.repository.QuizPaperSheetRepository;
import dev.chojo.ember.feature.quiz.repository.QuizQuestionPictureRepository;
import dev.chojo.ember.feature.quiz.repository.QuizQuestionReportRepository;
import dev.chojo.ember.feature.quiz.repository.QuizTestRepository;
import dev.chojo.ember.feature.restriction.repository.RestrictionRepository;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.feature.signing.repository.AccountSignatureRepository;
import dev.chojo.ember.feature.signing.service.SignatureImageService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationApplicationRepository;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.feature.station.service.StationLogoService;
import dev.chojo.ember.feature.storage.backend.StorageBackendFactory;
import dev.chojo.ember.feature.storage.backend.StorageBackendResolver;
import dev.chojo.ember.feature.storage.backend.local.LocalStorageBackend;
import dev.chojo.ember.feature.storage.core.BackendValidation;
import dev.chojo.ember.feature.storage.core.RetiredVersions;
import dev.chojo.ember.feature.storage.credential.CredentialCipher;
import dev.chojo.ember.feature.storage.migration.MigrationLockRegistry;
import dev.chojo.ember.feature.storage.repository.ClusterStationStorageRepository;
import dev.chojo.ember.feature.storage.repository.ClusterStorageConfigRepository;
import dev.chojo.ember.feature.storage.repository.ClusterStorageQuotaRepository;
import dev.chojo.ember.feature.storage.repository.StationStorageConfigRepository;
import dev.chojo.ember.feature.storage.repository.StorageBackendAuditRepository;
import dev.chojo.ember.feature.storage.repository.StorageQuotaPresetRepository;
import dev.chojo.ember.feature.storage.repository.StorageUsageRepository;
import dev.chojo.ember.feature.storage.service.StationMoves;
import dev.chojo.ember.feature.storage.service.StorageBackendAuditService;
import dev.chojo.ember.feature.storage.service.StorageMigrationService;
import dev.chojo.ember.feature.storage.service.StorageProbeService;
import dev.chojo.ember.feature.storage.service.StorageQuotaService;
import dev.chojo.ember.feature.storage.service.StorageService;
import dev.chojo.ember.feature.system.repository.ApplicationSettingRepository;
import dev.chojo.ember.feature.system.repository.ProblemReportRepository;
import dev.chojo.ember.feature.traffic.repository.StationTrafficRepository;
import dev.chojo.ember.feature.twofactor.repository.TwoFactorRepository;
import dev.chojo.ember.feature.waitinglist.repository.WaitingListRepository;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.util.TestEventPlaces;
import dev.chojo.ember.util.TestFederationServices;
import dev.chojo.ember.util.TestRemoteUrlValidator;
import dev.chojo.ember.util.sql.Transactions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

@Tag("database")
public abstract class RepositoryTestBase {
    private static final AtomicInteger SCHEMA_COUNTER = new AtomicInteger(0);
    private static final long SHARED_MEMORY_BYTES = 1024L * 1024 * 1024;

    /**
     * A single PostgreSQL container per JVM (Gradle test fork), started lazily on the first test
     * class's {@link #setupDatabase()} and shared by every repository test class in that fork; each
     * class isolates its data in its own schema. Sharing one container - instead of letting the
     * {@code @Testcontainers} lifecycle start and stop one per test class - removes the container
     * start/stop churn under parallel forks that let rootless Docker occasionally hand two
     * concurrently-starting containers the same host port. {@code withStartupAttempts} self-heals
     * the rare remaining collision, and the container is reaped when the fork's JVM exits.
     *
     * <p>Startup is deliberately kept out of a static initialiser: a transient Docker failure there
     * would poison this class for the whole fork ({@code NoClassDefFoundError} on every later
     * class). From {@code @BeforeAll} a failure fails only the current class and the next one
     * retries the start.
     *
     * <p>The server keeps statistics for every table of every schema the fork creates in dynamic
     * shared memory, which grows with each test class. Docker's default of 64 MB for that memory ran
     * out late in a long suite, crashed the server and failed every class after it, so the container
     * gets far more than a fork needs.
     */
    static final PostgreSQLContainer PG = new PostgreSQLContainer(TestContainers.POSTGRES_IMAGE)
            .withDatabaseName("ember_test")
            .withUsername("test")
            .withPassword("test")
            .withSharedMemorySize(SHARED_MEMORY_BYTES)
            .withStartupAttempts(8);

    protected static AccountRepository accountRepo;

    /** The passkey mode in its default (OPTIONAL, no fallback), for services that need one. */
    protected static dev.chojo.ember.feature.passkey.service.PasskeyModeService passkeyModeService;

    protected static StationRepository stationRepo;
    protected static StationMemberRepository stationMemberRepo;
    protected static AttendanceRepository attendanceRepo;
    protected static InventoryRepository inventoryRepo;
    protected static ClusterRepository clusterRepo;

    protected static ClusterApplicationRepository clusterApplicationRepo;

    protected static ClusterProfileFieldRepository clusterProfileFieldRepo;

    protected static ClusterProfileFieldService clusterProfileFieldService;

    protected static ClusterInventoryService clusterInventoryService;
    protected static ClusterDispatchService clusterDispatchService;

    protected static InventoryService inventoryService;

    protected static ProfileFieldService profileFieldService;
    protected static FieldAccess fieldAccess;
    protected static ProfileFieldCore profileFieldCore;
    protected static MemberPermissionResolver memberPermissionResolver;

    /** Shared, because its dependency list grows with every step and no test cares about it. */
    protected static ClusterService clusterService;

    protected static ClusterGovernanceService clusterGovernanceService;
    protected static ClusterStationGroupRepository clusterStationGroupRepo;
    protected static ClusterStationGroupService clusterStationGroupService;
    protected static ClusterStorageBackendService clusterStorageBackendService;

    protected static ClusterMemberService clusterMemberService;
    protected static ClusterStorageQuotaService clusterStorageQuotaService;

    protected static ItemCustodyService itemCustodyService;
    protected static BorrowedGearService borrowedGearService;
    protected static MovementFlowRepository movementFlowRepo;
    protected static ItemMovementRepository itemMovementRepo;
    protected static MovementFlowService movementFlowService;
    protected static MovementTargeting movementTargeting;
    protected static ItemMovementService itemMovementService;

    protected static ItemMovementDocumentRepository itemMovementDocumentRepo;
    protected static ItemMovementItemRepository itemMovementItemRepo;
    protected static LossReportService lossReportService;

    protected static ClusterItemHandoverService clusterItemHandoverService;
    protected static MemberGroupRepository memberGroupRepo;
    protected static MemberRuleRepository memberRuleRepo;
    protected static ProfileFieldRepository profileFieldRepo;
    protected static FieldCareRepository fieldCareRepo;
    protected static DocumentRepository memberDocumentRepo;
    protected static MailRuleRepository mailRuleRepo;
    protected static RegistrationCodeRepository registrationCodeRepo;
    protected static EventRepository eventRepo;
    protected static EventBreakRepository eventBreakRepo;
    protected static EventDateCancellationRepository eventDateCancellationRepo;
    protected static EventDetachedDateRepository eventDetachedDateRepo;
    protected static EventCategoryRepository eventCategoryRepo;
    protected static EventFieldDefaultRepository eventFieldDefaultRepo;
    protected static EventRegistrationRepository eventRegistrationRepo;
    protected static EventReminderRepository eventReminderRepo;
    protected static SavedFilterRepository savedFilterRepo;
    protected static InventoryCheckRepository inventoryCheckRepo;
    protected static InventoryCheckService inventoryCheckService;
    protected static SelfCheckRepository selfCheckRepo;
    protected static SelfCheckService selfCheckService;
    protected static SelfCheckReviewService selfCheckReviewService;
    protected static Notifier selfCheckNotifications;
    protected static EventFieldRepository eventFieldRepo;
    protected static FormRepository formRepo;
    protected static ProcurementRepository procurementRepo;
    protected static InventoryContainerRepository containerRepo;
    protected static InventoryContainerKindRepository containerKindRepo;
    protected static InventoryFieldDefinitionRepository fieldDefinitionRepo;
    protected static InventoryFieldDefinitionService fieldDefinitionService;
    protected static InventoryArtRepository artRepo;
    protected static InventoryArtService artService;
    protected static LineTargetService lineTargetService;
    protected static EquipmentNeedRepository equipmentNeedRepo;
    protected static EquipmentAvailabilityRepository equipmentAvailabilityRepo;
    protected static InventoryTagRepository inventoryTagRepo;
    protected static InventoryTagService inventoryTagService;
    protected static InventoryShareService inventoryShareService;
    protected static ClusterInventoryTagRepository clusterInventoryTagRepo;
    protected static ClusterInventoryTagService clusterInventoryTagService;
    protected static LostAndFoundRepository lostAndFoundRepo;
    protected static EmailQueueRepository emailQueueRepo;
    protected static ProfileFieldChangeRepository profileFieldChangeRepo;
    protected static UserSettingsRepository userSettingsRepo;
    protected static UserTagRepository userTagRepo;
    protected static PrivateTags privateTags;
    protected static NewsRepository newsRepo;
    protected static NotificationRepository notificationRepo;
    protected static NotificationSettingsRepository notificationSettingsRepo;
    protected static StationApplicationRepository stationApplicationRepo;
    protected static StationMailProviderRepository stationMailProviderRepo;
    protected static WaitingListRepository waitingListRepo;
    protected static CommentRepository commentRepo;
    protected static NoteRepository noteRepo;
    protected static FeedTokenRepository feedTokenRepo;
    protected static FeedMetricsRepository feedMetricsRepo;
    protected static QuizCatalogRepository quizCatalogRepo;
    protected static QuizTestRepository quizTestRepo;
    protected static QuizQuestionReportRepository quizQuestionReportRepo;
    protected static QuizQuestionPictureRepository quizQuestionPictureRepo;
    protected static QuizPaperSheetRepository quizPaperSheetRepo;
    protected static AiProviderRepository aiProviderRepo;
    protected static TestProtocolRepository testProtocolRepo;
    protected static KnowledgeBaseRepository knowledgeBaseRepo;
    protected static RestrictionRepository restrictionRepo;
    protected static RestrictionService restrictionService;
    protected static ApplicationSettingRepository applicationSettingRepo;
    protected static ProblemReportRepository problemReportRepo;
    protected static BoardRepository boardRepo;
    protected static BoardTicketRepository boardTicketRepo;
    protected static FederatedBoardRepository federatedBoardRepo;
    protected static ChecklistRepository checklistRepo;
    protected static ProcedureRepository procedureRepo;
    protected static PageRepository pageRepo;
    protected static ContentContainerRepository contentContainerRepo;
    protected static MediaFileRepository mediaFileRepo;
    protected static MediaMetaRepository mediaMetaRepo;
    protected static StorageUsageRepository storageUsageRepo;
    protected static StorageQuotaPresetRepository storagePresetRepo;
    protected static ClusterStorageQuotaRepository clusterStorageQuotaRepo;
    protected static StorageBackendAuditRepository storageBackendAuditRepo;
    protected static DiscoveryPeerRepository discoveryPeerRepo;
    protected static DiscoveryPingRepository discoveryPingRepo;
    protected static DiscoveryStationCacheRepository discoveryStationCacheRepo;
    protected static DiscoveryGroupCacheRepository discoveryGroupCacheRepo;
    protected static DiscoveryBlocklistRepository discoveryBlocklistRepo;
    protected static StationTrafficRepository stationTrafficRepo;
    protected static PageHitRepository pageHitRepo;
    protected static TwoFactorRepository twoFactorRepo;
    protected static MemberIdentityFactory memberIdentityFactory;
    protected static MemberNameResolver memberNameResolver;
    protected static OccurrenceCalendar occurrenceCalendar;
    protected static EventFieldRegistrationService eventFieldRegistrationService;
    protected static MemberEligibility memberEligibility;
    protected static MemberLookupService memberLookupService;
    protected static DataSource dataSource;
    protected static String schemaName;

    /** The directory standing in for {@code data/} while one test class runs, removed after it. */
    @TempDir
    protected static Path storageRoot;

    /**
     * A local storage backend over this class's temporary data directory, so that what a test stores
     * never lands in the working directory. Every backend of one class shares the directory, as the
     * backends of a running instance share {@code data/}.
     *
     * @return the backend
     */
    protected static LocalStorageBackend localStorage() {
        return new LocalStorageBackend(storageRoot);
    }

    /**
     * The intake every uploaded file passes, held to the instance's default limits.
     *
     * @return the intake
     */
    /** A loss book service over the shared repositories, with picture files left alone. */
    protected static ItemLossService newItemLossService() {
        return new ItemLossService(
                inventoryRepo,
                inventoryService,
                new ItemLossRepository(),
                mock(InventoryPictureService.class),
                memberNameResolver);
    }

    protected static DocumentIntake newDocumentIntake() {
        return new DocumentIntake(
                new StorageQuotaService(new StorageUsageRepository(), new Storage(), new DomainEventBus(Set.of())));
    }

    /**
     * The fonts documents print with, over the given storage and the shared repositories.
     *
     * @param storage where the font files are
     * @return the library
     */
    protected static FontLibrary newFontLibrary(StorageService storage) {
        return newFontLibrary(storage, DefaultFont.absent());
    }

    /**
     * The fonts the documents of every owner reach, printing what names no family in a default font.
     */
    protected static FontLibrary newFontLibrary(StorageService storage, DefaultFont defaultFont) {
        return new FontLibrary(
                new DocumentFontRepository(),
                newOwnerStores(),
                storage,
                defaultFont,
                new FontFileCache(storageRoot.resolve("font-cache")));
    }

    /**
     * Where the owners of templates keep their files and pictures, over the shared repositories.
     *
     * @return the stores
     */
    protected static OwnerStores newOwnerStores() {
        return new OwnerStores(clusterService, stationRepo);
    }

    /**
     * What templates of a station or an association can name, over the shared repositories.
     *
     * @return the catalogue
     */
    protected static PlaceholderCatalogue newPlaceholderCatalogue() {
        return new PlaceholderCatalogue(
                profileFieldRepo, clusterProfileFieldService, stationRepo, newOwnerStores(), stationMemberRepo);
    }

    /**
     * Fills placeholders from the shared repositories, with today read from the given clock.
     *
     * @param clock what today is
     * @return the resolver
     */
    protected static PlaceholderResolver newPlaceholderResolver(Clock clock) {
        return new PlaceholderResolver(
                stationRepo,
                stationMemberRepo,
                accountRepo,
                memberNameResolver,
                profileFieldRepo,
                profileFieldCore,
                new GenderFields(profileFieldCore, stationRepo),
                clusterService,
                clock);
    }

    /**
     * A member document store over the given storage, with the shared repositories and the intake.
     *
     * @param storage where the files go
     * @return the store
     */
    protected static DocumentService newDocumentService(StorageService storage) {
        return new DocumentService(
                memberDocumentRepo,
                new SealedVersionRepository(),
                storage,
                new ImageVariants(storage),
                stationRepo,
                newDocumentIntake(),
                new ModuleAvailability(stationRepo, clusterRepo));
    }

    /**
     * A member document store over this class's local storage, for tests that only need members to be
     * able to leave.
     *
     * @return the store
     */
    protected static DocumentService newDocumentService() {
        var backend = localStorage();
        return newDocumentService(new StorageService(new StorageBackendResolver(backend), backend));
    }

    /**
     * The deletion that takes a member and, once nothing else holds it, their account, over this class's
     * local storage.
     *
     * @return the deletion service
     */
    protected static GdprDeletionService newGdprDeletionService() {
        var backend = localStorage();
        var storage = new StorageService(new StorageBackendResolver(backend), backend);
        var documents = newDocumentService(storage);
        return new GdprDeletionService(
                accountRepo,
                stationMemberRepo,
                memberLookupService,
                new AvatarService(new ImageVariants(storage)),
                documents,
                new SignatureImageService(new AccountSignatureRepository(), accountRepo, storage),
                new AccountReach(accountRepo),
                new MessageErasure(new ConversationRepository()),
                new LeavingMemberGear(itemMovementService, itemCustodyService, inventoryRepo),
                new ReimbursementClosing(
                        new FinanceReimbursementRepository(),
                        new FinanceInvoiceRepository(),
                        memberDocumentRepo,
                        documents),
                financeChanges(),
                new LoanBorrowers(new LendingRepository()));
    }

    /**
     * A station logo store over this class's local storage and the shared station repository.
     *
     * @return the store
     */
    protected static StationLogoService newStationLogoService() {
        var backend = localStorage();
        var storage = new StorageService(new StorageBackendResolver(backend), backend);
        return new StationLogoService(new ImageVariants(storage), stationRepo);
    }

    /**
     * Builds every repository and service the tests share. Order matters in two places: the cluster storage
     * quota service comes after the storage usage repository it reads, and the cluster inventory service
     * after the member name resolver it reads holders' names through.
     */
    /**
     * A reader of a screen other rights open, who looks after no field.
     *
     * @param stationId   the station read at
     * @param permissions the reader's permissions
     * @return the reader
     */
    protected static FieldReader elsewhere(int stationId, StationPermission... permissions) {
        return new FieldReader(stationId, 0, Set.of(permissions), false);
    }

    @BeforeAll
    static void setupDatabase() throws Exception {
        TestContainers.startExclusively(PG);
        String SCHEMA = "ember_t" + SCHEMA_COUNTER.incrementAndGet();
        DatabaseConfig dbConfig = new DatabaseConfig() {
            @Override
            public String host() {
                return PG.getHost();
            }

            @Override
            public String port() {
                return String.valueOf(PG.getFirstMappedPort());
            }

            @Override
            public String user() {
                return PG.getUsername();
            }

            @Override
            public String password() {
                return PG.getPassword();
            }

            @Override
            public String database() {
                return PG.getDatabaseName();
            }
        };

        dataSource = DataSourceCreator.create(PostgreSql.get())
                .configure(config ->
                        config.withConfig(dbConfig).currentSchema(SCHEMA).applicationName("EmberTest"))
                .create()
                .withMaximumPoolSize(5)
                .build();
        schemaName = SCHEMA;

        SqlUpdater.builder(dataSource, PostgreSql.get())
                .setReplacements(new QueryReplacement("ember_schema", SCHEMA))
                .setSchemas(SCHEMA)
                .execute();

        installQueryConfiguration(dataSource);
        accountRepo = new AccountRepository(TokenHasher.forTesting("repository-test-pepper"));
        passkeyModeService = new dev.chojo.ember.feature.passkey.service.PasskeyModeService(
                new dev.chojo.ember.conf.file.elements.PasskeySettings(),
                new dev.chojo.ember.conf.file.elements.Demo(),
                new dev.chojo.ember.feature.twofactor.service.RelyingParties(null, null, false));
        stationRepo = new StationRepository();
        stationMemberRepo = new StationMemberRepository();
        memberLookupService = new MemberLookupService(stationMemberRepo, stationRepo);
        attendanceRepo = new AttendanceRepository();
        inventoryRepo = new InventoryRepository();
        clusterRepo = new ClusterRepository();
        clusterApplicationRepo = new ClusterApplicationRepository();
        clusterProfileFieldRepo = new ClusterProfileFieldRepository();
        movementFlowRepo = new MovementFlowRepository();
        itemMovementRepo = new ItemMovementRepository();
        itemCustodyService = new ItemCustodyService(inventoryRepo, itemMovementRepo, new DomainEventBus(Set.of()));
        borrowedGearService = new BorrowedGearService(inventoryRepo);
        movementFlowService = new MovementFlowService(movementFlowRepo, itemMovementRepo, clusterRepo);
        itemMovementDocumentRepo = new ItemMovementDocumentRepository();
        itemMovementItemRepo = new ItemMovementItemRepository();
        movementTargeting = new MovementTargeting(inventoryRepo, clusterRepo, movementFlowService);
        itemMovementService = new ItemMovementService(
                itemMovementRepo,
                movementFlowService,
                inventoryRepo,
                itemCustodyService,
                clusterRepo,
                itemMovementItemRepo,
                movementTargeting,
                new DomainEventBus(Set.of()));
        clusterItemHandoverService =
                new ClusterItemHandoverService(inventoryRepo, itemCustodyService, itemMovementService);
        var movementBackend = localStorage();
        lossReportService = new LossReportService(
                inventoryRepo,
                itemMovementService,
                itemMovementDocumentRepo,
                clusterRepo,
                stationRepo,
                new StorageService(new StorageBackendResolver(movementBackend), movementBackend),
                new DomainEventBus(Set.of()),
                newDocumentIntake());
        memberGroupRepo = new MemberGroupRepository();
        memberRuleRepo = new MemberRuleRepository();
        profileFieldRepo = new ProfileFieldRepository();
        fieldCareRepo = new FieldCareRepository();
        memberDocumentRepo = new DocumentRepository();
        mailRuleRepo = new MailRuleRepository();
        registrationCodeRepo = new RegistrationCodeRepository();
        eventRepo = new EventRepository();
        eventBreakRepo = new EventBreakRepository();
        eventDateCancellationRepo = new EventDateCancellationRepository();
        eventDetachedDateRepo = new EventDetachedDateRepository();
        eventCategoryRepo = new EventCategoryRepository();
        eventFieldDefaultRepo = new EventFieldDefaultRepository();
        eventRegistrationRepo = new EventRegistrationRepository();
        eventReminderRepo = new EventReminderRepository();
        savedFilterRepo = new SavedFilterRepository();
        inventoryCheckRepo = new InventoryCheckRepository();
        eventFieldRepo = new EventFieldRepository();
        formRepo = new FormRepository();
        procurementRepo = new ProcurementRepository();
        containerRepo = new InventoryContainerRepository();
        containerKindRepo = new InventoryContainerKindRepository();
        fieldDefinitionRepo = new InventoryFieldDefinitionRepository();
        artRepo = new InventoryArtRepository();
        fieldDefinitionService = new InventoryFieldDefinitionService(fieldDefinitionRepo, artRepo, inventoryRepo);
        artService = new InventoryArtService(artRepo, inventoryRepo);
        lineTargetService = new LineTargetService(inventoryRepo, artRepo);
        equipmentNeedRepo = new EquipmentNeedRepository();
        equipmentAvailabilityRepo = new EquipmentAvailabilityRepository();
        inventoryTagRepo = new InventoryTagRepository();
        inventoryShareService = new InventoryShareService(
                new InventoryShareRepository(),
                TestFederationServices.of(new FederationRepository(), stationRepo),
                inventoryRepo,
                artRepo,
                new ShareGroupTargets());
        inventoryTagService = new InventoryTagService(inventoryTagRepo, inventoryRepo, inventoryShareService);
        clusterInventoryTagRepo = new ClusterInventoryTagRepository();
        clusterInventoryTagService = new ClusterInventoryTagService(clusterInventoryTagRepo, inventoryTagRepo);
        lostAndFoundRepo = new LostAndFoundRepository();
        emailQueueRepo = new EmailQueueRepository();
        profileFieldChangeRepo = new ProfileFieldChangeRepository();
        memberPermissionResolver = new MemberPermissionResolver(
                stationMemberRepo, memberGroupRepo, new ModuleAvailability(stationRepo, clusterRepo));
        profileFieldCore = newProfileFieldCore(mock(Notifier.class), new DomainEventBus(Set.of()));
        profileFieldService = newProfileFieldService(profileFieldCore);
        fieldAccess = new FieldAccess(
                profileFieldRepo, fieldCareRepo, profileFieldService, new GuardianPolicy(stationMemberRepo));
        clusterStationGroupRepo = new ClusterStationGroupRepository();
        inventoryService = new InventoryService(
                inventoryRepo,
                artRepo,
                fieldDefinitionService,
                itemCustodyService,
                clusterRepo,
                clusterStationGroupRepo);
        clusterStationGroupService = new ClusterStationGroupService(clusterStationGroupRepo, clusterRepo, stationRepo);
        clusterProfileFieldService = new ClusterProfileFieldService(
                clusterProfileFieldRepo,
                clusterRepo,
                clusterStationGroupRepo,
                profileFieldCore,
                new GenderFields(profileFieldCore, stationRepo),
                new ClusterFieldSetRepository());
        clusterStorageQuotaRepo = new ClusterStorageQuotaRepository();
        clusterGovernanceService = new ClusterGovernanceService(
                clusterRepo, clusterStationGroupRepo, stationRepo, new DomainEventBus(Set.of()));
        clusterStorageBackendService = newClusterStorageBackendService(
                new StorageBackendFactory(new Storage(), localStorage(), null),
                new StorageBackendResolver(localStorage()));
        clusterService = new ClusterService(
                clusterRepo,
                stationRepo,
                clusterItemHandoverService,
                TestFederationServices.of(new FederationRepository(), stationRepo),
                clusterGovernanceService,
                clusterProfileFieldService,
                clusterStorageQuotaRepo,
                clusterStorageBackendService,
                clusterStationGroupService,
                new LetterEdgeRepository(),
                new DomainEventBus(Set.of()));
        clusterMemberService = new ClusterMemberService(
                clusterRepo,
                clusterService,
                accountRepo,
                new AccountInviteService(accountRepo, org.mockito.Mockito.mock(AuthService.class)),
                TestAccountLinks.associationService(accountRepo, clusterRepo),
                new DomainEventBus(Set.of()));
        userSettingsRepo = new UserSettingsRepository();
        userTagRepo = new UserTagRepository();
        privateTags = new PrivateTags(userTagRepo);
        newsRepo = new NewsRepository();
        notificationRepo = new NotificationRepository();
        notificationSettingsRepo = new NotificationSettingsRepository();
        stationApplicationRepo = new StationApplicationRepository();
        stationMailProviderRepo = new StationMailProviderRepository();
        waitingListRepo = new WaitingListRepository();
        commentRepo = new CommentRepository();
        noteRepo = new NoteRepository();
        feedTokenRepo = new FeedTokenRepository();
        feedMetricsRepo = new FeedMetricsRepository();
        quizCatalogRepo = new QuizCatalogRepository();
        quizTestRepo = new QuizTestRepository();
        quizQuestionReportRepo = new QuizQuestionReportRepository();
        quizQuestionPictureRepo = new QuizQuestionPictureRepository();
        quizPaperSheetRepo = new QuizPaperSheetRepository();
        aiProviderRepo = new AiProviderRepository();
        testProtocolRepo = new TestProtocolRepository();
        knowledgeBaseRepo = new KnowledgeBaseRepository();
        restrictionRepo = new RestrictionRepository();
        restrictionService = new RestrictionService(
                restrictionRepo,
                stationMemberRepo,
                memberGroupRepo,
                userTagRepo,
                new KbAccessService(knowledgeBaseRepo, memberGroupRepo, userTagRepo, privateTags),
                memberPermissionResolver,
                privateTags);
        applicationSettingRepo = new ApplicationSettingRepository();
        problemReportRepo = new ProblemReportRepository();
        boardRepo = new BoardRepository();
        boardTicketRepo = new BoardTicketRepository();
        federatedBoardRepo = new FederatedBoardRepository();
        checklistRepo = new ChecklistRepository();
        procedureRepo = new ProcedureRepository();
        pageRepo = new PageRepository();
        contentContainerRepo = new ContentContainerRepository();
        mediaFileRepo = new MediaFileRepository();
        mediaMetaRepo = new MediaMetaRepository();
        storageUsageRepo = new StorageUsageRepository();
        storagePresetRepo = new StorageQuotaPresetRepository();
        storageBackendAuditRepo = new StorageBackendAuditRepository();
        clusterStorageQuotaService = new ClusterStorageQuotaService(
                clusterRepo,
                stationRepo,
                clusterStorageQuotaRepo,
                new StorageQuotaService(storageUsageRepo, new Storage(), new DomainEventBus(Set.of())),
                storageUsageRepo,
                new DomainEventBus(Set.of()));
        discoveryPeerRepo = new DiscoveryPeerRepository();
        discoveryPingRepo = new DiscoveryPingRepository();
        discoveryStationCacheRepo = new DiscoveryStationCacheRepository();
        discoveryGroupCacheRepo = new DiscoveryGroupCacheRepository();
        discoveryBlocklistRepo = new DiscoveryBlocklistRepository();
        stationTrafficRepo = new StationTrafficRepository();
        pageHitRepo = new PageHitRepository();
        twoFactorRepo = new TwoFactorRepository();
        var eventFedRepo = new EventFederationRepository();
        var fedRepo = new FederationRepository();
        var memberSvc = newStationMemberService(accountRepo, null);
        var groupSvc = newMemberGroupService();
        var tagSvc = new UserTagService(
                userTagRepo, memberGroupRepo, memberRuleRepo, newGroupMemberships(), new DomainEventBus(Set.of()));
        memberNameResolver =
                new MemberNameResolver(memberSvc, accountRepo, eventFedRepo, fedRepo, stationRepo, groupSvc, tagSvc);
        memberIdentityFactory = new MemberIdentityFactory(stationRepo, memberLookupService, memberNameResolver);
        occurrenceCalendar = new OccurrenceCalendar(
                eventRepo, eventBreakRepo, eventDateCancellationRepo, eventDetachedDateRepo, stationRepo);
        memberEligibility = new StationMemberEligibility(memberGroupRepo, stationMemberRepo, userTagRepo);
        eventFieldRegistrationService = new EventFieldRegistrationService(
                eventRepo,
                eventFieldRepo,
                eventRegistrationRepo,
                occurrenceCalendar,
                new DomainEventBus(Set.of()),
                memberNameResolver);
        clusterInventoryService = new ClusterInventoryService(
                clusterRepo,
                inventoryRepo,
                itemMovementRepo,
                movementFlowService,
                stationRepo,
                stationMemberRepo,
                memberNameResolver);
        clusterDispatchService = new ClusterDispatchService(
                clusterRepo, stationRepo, inventoryRepo, itemMovementService, movementFlowService);
        selfCheckRepo = new SelfCheckRepository();
        inventoryCheckService = new InventoryCheckService(
                inventoryCheckRepo,
                inventoryRepo,
                stationMemberRepo,
                memberGroupRepo,
                accountRepo,
                memberIdentityFactory,
                new InventoryContainerService(containerRepo, containerKindRepo, inventoryRepo, itemCustodyService),
                itemCustodyService,
                inventoryService,
                selfCheckRepo,
                itemMovementService,
                new dev.chojo.ember.feature.inventory.service.ItemDefectService(
                        inventoryRepo,
                        itemMovementService,
                        mock(dev.chojo.ember.feature.station.service.StationService.class),
                        stationMemberRepo,
                        accountRepo,
                        procurementRepo,
                        new DomainEventBus(Set.of())));
        selfCheckNotifications = mock(Notifier.class);
        selfCheckService = new SelfCheckService(
                selfCheckRepo,
                inventoryCheckService,
                inventoryRepo,
                itemMovementRepo,
                stationMemberRepo,
                accountRepo,
                selfCheckNotifications);
        selfCheckReviewService = new SelfCheckReviewService(
                selfCheckRepo,
                inventoryCheckService,
                inventoryCheckRepo,
                inventoryRepo,
                containerRepo,
                stationMemberRepo,
                accountRepo,
                itemCustodyService,
                itemMovementService,
                selfCheckNotifications);
    }

    /**
     * Makes the given data source the one every repository reaches, wrapped the way the application
     * wraps it, so a service grouping its writes in a transaction behaves here exactly as it does in
     * production.
     */
    private static void installQueryConfiguration(DataSource source) {
        var config = QueryConfiguration.builder(source)
                .setThrowExceptions(true)
                .setRowMapperRegistry(new RowMapperRegistry().register(PostgresqlMapper.getDefaultMapper()))
                .build();
        QueryConfiguration.setDefault(Transactions.threadScoped(config));
    }

    /** A notifier over the shared repository, resolving cluster holders through the shared cluster service. */
    protected static Notifier newNotifier() {
        return new Notifier(notificationRepo, () -> clusterService, new ModuleAvailability(stationRepo, clusterRepo));
    }

    /**
     * The association storage service over the given backends, writing its history to the test database and
     * reaching every address it is given.
     *
     * @param factory  what builds the backends a move carries files to
     * @param resolver where the files of a station are found
     * @return the service
     */
    protected static ClusterStorageBackendService newClusterStorageBackendService(
            StorageBackendFactory factory, StorageBackendResolver resolver) {
        var configs = new ClusterStorageConfigRepository();
        var placements = new ClusterStationStorageRepository();
        var ownConfigs = new StationStorageConfigRepository();
        var audit = new StorageBackendAuditService(new StorageBackendAuditRepository());
        var retired = new RetiredVersions(configs, resolver);
        var migration = new StorageMigrationService(
                stationRepo, ownConfigs, placements, factory, resolver, new MigrationLockRegistry());
        return new ClusterStorageBackendService(
                clusterRepo,
                stationRepo,
                configs,
                placements,
                ownConfigs,
                new StationMoves(migration, ownConfigs, placements, audit, retired),
                resolver,
                new BackendValidation(
                        new CredentialCipher(Base64.getEncoder().encodeToString(new byte[32])),
                        TestRemoteUrlValidator.permissive()),
                new StorageProbeService(factory, audit),
                audit,
                retired);
    }

    /**
     * How many statements the body sends to the database.
     *
     * <p>Every connection handed out while the body runs is watched, and each statement it prepares
     * counts once. The shared configuration is put back afterwards, also when the body fails.
     *
     * @param body the work to measure
     * @return the number of statements it prepared
     */
    protected static int countStatements(Runnable body) {
        var counting = new StatementCountingDataSource(dataSource);
        installQueryConfiguration(counting);
        try {
            body.run();
        } finally {
            installQueryConfiguration(dataSource);
        }
        return counting.statements();
    }

    /**
     * Cell descriptions over a media library that knows no file and a station that knows no page,
     * for tests that show neither a picture nor a card linking to a page and so have nothing to
     * fill in.
     */
    protected static CellDescriptions noCellDescriptions() {
        return new CellDescriptions(mock(MediaLibraryService.class), (stationId, pageUid) -> Optional.empty());
    }

    /**
     * The block store over the shared repositories, checking what news and event blocks name the
     * way the application does.
     */
    protected static ContentBlockService contentBlocks() {
        return new ContentBlockService(
                contentContainerRepo, Set.of(new NewsBlockReferences(newsRepo), new EventBlockReferences(eventRepo)));
    }

    /**
     * The profile answer core over the shared repositories, with both owners bound.
     *
     * @param notifier where the station's owner notifies its member management of a change
     * @param eventBus where the association's owner notifies the member it wrote to
     * @return the core
     */
    protected static ProfileFieldCore newProfileFieldCore(Notifier notifier, DomainEventBus eventBus) {
        return new ProfileFieldCore(
                Map.of(
                        FieldOrigin.STATION,
                        new StationProfileFields(profileFieldRepo, memberGroupRepo, accountRepo, notifier),
                        FieldOrigin.CLUSTER,
                        new AssociationProfileFields(clusterProfileFieldRepo, stationRepo, clusterRepo, eventBus)),
                profileFieldChangeRepo,
                stationMemberRepo,
                memberPermissionResolver,
                eventBus,
                RepositoryTestBase::newSelfAnsweredRules);
    }

    /**
     * The station's profile field service over the shared repositories and the given core.
     *
     * @param core the answer core it hands answers to
     * @return the service
     */
    protected static ProfileFieldService newProfileFieldService(ProfileFieldCore core) {
        return new ProfileFieldService(
                profileFieldRepo,
                profileFieldChangeRepo,
                stationMemberRepo,
                accountRepo,
                memberGroupRepo,
                core,
                new GenderFields(core, stationRepo),
                new StationFieldSetRepository(),
                memberRuleRepo,
                newSelfAnsweredRules());
    }

    /**
     * Runs a call that must be refused and checks the refusal it raised.
     *
     * @param refusal what the call is to be refused with
     * @param call    the call
     * @return the refusal raised, for a test that checks its detail as well
     */
    protected static RefusalResponse assertRefused(Refusal refusal, Executable call) {
        var refused = assertThrows(RefusalResponse.class, call);
        assertEquals(refusal, refused.refusal());
        return refused;
    }

    /**
     * The list of answers owed, over the shared repositories.
     *
     * @return the service
     */
    protected static AwaitingAnswers awaitingAnswers() {
        return new AwaitingAnswers(eventRepo, eventRegistrationRepo, occurrenceCalendar);
    }

    /**
     * The appointment field service over the shared repositories.
     *
     * @return the service
     */
    protected static EventFieldService newEventFieldService() {
        return new EventFieldService(
                eventFieldRepo,
                stationMemberRepo,
                memberEligibility,
                eventRepo,
                attendanceRepo,
                eventFieldRegistrationService,
                new EventGroupRepository(),
                occurrenceCalendar);
    }

    /**
     * Who hears about an appointment or event group as the people running it, over this class's
     * repositories.
     *
     * @return the runners
     */
    protected static EventRunners newEventRunners() {
        return new EventRunners(eventRepo, new EventGroupRepository(), newEventAuthority());
    }

    /**
     * The authority over who may run an event, over this class's repositories.
     */
    protected static EventAuthority newEventAuthority() {
        return new EventAuthority(
                new EventCategoryService(eventCategoryRepo, restrictionService),
                new EventGroupSettingsRepository(),
                restrictionService);
    }

    /**
     * The event group service over the shared repositories.
     *
     * @return the service
     */
    protected static EventGroupService newEventGroupService() {
        return new EventGroupService(
                new EventGroupRepository(),
                eventRepo,
                restrictionService,
                occurrenceCalendar,
                new EventGroupQuestionService(new EventRegistrationFieldRepository(), memberEligibility),
                newEventFieldService());
    }

    /**
     * The rules every event group sign-up passes, over the shared repositories.
     *
     * @return the rules
     */

    /**
     * The waiting list of event groups, wired to the test database.
     *
     * @param registrations the registrations whoever moves up is recorded through
     * @param bus           where whoever moves up is announced
     * @return the waiting list
     */
    protected static EventGroupQueue newEventGroupQueue(EventRegistrationService registrations, DomainEventBus bus) {
        var queue = new RegistrationQueueRepository();
        return new EventGroupQueue(
                newEventGroupSignUpRules(),
                new EventGroupRegistrationRepository(),
                new EventGroupPartnerRepository(),
                new PartnerPlacesRepository(),
                eventRegistrationRepo,
                queue,
                new QueuePlacement(queue, eventRegistrationRepo),
                registrations,
                bus,
                memberNameResolver);
    }

    /**
     * The partner places of appointments and event groups, wired to the test database.
     *
     * @return the service
     */
    protected static PartnerPlacesService newPartnerPlacesService() {
        return new PartnerPlacesService(
                new PartnerPlacesRepository(),
                new EventFederationRepository(),
                new FederationRepository(),
                new EventGroupPartnerRepository());
    }

    protected static EventGroupSignUpRules newEventGroupSignUpRules() {
        return new EventGroupSignUpRules(
                newEventGroupService(),
                new EventGroupRepository(),
                eventRepo,
                occurrenceCalendar,
                new EventCapacity(new RegistrationQueueRepository()));
    }

    private static EventGroupCommentTarget eventGroupCommentTarget() {
        var eventGroups = newEventGroupService();
        return new EventGroupCommentTarget(
                eventGroups,
                new EventGroupGuards(eventGroups, new GuardianPolicy(stationMemberRepo), newEventAuthority()),
                newEventRunners());
    }

    /**
     * The comment service over the shared repositories, with a target bound for every kind that
     * goes through it, publishing to the given bus.
     *
     * @param eventBus where the comment and mention events go
     * @return the service
     */
    protected static CommentService newCommentService(DomainEventBus eventBus) {
        var events = newEventServices(new DomainEventBus(Set.of()));
        var visibility =
                new EventVisibility(events.crud(), events.restriction(), new GuardianPolicy(stationMemberRepo));
        Map<CommentEntityType, CommentTarget> targets = Map.of(
                CommentEntityType.EVENT,
                new EventCommentTarget(events.crud(), visibility, newEventRunners()),
                CommentEntityType.KB,
                new KbCommentTarget(knowledgeBaseRepo),
                CommentEntityType.NEWS,
                new NewsCommentTarget(newNewsService(new DomainEventBus(Set.of()))),
                CommentEntityType.BOARD_TICKET,
                ticketCommentTarget(),
                CommentEntityType.EVENT_GROUP,
                eventGroupCommentTarget());
        return new CommentService(
                commentRepo,
                targets,
                eventBus,
                newStationMemberService(null, null),
                stationRepo,
                new CommentMentions(memberLookupService, eventBus));
    }

    /**
     * The news service over the shared repositories, publishing to the given bus.
     *
     * @param eventBus where the news events go
     * @return the service
     */
    protected static NewsService newNewsService(DomainEventBus eventBus) {
        return new NewsService(
                newsRepo,
                contentBlocks(),
                noCellDescriptions(),
                stationRepo,
                restrictionService,
                eventBus,
                stationMemberRepo,
                memberLookupService,
                memberNameResolver);
    }

    /**
     * The board ticket comment target over the shared repositories. Its ticket service announces
     * ticket changes to nobody and keeps no attachments.
     */
    private static TicketCommentTarget ticketCommentTarget() {
        var memberService = newStationMemberService(null, null);
        var boards = new BoardService(
                boardRepo,
                memberService,
                newMemberGroupService(),
                new UserTagService(
                        userTagRepo,
                        memberGroupRepo,
                        memberRuleRepo,
                        newGroupMemberships(),
                        new DomainEventBus(Set.of())),
                privateTags);
        var tickets = new BoardTicketService(
                boardTicketRepo,
                boardRepo,
                boards,
                new DomainEventBus(Set.of()),
                memberService,
                memberIdentityFactory,
                memberNameResolver,
                mock(BoardAttachmentService.class));
        return new TicketCommentTarget(tickets, boards, new BoardRouteGuards(boards, tickets, memberIdentityFactory));
    }

    /**
     * Builds a {@link StationMemberService} over the shared repositories and lookup service, so no
     * test has to repeat the fixed half of its constructor argument list.
     */
    protected static StationMemberService newStationMemberService(
            AccountRepository accountRepository, AuthService authService) {
        return newStationMemberService(accountRepository, authService, mock(DocumentService.class));
    }

    /**
     * The same, with a document service that can be watched.
     *
     * <p>Deleting a member takes their documents with them, so a test about deletion needs to see
     * that happen rather than mock it away by accident.
     */
    protected static StationMemberService newStationMemberService(
            AccountRepository accountRepository, AuthService authService, DocumentService documentService) {
        return new StationMemberService(
                stationMemberRepo,
                stationRepo,
                accountRepository,
                authService,
                memberLookupService,
                documentService,
                new AccountReach(accountRepository),
                new ModuleAvailability(stationRepo, clusterRepo),
                new DomainEventBus(Set.of()));
    }

    /**
     * The event domain's services, wired against this class's repositories. Tests take the one they
     * exercise instead of repeating the construction, which differs per service.
     */
    protected record EventServices(
            EventCrudService crud,
            EventOccurrenceService occurrence,
            EventCategoryService category,
            EventBreakService breaks,
            EventRestrictionService restriction,
            EventFieldDefaultService fieldDefault,
            EventRegistrationService registration,
            EventReminderService reminder,
            EquipmentNeedService equipmentNeeds,
            EquipmentAvailabilityService equipmentAvailability,
            LoanService lending,
            EventCancellationService cancellation,
            OccurrenceCalendar calendar) {}

    /**
     * Builds the event domain's services over the shared repositories.
     *
     * <p>Lending is built here too: the availability function reads the appointments, and cancelling
     * an appointment withdraws what it asked of a partner, so a test that walks either needs both.
     */
    protected static EventServices newEventServices(DomainEventBus eventBus) {
        var breakService = new EventBreakService(eventBreakRepo);
        var calendar = new OccurrenceCalendar(
                eventRepo, eventBreakRepo, eventDateCancellationRepo, eventDetachedDateRepo, stationRepo);
        var availability =
                new EquipmentAvailabilityService(equipmentAvailabilityRepo, equipmentNeedRepo, eventRepo, calendar);
        var lending = newLoanService(eventBus, availability);
        var release = new EquipmentReleaseService(equipmentNeedRepo, lending);
        var crudService = new EventCrudService(
                eventRepo,
                eventBus,
                release,
                restrictionService,
                new AttendanceTemplateGuards(attendanceRepo),
                new EventGroupRepository());
        var cancellation =
                new EventCancellationService(eventRepo, eventDateCancellationRepo, calendar, release, eventBus);
        return new EventServices(
                crudService,
                new EventOccurrenceService(crudService, calendar, new EventGroupRepository()),
                new EventCategoryService(eventCategoryRepo, restrictionService),
                breakService,
                new EventRestrictionService(eventRepo, restrictionService),
                new EventFieldDefaultService(
                        eventFieldDefaultRepo,
                        eventRepo,
                        new EventTemplateRepository(),
                        attendanceRepo,
                        new AttendanceTemplateGuards(attendanceRepo)),
                new EventRegistrationService(
                        eventRegistrationRepo,
                        new EventRegistrationFieldRepository(),
                        eventRepo,
                        eventBus,
                        memberNameResolver,
                        TestEventPlaces.of(eventRegistrationRepo, eventBus)),
                new EventReminderService(eventReminderRepo),
                new EquipmentNeedService(
                        equipmentNeedRepo,
                        equipmentAvailabilityRepo,
                        availability,
                        crudService,
                        lineTargetService,
                        calendar),
                availability,
                lending,
                cancellation,
                calendar);
    }

    /**
     * A signed-in session of the given member holding the given permissions, for a service that
     * decides by who is asking.
     */
    protected static UserSession signedIn(StationMember member, StationPermission... permissions) {
        return new UserSession(
                new Account(
                        member.accountId() != null ? member.accountId() : 0,
                        null,
                        "session@test.com",
                        null,
                        "Session",
                        "Holder",
                        true,
                        null,
                        "Session Holder",
                        null,
                        null),
                1,
                member.stationId(),
                stationRepo.requireUid(member.stationId()),
                member,
                Set.of(permissions),
                Set.of(),
                null);
    }

    /**
     * The session of the given member acting at their station, holding the given permissions, for a
     * service that works at a station.
     */
    protected static StationSession stationSession(StationMember member, StationPermission... permissions) {
        return StationSession.of(signedIn(member, permissions));
    }

    /** Who may do what with a station's finances, over the shared repositories. */
    protected static FinanceAccessService financeAccess() {
        return new FinanceAccessService(
                new FinanceAccountRepository(),
                new FinanceFundRepository(),
                restrictionService,
                new FinanceBudgetRepository());
    }

    /**
     * The payment codes of invoices, over the shared repositories.
     *
     * @return the codes
     */
    protected static InvoicePaymentCodes invoicePaymentCodes() {
        return new InvoicePaymentCodes(
                new FinanceAccessService(
                        new FinanceAccountRepository(),
                        new FinanceFundRepository(),
                        restrictionService,
                        new FinanceBudgetRepository()),
                new FinanceAddressBookRepository(),
                new PaymentCodeService(),
                financeBankReads(),
                new FinanceReimbursementRepository(),
                new FinanceAccountRepository(),
                new FinanceHolderRepository());
    }

    /**
     * Who reads the bank details of the address book and of members, over the shared repositories.
     *
     * @return the reads
     */
    protected static FinanceBankReads financeBankReads() {
        return new FinanceBankReads(
                new FinanceAccessService(
                        new FinanceAccountRepository(),
                        new FinanceFundRepository(),
                        restrictionService,
                        new FinanceBudgetRepository()),
                new FinanceAddressBookRepository(),
                financeChanges(),
                stationRepo);
    }

    /**
     * The finance change log over the shared repositories.
     *
     * @return the log
     */
    protected static FinanceChangeLog financeChanges() {
        return new FinanceChangeLog(
                new FinanceChangeRepository(), new FinanceCategoryRepository(), new FinanceFundRepository());
    }

    /**
     * The claim service over the shared repositories and the given bookings.
     *
     * @param bookings the booking service the payments are booked with
     * @return the service
     */
    protected static FinanceClaimService claimService(FinanceBookingService bookings) {
        return new FinanceClaimService(
                new FinanceClaimRepository(),
                bookings,
                financeChanges(),
                new StationRepository(),
                new FinanceInvoiceRepository());
    }

    /** The system as the finance change log records it, for finance calls a test makes without a member. */
    protected static final ChangeActor SYSTEM_ACTOR = ChangeActor.system("test");

    /**
     * A member of a station as the finance change log records them, for calls made without a session.
     *
     * @param memberId the member
     * @return the actor
     */
    protected static ChangeActor changedBy(int memberId) {
        return new ChangeActor.Member(memberId, "Member " + memberId);
    }

    /**
     * Who a member acts as on their station's finances, read the way a route reads it.
     *
     * @param session the member
     * @return the actor
     */
    protected static FinanceActor financeActor(StationSession session) {
        return financeAccess().actorOf(session);
    }

    /**
     * The group membership service over this class's repositories, for the services that put members
     * into groups on their own. Nobody asks it for a step-up and it names nobody, because the flows
     * that use it are automatic.
     */
    protected static GroupMembershipService newGroupMemberships() {
        return new GroupMembershipService(
                memberGroupRepo,
                stationMemberRepo,
                memberRuleRepo,
                mock(StepUpGuard.class),
                () -> mock(MemberNameResolver.class),
                new DomainEventBus(Set.of()));
    }

    /**
     * The group service over this class's repositories, its memberships from {@link #newGroupMemberships()},
     * so removing a group asks nobody for a step-up.
     */
    protected static MemberGroupService newMemberGroupService() {
        return new MemberGroupService(
                memberGroupRepo,
                stationMemberRepo,
                userTagRepo,
                memberRuleRepo,
                newGroupMemberships(),
                newSelfAnsweredRules(),
                new DomainEventBus(Set.of()));
    }

    /** The guard against groups granting permissions from answers members give themselves, over this class's repositories. */
    protected static SelfAnsweredRules newSelfAnsweredRules() {
        return new SelfAnsweredRules(profileFieldRepo, memberGroupRepo, memberRuleRepo);
    }

    /**
     * The lending service over this class's repositories. The remote half is a stub: nothing here
     * reaches another instance, and every path these tests walk is local.
     */
    protected static LoanService newLoanService(DomainEventBus eventBus, EquipmentAvailabilityService availability) {
        return newLoanService(eventBus, availability, Mockito.mock(FederationHttpClient.class));
    }

    /**
     * The lending service with a remote half the caller can drive, for the tests that walk the
     * server-to-server path. Partners on this instance are answered by the service's own serving
     * functions, as in the application.
     */
    protected static LoanService newLoanService(
            DomainEventBus eventBus, EquipmentAvailabilityService availability, FederationHttpClient httpClient) {
        return newLending(eventBus, availability, httpClient).lending();
    }

    /**
     * Puts stations on the clock the test reads, so the day the database works out for a station is the
     * day {@link LocalDate#now()} gives the test, at any hour of it.
     *
     * @param stations the stations a test reads today for
     */
    protected static void onTheTestClock(Station... stations) {
        for (var station : stations)
            stationRepo.updateTimezone(station.id(), ZoneId.systemDefault().getId());
    }

    /**
     * A lending service with its catalog over this class's repositories, both answering partners on this
     * instance as in the application.
     *
     * @param lending   the loans of a station
     * @param federated the lending between stations on top of them
     * @param catalog the catalog built on it
     */
    protected record LendingWithCatalog(
            LoanService lending, FederatedLendingService federated, LendingCatalogService catalog) {}

    /** Builds {@link LendingWithCatalog} with the given client to partners on other instances. */
    protected static LendingWithCatalog newLendingWithCatalog(
            DomainEventBus eventBus, EquipmentAvailabilityService availability, FederationHttpClient httpClient) {
        return newLending(eventBus, availability, httpClient);
    }

    /** Builds {@link LendingWithCatalog} with a stubbed remote half. */
    protected static LendingWithCatalog newLendingWithCatalog(
            DomainEventBus eventBus, EquipmentAvailabilityService availability) {
        return newLending(eventBus, availability, Mockito.mock(FederationHttpClient.class));
    }

    private static LendingWithCatalog newLending(
            DomainEventBus eventBus, EquipmentAvailabilityService availability, FederationHttpClient httpClient) {
        var federationRepo = new FederationRepository();
        var federation = TestFederationServices.of(federationRepo, stationRepo);
        var transport = new FederationTestTransport(httpClient, federationRepo, stationRepo);
        var wiredLending = TestLending.of(
                new LendingRepository(),
                transport.transport(),
                federation,
                stationRepo,
                inventoryRepo,
                clusterRepo,
                itemCustodyService,
                borrowedGearService,
                inventoryShareService,
                artRepo,
                lineTargetService,
                availability,
                eventBus,
                new InventorySearchService(new InventorySearchRepository(), stationRepo),
                memberNameResolver);
        var lending = wiredLending.loans();
        var lendingFederated = wiredLending.federated();
        var catalog = new LendingCatalogService(
                new LendingCatalog(
                        lending,
                        inventoryRepo,
                        artRepo,
                        stationRepo,
                        availability,
                        new InventorySetRepository(),
                        fieldDefinitionService),
                lendingFederated,
                inventoryShareService,
                stationRepo,
                federation,
                transport.transport(),
                new FederationFanout(new TaskScheduler()),
                new LendingPeriods(new LendingSettingsRepository()));
        transport.serve(lendingFederated, catalog);
        return new LendingWithCatalog(lending, lendingFederated, catalog);
    }

    /**
     * Closes this class's connection pool so its connections are returned to the shared container.
     * Without it, every test class would leak a pool against the one Postgres instance and exhaust
     * its connection limit once enough classes have run in a single fork.
     */
    @AfterAll
    static void teardownDatabase() throws Exception {
        if (dataSource instanceof AutoCloseable closeable) {
            closeable.close();
        }
    }

    /**
     * The claim an invoice owns or bills.
     *
     * @param invoiceId the invoice
     * @return the claim's id
     */
    protected static int invoiceClaim(int invoiceId) {
        return new FinanceInvoiceRepository().findById(invoiceId).orElseThrow().claimId();
    }

    /**
     * The claim a dues entry owns.
     *
     * @param entryId the entry
     * @return the claim's id
     */
    protected static int duesClaim(int entryId) {
        return new FinanceClaimRepository()
                .findByDuesEntry(entryId)
                .orElseThrow()
                .id();
    }

    /**
     * The copies of dues partner stations collect here, reporting over the given transport, with reports sent on the
     * calling thread.
     *
     * @param bookings  the bookings
     * @param transport where reports go
     * @return the service
     */
    protected static FinancePartnerClaimService partnerClaims(
            FinanceBookingService bookings, FederationTransport transport) {
        var categoryRepo = new FinanceCategoryRepository();
        var duesRepo = new FinanceDuesRepository();
        var categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                new FinanceBookingRepository(),
                new FinanceInvoiceRepository(),
                duesRepo,
                new StationRepository(),
                new ProfileFieldRepository(),
                financeChanges());
        return new FinancePartnerClaimService(
                new FinanceClaimRepository(),
                claimService(bookings),
                bookings,
                categories,
                new FinanceFundRepository(),
                new FederationRepository(),
                transport,
                Runnable::run);
    }

    /**
     * The copies of dues partner stations collect here, for a test without partners to report to.
     *
     * @param bookings the bookings
     * @return the service
     */
    protected static FinancePartnerClaimService partnerClaims(FinanceBookingService bookings) {
        return partnerClaims(bookings, mock(FederationTransport.class));
    }

    /**
     * The claims of accounts paid through their owners, over the given owner services.
     *
     * @param invoices      the invoices
     * @param payments      the payments of invoices
     * @param dues          the dues
     * @param partnerClaims the partner stations' copied dues
     * @return the service
     */
    protected static FinanceClaimPayments claimPayments(
            FinanceInvoiceService invoices,
            FinanceInvoicePaymentService payments,
            FinanceDuesService dues,
            FinancePartnerClaimService partnerClaims) {
        return new FinanceClaimPayments(
                new FinanceClaimRepository(),
                invoices,
                payments,
                new FinanceDuesRepository(),
                dues,
                partnerClaims,
                new FinanceBookingRepository());
    }
}
