/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.storage.transfer;

import dev.chojo.ember.api.ApiJsonMapper;
import dev.chojo.ember.api.MemberIdentity;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.api.refusal.StationRefusal;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.conf.file.elements.Storage;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.account.service.AvatarService;
import dev.chojo.ember.feature.accountlink.service.TestAccountLinks;
import dev.chojo.ember.feature.board.entity.TicketPriority;
import dev.chojo.ember.feature.board.service.BoardAttachmentService;
import dev.chojo.ember.feature.documents.entity.Document;
import dev.chojo.ember.feature.documents.entity.DocumentTag;
import dev.chojo.ember.feature.documents.entity.SealedVersion;
import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.documents.repository.SealedVersionRepository;
import dev.chojo.ember.feature.documents.service.DocumentDoor;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.equipment.repository.EquipmentAvailabilityRepository;
import dev.chojo.ember.feature.equipment.repository.EquipmentNeedRepository;
import dev.chojo.ember.feature.equipment.service.EquipmentAvailabilityService;
import dev.chojo.ember.feature.events.repository.EventGroupRepository;
import dev.chojo.ember.feature.federation.contract.FederationContractVersions;
import dev.chojo.ember.feature.federation.entity.LendingMessage;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingRequestItem;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingStatus;
import dev.chojo.ember.feature.federation.service.FederationHttpClient;
import dev.chojo.ember.feature.federation.service.LendingUidClashes;
import dev.chojo.ember.feature.federation.service.MovedStationSwitchover;
import dev.chojo.ember.feature.federation.service.PartnersLeftBehind;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.federationgroup.transport.GroupsOnTheMove;
import dev.chojo.ember.feature.finance.entity.ChangeActorKind;
import dev.chojo.ember.feature.finance.entity.DuesJoinRule;
import dev.chojo.ember.feature.finance.entity.DuesStatus;
import dev.chojo.ember.feature.finance.entity.ExemptionKind;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.entity.FinanceDuesRate;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.TransferDraft;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesFeeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceEventBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinancePartnerRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceShareRepository;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceYearRepository;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceBookingService;
import dev.chojo.ember.feature.finance.service.FinanceReceiptTemplates;
import dev.chojo.ember.feature.finance.service.FinanceStatementService;
import dev.chojo.ember.feature.finance.service.PayeeNames;
import dev.chojo.ember.feature.generator.entity.FontStyle;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.repository.DocumentFontRepository;
import dev.chojo.ember.feature.generator.repository.DocumentTemplateRepository;
import dev.chojo.ember.feature.generator.repository.LetterEdgeRepository;
import dev.chojo.ember.feature.generator.repository.PdfTemplateRepository;
import dev.chojo.ember.feature.generator.repository.TemplateStationUseRepository;
import dev.chojo.ember.feature.generator.service.DocumentIssuerService;
import dev.chojo.ember.feature.generator.service.DocumentTemplateService;
import dev.chojo.ember.feature.generator.service.LetterChecks;
import dev.chojo.ember.feature.generator.service.PdfTemplateService;
import dev.chojo.ember.feature.generator.service.TemplateChecks;
import dev.chojo.ember.feature.generator.service.TemplateRequestBuilder;
import dev.chojo.ember.feature.generator.service.font.DocumentFontService;
import dev.chojo.ember.feature.generator.service.font.FontLibrary;
import dev.chojo.ember.feature.generator.service.font.TestFonts;
import dev.chojo.ember.feature.generator.service.pdf.TestPdfs;
import dev.chojo.ember.feature.inventory.entity.BorrowedItem;
import dev.chojo.ember.feature.inventory.entity.BorrowedPiece;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemCustody;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.knowledgebase.entity.KbFileType;
import dev.chojo.ember.feature.knowledgebase.service.KbFilePictureService;
import dev.chojo.ember.feature.knowledgebase.service.KbFileStorageService;
import dev.chojo.ember.feature.knowledgebase.service.KbIconService;
import dev.chojo.ember.feature.knowledgebase.service.TextCompressionPolicy;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.lending.entity.LoanMessage;
import dev.chojo.ember.feature.lending.entity.PriceUnit;
import dev.chojo.ember.feature.lending.entity.RentalSettings;
import dev.chojo.ember.feature.lending.entity.SenderKind;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.RentalSettingsRepository;
import dev.chojo.ember.feature.mailimport.repository.MailMailboxRepository;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.media.image.ImageProfile;
import dev.chojo.ember.feature.media.service.ImageVariants;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.media.service.MediaStorageService;
import dev.chojo.ember.feature.members.entity.FieldOrigin;
import dev.chojo.ember.feature.members.entity.FilterTableType;
import dev.chojo.ember.feature.members.entity.Permission;
import dev.chojo.ember.feature.members.entity.ProfileAuthor;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.entity.SavedFilter;
import dev.chojo.ember.feature.members.route.TransferRoutes;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.repository.AccountAiCredentialRepository;
import dev.chojo.ember.feature.quiz.repository.AiProviderRepository;
import dev.chojo.ember.feature.quiz.service.AiCredentialService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionImageService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionPictureService;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.signing.entity.SealLevel;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationOverviewRepository;
import dev.chojo.ember.feature.station.service.StationExportService;
import dev.chojo.ember.feature.station.service.StationImportService;
import dev.chojo.ember.feature.station.service.StationTransferService;
import dev.chojo.ember.feature.station.transfer.AccountCredentialTableImporter;
import dev.chojo.ember.feature.station.transfer.AccountTableImporter;
import dev.chojo.ember.feature.station.transfer.ActiveImports;
import dev.chojo.ember.feature.station.transfer.DisabledModuleTableImporter;
import dev.chojo.ember.feature.station.transfer.DocumentSearchTableImporter;
import dev.chojo.ember.feature.station.transfer.ImportProgress;
import dev.chojo.ember.feature.station.transfer.SharedStorageFiles;
import dev.chojo.ember.feature.station.transfer.StationTableImporter;
import dev.chojo.ember.feature.station.transfer.TransferFileImporter;
import dev.chojo.ember.feature.station.transfer.TransferPace;
import dev.chojo.ember.feature.storage.backend.StorageBackendResolver;
import dev.chojo.ember.feature.storage.backend.local.LocalStorageBackend;
import dev.chojo.ember.feature.storage.credential.CredentialCipher;
import dev.chojo.ember.feature.storage.credential.StoredCredentials;
import dev.chojo.ember.feature.storage.entity.StationStorageBackendConfig;
import dev.chojo.ember.feature.storage.entity.StorageCategory;
import dev.chojo.ember.feature.storage.entity.StorageScope;
import dev.chojo.ember.feature.storage.entity.Variant;
import dev.chojo.ember.feature.storage.repository.StationStorageConfigRepository;
import dev.chojo.ember.feature.storage.service.StationTransferFileService;
import dev.chojo.ember.feature.storage.service.StorageQuotaService;
import dev.chojo.ember.feature.storage.service.StorageService;
import dev.chojo.ember.feature.storage.service.TransferBackendDescriptorService;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.owner.Owner;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.Sha256;
import dev.chojo.ember.util.TestFederationServices;
import dev.chojo.ember.util.TestRemoteUrlValidator;
import dev.chojo.ember.util.TestStationKeys;
import dev.chojo.ember.util.WebpEncoder;
import io.javalin.Javalin;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import javax.imageio.ImageIO;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.mock;

/**
 * End-to-end acceptance pass for the cross-instance transfer flow described in storage-backends
 * §18. Boots a Javalin server that serves the source-side endpoints over real HTTP, then runs the
 * destination's {@link StationImportService} against it and asserts on the resulting state:
 * file bytes carried over for LOCAL stations, credentials re-encrypted for station-owned remote
 * backends, avatars carried for newly-created accounts, and the read-only flag handled correctly.
 */
class StationTransferAcceptanceTest extends RepositoryTestBase {

    private static final byte[] ONE_PIXEL_PNG = Base64.getDecoder()
            .decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNgAAIAAAUAAeImBZsAAAAASUVORK5CYII=");

    private static Path sharedDataRoot;
    private static LocalStorageBackend sharedBackend;
    private static StorageService storageService;
    private static AvatarService avatarService;
    private static MediaStorageService mediaStorageService;
    private static ImageVariants images;
    private static DocumentService documents;
    private static StationStorageConfigRepository configRepo;
    private static CredentialCipher credentialCipher;
    private static KbFileStorageService wikiFiles;
    private static KbFilePictureService wikiPictures;
    private static KbIconService folderIcons;
    private static DocumentFontRepository fontRepo;
    private static FontLibrary fontLibrary;
    private static DocumentFontService fonts;
    private static BoardAttachmentService boardAttachments;
    private static QuizQuestionImageService quizPictures;
    private static QuizQuestionPictureService quizExtraPictures;
    private static DocumentTemplateService templates;
    private static PdfTemplateService pdfTemplates;

    private static StationExportService exportService;
    private static StationImportService importService;

    private static Javalin server;
    private static String baseUrl;

    @BeforeAll
    static void setupTransferHarness() throws Exception {
        sharedDataRoot = Files.createTempDirectory("ember-transfer-acceptance");
        sharedBackend = new LocalStorageBackend(sharedDataRoot);
        StorageBackendResolver resolver = new StorageBackendResolver(sharedBackend);
        storageService = new StorageService(resolver, sharedBackend);
        images = new ImageVariants(storageService);
        avatarService = new AvatarService(images);
        mediaStorageService = new MediaStorageService(storageService, stationRepo, sharedBackend);
        setupFileOwners(sharedBackend);

        configRepo = new StationStorageConfigRepository();
        credentialCipher = new CredentialCipher(Base64.getEncoder().encodeToString(new byte[32]));
        var backendImporter = new TransferBackendImporter(configRepo, credentialCipher, resolver);
        var descriptorService = new TransferBackendDescriptorService(configRepo, credentialCipher);

        exportService = new SeparateDatabaseExport();
        var fileImporter = new TransferFileImporter(storageService, avatarService, images, mediaStorageService);
        documents = newDocumentService(storageService);
        var stationImporter = new StationTableImporter(stationRepo);
        importService = new StationImportService(
                stationRepo,
                exportService,
                new Api(),
                backendImporter,
                fileImporter,
                new SharedStorageFiles(resolver),
                TestStationKeys.partnerFixup(
                        new FederationRepository(), org.mockito.Mockito.mock(FederationHttpClient.class)),
                TestStationKeys.transfer(),
                TestStationKeys.partnersLeftBehind(),
                mock(GroupsOnTheMove.class),
                new LendingUidClashes(new LendingRepository()),
                TestStationKeys.aiKeyTransfer(),
                TestRemoteUrlValidator.permissive(),
                TestRemoteUrlValidator.permissiveOutbound(),
                TransferPace.unthrottled(),
                stationImporter,
                Set.of(
                        stationImporter,
                        new AccountTableImporter(accountRepo, stationMemberRepo),
                        new AccountCredentialTableImporter(accountRepo, passkeyModeService),
                        new DisabledModuleTableImporter(stationRepo),
                        new DocumentSearchTableImporter(documents)),
                accountRepo,
                org.mockito.Mockito.mock(dev.chojo.ember.feature.account.service.AuthService.class),
                TestAccountLinks.importedLinks(accountRepo, stationRepo, stationMemberRepo),
                new ActiveImports(),
                new TaskScheduler(),
                new DomainEventBus(Set.of()));

        var transferRoutes = new TransferRoutes(
                exportService,
                importService,
                new StationTransferService(
                        stationRepo,
                        exportService,
                        new MovedStationSwitchover(
                                new FederationRepository(),
                                TestStationKeys.partnerFixup(new FederationRepository(), null),
                                TestStationKeys.store(),
                                new LendingRepository(),
                                inventoryRepo),
                        mock(GroupsOnTheMove.class)));
        var assetRoutes = new StationTransferAssetRoutes(
                exportService,
                descriptorService,
                new StationTransferFileService(stationRepo, storageService),
                avatarService);

        server = Javalin.create(config -> {
            config.jsonMapper(ApiJsonMapper.forApi(stationRepo, clusterRepo));
            for (Routes r : new Routes[] {assetRoutes, transferRoutes}) {
                r.register(config.routes, "/api/v1");
            }
        });
        server.start(0);
        baseUrl = "http://localhost:" + server.port();
    }

    /**
     * The services that keep files named by the id of a row, over the harness's storage, so a test can
     * file through them at the source and read back through them at the destination.
     */
    private static void setupFileOwners(LocalStorageBackend backend) {
        wikiFiles = new KbFileStorageService(
                storageService, stationRepo, backend, new TextCompressionPolicy(new Storage()));
        wikiPictures = new KbFilePictureService(images, wikiFiles, stationRepo, knowledgeBaseRepo);
        folderIcons = new KbIconService(images, stationRepo);
        boardAttachments = new BoardAttachmentService(storageService, stationRepo, backend);
        quizPictures = new QuizQuestionImageService(images, stationRepo);
        quizExtraPictures = new QuizQuestionPictureService(quizQuestionPictureRepo, images, stationRepo);

        fontRepo = new DocumentFontRepository();
        fontLibrary = newFontLibrary(storageService);
        fonts = new DocumentFontService(
                fontRepo,
                fontLibrary,
                storageService,
                new StorageQuotaService(storageUsageRepo, new Storage(), new DomainEventBus(Set.of())));
        setupTemplates();
    }

    /** The document templates of a station, with the PDFs PDF templates fill, over the harness's storage. */
    private static void setupTemplates() {
        var templateRepository = new DocumentTemplateRepository();
        var pdfRepository = new PdfTemplateRepository();
        var uses = new TemplateStationUseRepository();
        var catalogue = newPlaceholderCatalogue();
        var issuers = new DocumentIssuerService(stationMemberRepo, uses);
        var checks = new TemplateChecks(
                templateRepository,
                pdfRepository,
                new LetterChecks(
                        contentBlocks(),
                        org.mockito.Mockito.mock(MediaLibraryService.class),
                        new LetterEdgeRepository()),
                stationRepo,
                catalogue,
                fontLibrary,
                newOwnerStores(),
                issuers);
        templates = new DocumentTemplateService(
                templateRepository, pdfRepository, uses, checks, restrictionService, catalogue, newOwnerStores());
        pdfTemplates = new PdfTemplateService(
                templates, templateRepository, pdfRepository, newDocumentIntake(), storageService, newOwnerStores());
    }

    @AfterAll
    static void shutdownHarness() throws IOException {
        if (server != null) server.stop();
        if (sharedDataRoot != null) deleteRecursive(sharedDataRoot);
    }

    /**
     * End-to-end LOCAL transfer: a source station with a page file is exported via real HTTP,
     * pulled by the destination import, and reappears under the destination station's scope with
     * identical bytes. Confirms the descriptor, listing, streaming, and storage-facade write
     * paths all line up and that no override row is left behind on the destination.
     */
    @Test
    void localTransferCopiesFiles() throws Exception {
        Station source = stationRepo.create("Source LOCAL");
        byte[] fileBytes = "hello world".getBytes(StandardCharsets.UTF_8);
        String contentHash = MediaStorageService.hash(fileBytes);
        mediaStorageService.store(source.id(), contentHash, fileBytes, "text/plain");

        String token = rawToken(exportService.createTransferToken(source.id()));

        var importResult = importService.startRemoteImport(baseUrl, token);
        waitForImport(importResult.stationId());

        int destinationId = importResult.stationId();
        var carried = libraryOriginal(destinationId, contentHash);
        assertTrue(carried.isPresent(), "destination should carry the file");
        assertArrayEquals(fileBytes, carried.get().data(), "bytes round-trip unchanged");

        assertFalse(
                configRepo.findOne(destinationId).isPresent(),
                "LOCAL source must not install an override row on the destination");
    }

    /**
     * The source-side {@code /avatars/{accountUid}} endpoint streams the stored original bytes
     * for accounts that have an avatar and reports {@code 404} when none is on file. Exercised
     * here at the HTTP layer because the destination's account-creation branch only fires when
     * the destination's account database is independent of the source's - a property that does
     * not hold inside the shared test database. The HTTP test is enough to prove the surface
     * the destination consumes is correct.
     */
    @Test
    void avatarEndpointStreamsAvatarBytes() throws Exception {
        Account hasAvatar = accountRepo.create("avatar-hit@xfer.test", "A", "User", true);
        avatarService.store(hasAvatar.uid(), ONE_PIXEL_PNG, "image/png");
        Account hasNone = accountRepo.create("avatar-miss@xfer.test", "B", "User", true);
        Station source = stationRepo.create("Avatar Source");
        String token = rawToken(exportService.createTransferToken(source.id()));

        var client = HttpClient.newHttpClient();

        var hit = client.send(
                HttpRequest.newBuilder(URI.create(
                                baseUrl + "/api/v1/public/transfer/" + token + "/avatars/" + hasAvatar.uid()))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200, hit.statusCode());
        assertTrue(
                hit.headers().firstValue("Content-Type").orElse("").startsWith("image/"),
                "avatar response must carry an image MIME type");
        assertTrue(hit.body().length > 0, "avatar response must carry bytes");

        var miss = client.send(
                HttpRequest.newBuilder(
                                URI.create(baseUrl + "/api/v1/public/transfer/" + token + "/avatars/" + hasNone.uid()))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(404, miss.statusCode());
    }

    /**
     * Station-owned S3 backend on the source: after import the destination receives the same
     * descriptor, re-encrypts the carried credentials under its own key, and writes the override
     * row. Decrypting the destination row yields the same access key / secret key the source had.
     */
    @Test
    void remoteBackendTransferReencryptsCredentials() throws Exception {
        Station source = stationRepo.create("Source REMOTE");
        var creds = new StoredCredentials.S3("AKIA-source-access", "ssshh-source-secret");
        var sourceOverride = new StationStorageBackendConfig.S3Variant(
                "https://s3.example.invalid",
                "us-east-1",
                "source-bucket",
                true,
                Optional.of("AES256"),
                "tenants/foo",
                credentialCipher.encrypt(creds.toJson()));
        configRepo.upsert(source.id(), sourceOverride);

        String token = rawToken(exportService.createTransferToken(source.id()));
        var importResult = importService.startRemoteImport(baseUrl, token);
        waitForImport(importResult.stationId());

        var destinationRow = configRepo
                .findOne(importResult.stationId())
                .orElseThrow(() -> new AssertionError("destination override row missing"));
        assertInstanceOf(StationStorageBackendConfig.S3Variant.class, destinationRow.config());
        var dst = (StationStorageBackendConfig.S3Variant) destinationRow.config();
        assertEquals("https://s3.example.invalid", dst.endpoint());
        assertEquals("us-east-1", dst.region());
        assertEquals("source-bucket", dst.bucket());
        assertTrue(dst.pathStyle());
        assertEquals(Optional.of("AES256"), dst.sseAlgorithm());
        assertEquals("tenants/foo", dst.basePath());

        var redecrypted = StoredCredentials.S3.parse(credentialCipher.decryptToString(dst.credentials()));
        assertEquals("AKIA-source-access", redecrypted.accessKey());
        assertEquals("ssshh-source-secret", redecrypted.secretKey());
    }

    /**
     * A station on storage of its own keeps its files there when it moves: the destination takes that
     * storage over and copies each file inside it to the key of its row's new id, where the services read
     * it. The harness resolves every station to one shared local backend, which stands in for that storage.
     * Both installations share one database here, so the files are first laid out where the source would
     * keep them on storage it shares with the destination, under the identifier the station arrives with.
     * The source's objects stay as they were, and nothing staged is left behind.
     */
    @Test
    void filesOnTakenOverStorageFollowTheirRowsNewIds() throws Exception {
        Station source = stationRepo.create("Source TAKEN OVER");
        configRepo.upsert(
                source.id(),
                new StationStorageBackendConfig.S3Variant(
                        "https://s3.example.invalid",
                        "us-east-1",
                        "shared-bucket",
                        true,
                        Optional.empty(),
                        "",
                        credentialCipher.encrypt(new StoredCredentials.S3("access", "secret").toJson())));
        Account account = accountRepo.create("taken-over@xfer.test", "Tara", "Storage", true);
        var member = stationMemberRepo.create(source.id(), account.id());
        byte[] png = pngBytes(64, 48);
        var folder = knowledgeBaseRepo.createFolder(source.id(), null, "Pläne", "", member.id());
        var wikiFile = knowledgeBaseRepo.createFile(
                source.id(), folder.id(), "Lageplan", "", KbFileType.IMAGE, "image/png", png.length, null, member.id());
        wikiFiles.store(source.id(), wikiFile.id(), png, "image/png");
        var catalog = quizCatalogRepo.create(source.id(), "Geräte", "", false, CatalogMetadata.none(), null);
        var question = quizCatalogRepo.createQuestion(
                catalog.id(),
                null,
                QuizQuestionType.TRUE_FALSE,
                "Ist das ein Verteiler?",
                "",
                "uploaded",
                1.0,
                false,
                "{\"correctAnswer\":true}",
                0);
        quizPictures.store(source.id(), question.id(), png, 5 * 1024 * 1024);
        byte[] quizPicture =
                quizPictures.read(source.id(), question.id(), 0).orElseThrow().data();

        UUID sharedUid = SeparateDatabaseExport.arrivingAs(source.id());
        String leftAt = "station/" + source.uid();
        String sharedAt = "station/" + sharedUid;
        for (String key : sharedBackend.listByPrefix(leftAt + "/")) {
            sharedBackend.copy(key, sharedAt + key.substring(leftAt.length()));
        }
        Map<String, String> sourceObjects = digests(sharedAt);

        String token = rawToken(exportService.createTransferToken(source.id()));
        var importResult = importService.startRemoteImport(baseUrl, token);
        waitForImport(importResult.stationId());

        int destinationId = importResult.stationId();
        assertEquals(sharedUid, stationRepo.requireUid(destinationId), "the station kept its identifier");
        var arrivedFile = knowledgeBaseRepo.findAllFiles(destinationId).getFirst();
        assertNotEquals(wikiFile.id(), arrivedFile.id(), "the wiki file got a new id on the destination");
        assertArrayEquals(
                png,
                wikiFiles.read(destinationId, arrivedFile.id()).orElseThrow().data());
        var arrivedCatalog = quizCatalogRepo.findByStation(destinationId).getFirst();
        var arrivedQuestion = quizCatalogRepo.findQuestions(arrivedCatalog.id()).getFirst();
        assertNotEquals(question.id(), arrivedQuestion.id(), "the question got a new id on the destination");
        assertArrayEquals(
                quizPicture,
                quizPictures
                        .read(destinationId, arrivedQuestion.id(), 0)
                        .orElseThrow()
                        .data());

        var afterwards = digests(sharedAt);
        sourceObjects.forEach((key, digest) -> assertEquals(digest, afterwards.get(key), "the source keeps " + key));
        assertEquals(List.of(), sharedBackend.listByPrefix("transfer/"), "no staged copy is left behind");
        assertTrue(configRepo.isSharedByTransfer(destinationId), "the storage is known to be shared with the source");
        assertFalse(configRepo.isSharedByTransfer(source.id()), "the source's own storage is its own");
    }

    private static Map<String, String> digests(String prefix) throws IOException {
        var out = new HashMap<String, String>();
        for (String key : sharedBackend.listByPrefix(prefix + "/")) {
            try (var stream = sharedBackend.read(key).orElseThrow()) {
                out.put(key, Sha256.hex(stream.body()));
            }
        }
        return out;
    }

    /**
     * The station's AI keys come along: the destination holds one working key per provider, with
     * the model that went with it, and the copied table row does not add a second one.
     */
    @Test
    void aiKeysTravelWithTheStation() throws Exception {
        var credentials = new AiCredentialService(
                new AccountAiCredentialRepository(), new AiProviderRepository(), TestStationKeys.cipher());
        Station source = stationRepo.create("Source AI");
        credentials.saveStationKey(source.id(), AiVendor.OPENAI, "sk-travelling", "gpt-4o");

        String token = rawToken(exportService.createTransferToken(source.id()));
        var importResult = importService.startRemoteImport(baseUrl, token);
        waitForImport(importResult.stationId());

        assertEquals(
                List.of(new AiCredentialService.StationKey(AiVendor.OPENAI, "gpt-4o", "sk-travelling")),
                credentials.stationKeys(importResult.stationId()));
    }

    /**
     * The backend descriptor endpoint is one-shot per token: a second call answers 410 so the
     * destination cannot reuse the token to harvest plaintext credentials repeatedly.
     */
    @Test
    void backendDescriptorIsOneShotPerToken() throws Exception {
        Station source = stationRepo.create("Source ONE-SHOT");
        String token = rawToken(exportService.createTransferToken(source.id()));
        var client = HttpClient.newHttpClient();
        var uri = URI.create(baseUrl + "/api/v1/public/transfer/" + token + "/backend");

        var first = client.send(HttpRequest.newBuilder(uri).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, first.statusCode());

        var second = client.send(HttpRequest.newBuilder(uri).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(410, second.statusCode());
    }

    /**
     * An import into a station that was here before fails halfway, here because the one-shot backend
     * descriptor was already spent. The station stays with everything it had, its uid and its key
     * included, and the failed import cannot be retried, since a retry starts by deleting the station
     * of the failed run.
     */
    @Test
    void aFailedImportIntoAStationLeavesThatStationStanding() throws Exception {
        var keys = TestStationKeys.store();
        Station source = stationRepo.create("Source FAILING INTO");
        keys.ensurePublicKey(source.id());
        memberGroupRepo.create(source.id(), "Mitgebracht");
        Station target = stationRepo.create("Target FAILING INTO");
        String targetKey = keys.ensurePublicKey(target.id());
        memberGroupRepo.create(target.id(), "Schon da");
        String token = rawToken(exportService.createTransferToken(source.id()));
        spendBackendDescriptor(token);

        importService.startRemoteImportInto(target.id(), baseUrl, token);
        var failed = waitForFailure(target.id());

        assertEquals(ImportProgress.Target.EXISTING_STATION, failed.target());
        assertTrue(stationRepo.findById(target.id()).isPresent(), "the station that was here stays");
        assertEquals(
                target.uid(),
                stationRepo.findById(target.id()).orElseThrow().uid(),
                "the station keeps its own uid, nobody here carrying the one the source named");
        assertEquals(targetKey, TestStationKeys.store().ensurePublicKey(target.id()), "and its own key");
        assertTrue(
                memberGroupRepo.findByStation(target.id()).stream().anyMatch(group -> "Schon da".equals(group.name())));
        var refusal = assertThrows(RefusalResponse.class, () -> importService.retryFailedImport(failed.stationUid()));
        assertEquals(StationRefusal.STATION_IMPORT_INTO_NOT_RETRIED, refusal.refusal());
        assertTrue(stationRepo.findById(target.id()).isPresent());
    }

    /**
     * A station pulled from another instance does not bring along since when it waited for its manager.
     * One that still waits, with a manager who has an account, starts waiting when the pull completes, so
     * its automatic reminders count from its arrival.
     */
    @Test
    void aPulledStationThatStillWaitsForItsManagerWaitsFromItsArrival() throws Exception {
        Station source = stationRepo.create("Source WAITING");
        Station target = stationRepo.create("Target WAITING");
        var manager = accountRepo.create("waiting-" + UUID.randomUUID() + "@test.example", "Mara", "Nager", false);
        var member = stationMemberRepo.create(target.id(), manager.id());
        int administrator = stationMemberRepo
                .findPermissionByName(StationPermission.STATION_ADMINISTRATOR)
                .orElseThrow()
                .id();
        stationMemberRepo.grantPermission(member.id(), administrator);
        String token = rawToken(exportService.createTransferToken(source.id()));

        importService.startRemoteImportInto(target.id(), baseUrl, token);
        waitForImport(target.id());

        assertNotNull(
                new StationOverviewRepository().find(target.id()).orElseThrow().waitingSince(),
                "the pulled station waits for its manager from its arrival");
    }

    /** A failed import that made its station takes that station away again, as before. */
    @Test
    void aFailedImportTakesAwayTheStationItMade() throws Exception {
        Station source = stationRepo.create("Source FAILING NEW");
        String token = rawToken(exportService.createTransferToken(source.id()));
        spendBackendDescriptor(token);

        var started = importService.startRemoteImport(baseUrl, token);
        var failed = waitForFailure(started.stationId());

        assertEquals(ImportProgress.Target.NEW_STATION, failed.target());
        assertTrue(stationRepo.findById(started.stationId()).isEmpty());
    }

    private static void spendBackendDescriptor(String token) throws Exception {
        var uri = URI.create(baseUrl + "/api/v1/public/transfer/" + token + "/backend");
        var spent = HttpClient.newHttpClient()
                .send(HttpRequest.newBuilder(uri).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, spent.statusCode());
    }

    @SuppressWarnings("BusyWait")
    private static ImportProgress waitForFailure(int stationId) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(120).toNanos();
        while (System.nanoTime() < deadline) {
            ImportProgress progress = importService.getProgress(stationId);
            assertNotNull(progress, "import progress disappeared");
            if (progress.status() == ImportProgress.Status.FAILED) return progress;
            assertNotEquals(ImportProgress.Status.COMPLETED, progress.status(), "the import was meant to fail");
            Thread.sleep(50);
        }
        return fail("import for station " + stationId + " did not fail within two minutes");
    }

    /**
     * The source operator can back out of a transfer with {@code POST /station/transfer/abort}.
     * That clears the read-only flag and invalidates outstanding tokens so a destination cannot
     * still pull tables after the abort.
     */
    @Test
    void abortTransferClearsReadOnlyAndBurnsToken() {
        Station source = stationRepo.create("Source ABORT");
        String token = rawToken(exportService.createTransferToken(source.id()));
        exportService.markTransferStarted(source.id());
        assertTrue(stationRepo.isReadOnlyForTransfer(source.id()));

        exportService.abortTransfer(source.id());

        assertFalse(stationRepo.isReadOnlyForTransfer(source.id()), "abortTransfer must clear the read-only flag");
        assertFalse(
                exportService.validateToken(token).isPresent(), "tokens minted before abort must no longer validate");
    }

    /**
     * Full image round-trip: the source stores a page-files image plus every WebP variant; the
     * sender's listFiles filter must hide the variants so the wire payload is the original only,
     * and the receiver must rebuild the variant set locally from the streamed bytes.
     */
    @Test
    void localTransferShipsOriginalsOnlyAndRegeneratesVariants() throws Exception {
        Assumptions.assumeTrue(WebpEncoder.isAvailable(), "cwebp not available - skipping image-transfer regen check");
        Station source = stationRepo.create("Source IMAGE");
        byte[] png = pngBytes(800, 600);
        String contentHash = MediaStorageService.hash(png);
        mediaStorageService.store(source.id(), contentHash, png, "image/png");
        var at = mediaStorageService.locate(source.id(), contentHash);
        images.addSizes(at.scope(), at.category(), at.key(), png, "image/png");

        var sourceScope = new StorageScope.Station(source.id(), source.uid());
        List<String> sourceKeys = storageService.listKeys(sourceScope, StorageCategory.MEDIA_FILES, "");
        assertTrue(
                sourceKeys.stream().anyMatch(k -> k.endsWith("/w128.webp")),
                "source must have actually generated WebP variants (test precondition)");

        List<String> filtered = StationTransferFileService.originalsOnly(StorageCategory.MEDIA_FILES, sourceKeys);
        assertEquals(List.of(contentHash + "/orig.png"), filtered, "wire payload must be the original only");

        String token = rawToken(exportService.createTransferToken(source.id()));
        var importResult = importService.startRemoteImport(baseUrl, token);
        waitForImport(importResult.stationId());

        int destinationId = importResult.stationId();
        var carried = libraryOriginal(destinationId, contentHash);
        assertTrue(carried.isPresent(), "destination should carry the original");
        assertEquals("image/png", carried.get().contentType());

        Station destination =
                stationRepo.findById(destinationId).orElseThrow(() -> new AssertionError("destination missing"));
        var destinationScope = new StorageScope.Station(destinationId, destination.uid());
        List<String> destinationKeys = storageService.listKeys(destinationScope, StorageCategory.MEDIA_FILES, "");
        assertTrue(
                destinationKeys.stream().anyMatch(k -> k.endsWith("/w128.webp")),
                "destination must have regenerated WebP variants from the transferred original");
        assertTrue(
                destinationKeys.stream().noneMatch(k -> k.endsWith("/w128.png")),
                "destination must not re-emit dropped original-format resizes");
    }

    /**
     * Member documents get new ids on the destination, and their files follow them there: each
     * document serves its own bytes and picture, with its members, tags and sealed versions. Sealed
     * files are named by their SHA-256, so two versions of the same bytes share one file.
     */
    @Test
    void memberDocumentsKeepTheirFilesUnderTheirNewIds() throws Exception {
        Station source = stationRepo.create("Source DOCUMENTS");
        Account account = accountRepo.create("documents@xfer.test", "Doc", "Owner", true);
        int memberId = stationMemberRepo.create(source.id(), account.id()).id();
        var versions = new SealedVersionRepository();
        byte[] text = "Erste Vereinbarung".getBytes(StandardCharsets.UTF_8);
        var agreement = storeDocument(documents, source, memberId, "Vereinbarung", "text/plain", text, "Vertrag");
        var instruction =
                storeDocument(documents, source, memberId, "Anweisung", "application/pdf", onePagePdf(), "Dienst");
        assertTrue(instruction.hasThumbnail(), "a picture was made of the PDF (test precondition)");
        byte[] firstSeal = "first sealed file".getBytes(StandardCharsets.UTF_8);
        byte[] secondSeal = "second sealed file".getBytes(StandardCharsets.UTF_8);
        int contract = sealedDocument(source, memberId, "Vertrag", versions, firstSeal, secondSeal);
        int copy = sealedDocument(source, memberId, "Abschrift", versions, secondSeal);

        String token = rawToken(exportService.createTransferToken(source.id()));
        var importResult = importService.startRemoteImport(baseUrl, token);
        waitForImport(importResult.stationId());

        int destinationMember = stationMemberRepo
                .findByStation(importResult.stationId())
                .getFirst()
                .id();
        var arrived = memberDocumentRepo.findByMember(importResult.stationId(), destinationMember, true).stream()
                .collect(Collectors.toMap(Document::title, document -> document));
        assertEquals(Set.of("Vereinbarung", "Anweisung", "Vertrag", "Abschrift"), arrived.keySet());
        for (var document : arrived.values()) {
            assertFalse(
                    Set.of(agreement.id(), instruction.id(), contract, copy).contains(document.id()),
                    "the documents got new ids on the destination");
            assertEquals(List.of(destinationMember), memberDocumentRepo.membersOf(document.id()));
        }

        assertArrayEquals(text, documents.read(arrived.get("Vereinbarung")).orElseThrow());
        assertEquals(List.of("Vertrag"), tagNames(arrived.get("Vereinbarung")));
        assertTrue(
                memberDocumentRepo.findWithoutSourceText().stream()
                        .noneMatch(document ->
                                document.id() == arrived.get("Vereinbarung").id()),
                "the document is indexed from the text the source read out of it");
        assertArrayEquals(
                documents.read(instruction).orElseThrow(),
                documents.read(arrived.get("Anweisung")).orElseThrow());
        assertEquals(List.of("Dienst"), tagNames(arrived.get("Anweisung")));
        assertArrayEquals(
                documents
                        .thumbnail(instruction, 0, DocumentDoor.STATION)
                        .orElseThrow()
                        .data(),
                documents
                        .thumbnail(arrived.get("Anweisung"), 0, DocumentDoor.STATION)
                        .orElseThrow()
                        .data());

        var sealedContract = arrived.get("Vertrag");
        assertTrue(sealedContract.sealed());
        assertArrayEquals(secondSeal, documents.read(sealedContract).orElseThrow());
        var contractVersions = documents.sealedVersions(sealedContract);
        assertEquals(
                List.of(Sha256.hex(secondSeal), Sha256.hex(firstSeal)),
                contractVersions.stream().map(SealedVersion::sha256).toList());
        assertArrayEquals(
                firstSeal,
                documents.read(sealedContract, contractVersions.getLast()).orElseThrow());
        assertArrayEquals(secondSeal, documents.read(arrived.get("Abschrift")).orElseThrow());
    }

    /**
     * A station's finances arrive whole: holders, accounts, categories with their donation switch, the address book and
     * a member's bank details, bookings with their numbers, a paid invoice with its file, its stamped copy and what was
     * read from it, a reimbursement on that invoice with the account and fund it is assigned to, dues paid at an amount
     * set by hand with their invoice, an issued donation receipt with its file, the donation it confirms and its mail
     * log, a closed year with the record of its reopening, and a confirmed bank statement with the layout kept for the
     * account. The counters arrive too, so the next booking and the next receipt number go on where the source stopped
     * and no number is handed out twice. The statement's lines are known there, so the same file read again leaves them
     * out, and removing the booking a line was matched to opens the line and its statement again. The mail rule that
     * files invoices stays behind with its mailbox.
     */
    @Test
    void financesArriveWithTheirFilesAndNumbers() throws Exception {
        Station source = stationRepo.create("Source FINANCE");
        Account account = accountRepo.create("finance@xfer.test", "Dora", "Donor", true);
        int memberId = stationMemberRepo.create(source.id(), account.id()).id();
        var seeded = FinanceTransferData.seed(
                source, memberId, account.id(), documents, templates, restrictionService, memberGroupRepo, userTagRepo);

        String token = rawToken(exportService.createTransferToken(source.id()));
        var importResult = importService.startRemoteImport(baseUrl, token);
        waitForImport(importResult.stationId());

        int destination = importResult.stationId();
        int member = stationMemberRepo.findByStation(destination).getFirst().id();
        var accounts = new FinanceAccountRepository().findByStation(destination);
        var giro = accounts.stream()
                .filter(found -> found.name().equals("Girokonto"))
                .findFirst()
                .orElseThrow();
        var holder = new FinanceHolderRepository().findByStation(destination).getFirst();
        assertEquals(ExemptionKind.EXEMPTION_NOTICE, holder.exemptionKind());
        assertEquals(FinanceTransferData.PERIOD_FROM, holder.exemptionPeriodFrom());
        assertTrue(holder.vatLiable());
        assertEquals(FinanceTransferData.PERIOD_TO, holder.exemptionPeriodTo());
        var arrivedTemplates = templates.financeTemplates(new Owner.Station(destination));
        assertEquals(
                List.of(TemplateFinanceKind.DONATION_RECEIPT, TemplateFinanceKind.COLLECTIVE_RECEIPT),
                arrivedTemplates.stream().map(template -> template.kind()).toList(),
                "one template in use per kind arrives");
        assertEquals(
                FinanceReceiptTemplates.STARTER_NAME,
                templates
                        .financeTemplate(new Owner.Station(destination), TemplateFinanceKind.COLLECTIVE_RECEIPT)
                        .orElseThrow()
                        .name());
        var arrivedFields = profileFieldRepo.findByStation(destination);
        var addressFields = new FinanceCategoryRepository()
                .settings(destination).addressFieldIds().stream()
                        .map(fieldId -> arrivedFields.stream()
                                .filter(field -> field.id() == fieldId)
                                .findFirst()
                                .orElseThrow()
                                .name())
                        .toList();
        assertEquals(
                FinanceTransferData.ADDRESS_FIELDS, addressFields, "the address fields point at the arrived fields");
        assertEquals(2, accounts.size());
        assertTrue(new FinanceCategoryRepository()
                .findByStation(destination).stream()
                        .anyMatch(category -> category.name().equals("Spenden") && category.donation()));
        assertTrue(new FinanceAddressBookRepository().bankOf(member).isPresent(), "the member's bank details arrived");

        var bookings = new FinanceBookingRepository();
        var giroBookings = bookings.findByAccountAndYear(giro.id(), FinanceTransferData.YEAR, null);
        assertEquals(5, giroBookings.size(), "each booking arrives once, the transfer joined with its own half only");
        assertEquals(seeded.lastBooking() + 1, bookings.nextNumber(giro.id(), FinanceTransferData.YEAR));
        var cash = accounts.stream()
                .filter(found -> found.name().equals("Kasse"))
                .findFirst()
                .orElseThrow();
        var cashFunds = new FinanceFundRepository().findByAccount(cash.id());
        assertEquals(2, cashFunds.size(), "both funds of the cash box arrived");
        var youthFund = cashFunds.getLast();
        assertEquals(FinanceTransferData.YOUTH_FUND, youthFund.name());
        assertEquals(FinanceTransferData.YOUTH_SHARE, youthFund.openingBalanceCents());
        assertFalse(restrictionService
                .audienceOf(RestrictionType.FINANCE_FUND_VIEWERS, youthFund.id())
                .tagIds()
                .isEmpty());
        assertEquals(
                1,
                bookings.findByAccountAndYear(cash.id(), FinanceTransferData.YEAR, youthFund.id())
                        .size());
        assertEquals(
                1,
                bookings.findByAccountAndYear(
                                cash.id(),
                                FinanceTransferData.YEAR,
                                cashFunds.getFirst().id())
                        .size(),
                "the transfer stays on the first fund");

        var arrivedInvoices = new FinanceInvoiceRepository().findByStation(destination);
        var view = arrivedInvoices.stream()
                .filter(found -> found.invoice().direction() == InvoiceDirection.INCOMING)
                .findFirst()
                .orElseThrow();
        var invoice = view.invoice();
        assertEquals(InvoiceStatus.PAID, invoice.status());
        assertEquals("DE02120300000000202051", view.reading().iban());
        assertTrue(invoice.paidCopy());
        assertEquals(
                -4590L, bookings.findById(invoice.bookingId()).orElseThrow().amountCents());
        var invoiceDocument = memberDocumentRepo.findById(invoice.documentId()).orElseThrow();
        assertArrayEquals(seeded.invoiceFile(), documents.read(invoiceDocument).orElseThrow());
        assertArrayEquals(
                seeded.paidCopy(), documents.readPaidCopy(invoiceDocument).orElseThrow());

        var orders = procurementRepo.findByStation(destination);
        var bootsOrder = orders.stream()
                .filter(order -> order.invoiceId() != null)
                .findFirst()
                .orElseThrow();
        assertEquals(invoice.id(), bootsOrder.invoiceId(), "the procurement names the invoice as it arrived");
        assertEquals(4590L, bootsOrder.priceCents());

        var reimbursement =
                new FinanceReimbursementRepository().findByStation(destination).getFirst();
        assertEquals(invoice.id(), reimbursement.invoiceId());
        assertEquals(
                reimbursement.id(),
                orders.stream()
                        .filter(order -> order.invoiceId() == null)
                        .findFirst()
                        .orElseThrow()
                        .reimbursementId(),
                "the second pair names the arrived reimbursement");
        assertEquals(member, reimbursement.memberId());
        assertEquals(giro.id(), reimbursement.accountId());
        assertNotNull(reimbursement.fundId(), "the fund it is assigned to comes along");
        assertEquals(FinanceTransferData.CAMP_EVENT, reimbursement.eventName(), "the appointment it names comes along");

        var dues = new FinanceDuesRepository();
        var plan = dues.findPlans(destination, List.of(giro.id())).stream()
                .filter(found -> found.feeId() == null)
                .findFirst()
                .orElseThrow();
        var entry = dues.findEntries(plan.id()).getFirst();
        assertEquals(DuesStatus.PAID, entry.status());
        assertEquals(member, entry.memberId());
        assertTrue(entry.amountSet());

        var financeDocuments = new FinanceDocumentRepository();
        var duesInvoice = financeDocuments
                .findById(destination, Objects.requireNonNull(entry.documentId()))
                .orElseThrow();
        assertEquals(FinanceTransferData.DUES_INVOICE, duesInvoice.reference());
        assertEquals(List.of(FinanceTransferData.DUES_POSITION), financeDocuments.positionsOf(duesInvoice.id()));
        var billed = new FinanceInvoiceRepository()
                .findById(Objects.requireNonNull(duesInvoice.invoiceId()))
                .orElseThrow();
        assertEquals(InvoiceStatus.PAID, billed.status());
        assertEquals(dues.findPayments(entry.id()).getFirst().bookingId(), billed.bookingId());
        assertEquals(2, arrivedInvoices.size());
        var receipt = financeDocuments.findByStation(destination).stream()
                .filter(found -> found.kind() == FinanceDocumentKind.DONATION_RECEIPT)
                .findFirst()
                .orElseThrow();
        assertEquals("SP-2026-0001", receipt.reference());
        assertEquals("korn@example.org", receipt.lastSentTo());
        assertArrayEquals(
                seeded.receiptFile(),
                documents
                        .read(memberDocumentRepo.findById(receipt.documentId()).orElseThrow())
                        .orElseThrow());
        var confirmed = bookings.findById(
                        financeDocuments.bookingsOf(receipt.id()).getFirst())
                .orElseThrow();
        assertEquals(giro.id(), confirmed.accountId());
        assertEquals(12050L, confirmed.amountCents());
        assertEquals(
                seeded.lastReceipt() + 1,
                financeDocuments.nextNumber(
                        holder.id(), FinanceDocumentKind.DONATION_RECEIPT, FinanceTransferData.YEAR));

        var years = new FinanceYearRepository();
        var closing =
                years.findClosing(giro.id(), FinanceTransferData.CLOSED_YEAR).orElseThrow();
        assertEquals(member, closing.closedBy());
        assertEquals(FinanceTransferData.COUNTED, closing.countedCents());
        var reopening =
                years.reopenings(giro.id(), FinanceTransferData.CLOSED_YEAR).getFirst();
        assertEquals(FinanceTransferData.REOPEN_REASON, reopening.reason());
        assertEquals(member, reopening.closedBy());
        assertEquals(member, reopening.reopenedBy());

        var statements = new FinanceStatementRepository();
        assertEquals(
                FinanceTransferData.STATEMENT_PRESET,
                statements.formatOf(giro.id()).orElseThrow().preset());
        var fingerprints = FinanceStatementService.fingerprinted(seeded.statementEntries()).stream()
                .map(FinanceStatementRepository.FingerprintedEntry::fingerprint)
                .toList();
        assertEquals(Set.copyOf(fingerprints), statements.knownFingerprints(giro.id(), fingerprints));
        var line = giroBookings.stream()
                .filter(found -> found.booking().purpose().equals(FinanceTransferData.FEE_PURPOSE))
                .findFirst()
                .orElseThrow();
        assertTrue(statements.bookingTaken(line.booking().id()));
        var statement = statements.findOpen(giro.id());
        assertTrue(statement.isEmpty(), "the confirmed statement arrives done");
        bookings.delete(line.booking().id(), destination);
        var reopened = statements.findOpen(giro.id());
        assertEquals(1, reopened.size());
        assertNull(statements.lines(reopened.getFirst().id()).getFirst().outcome());

        assertTrue(new MailMailboxRepository().findByStation(destination).isEmpty());

        assertSetupArrived(destination, member, giro.id(), accounts, seeded.partnerUid());
        assertTransferChangesStayAtTheDestination(source.id(), destination, member, seeded.transferId());
    }

    /**
     * Who reaches the accounts arrives named by the arrived member, group and tag, so the member still keeps their
     * books; the nested budget keeps its frame, its account and its owner, the dues rate keeps its group, the
     * standing fee keeps its account, its tag rate and its paying group and its period points at it, the sub-category its
     * parent, and the settings arrive. The shares with the partner station name the partner as it
     * arrived, found by its uid, and so do the accounts and budgets the partner shares, with their people, and the
     * record of what the partner's people changed.
     */
    private static void assertSetupArrived(
            int destination, int member, int giroId, List<FinanceAccount> accounts, UUID partnerUid) {
        int group = memberGroupRepo.findByStation(destination).stream()
                .filter(found -> found.name().equals(FinanceTransferData.GROUP))
                .findFirst()
                .orElseThrow()
                .id();
        int tag = userTagRepo.findByStation(destination).stream()
                .filter(found -> found.name().equals(FinanceTransferData.TAG))
                .findFirst()
                .orElseThrow()
                .id();
        for (var arrived : accounts) {
            var keepers = restrictionService.audienceOf(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, arrived.id());
            assertEquals(List.of(member), keepers.memberIds(), arrived.name());
            assertEquals(List.of(group), keepers.groupIds(), arrived.name());
        }
        assertEquals(
                List.of(tag),
                restrictionService
                        .audienceOf(RestrictionType.FINANCE_ACCOUNT_VIEWERS, giroId)
                        .tagIds());
        var readable = new FinanceAccessService(
                        new FinanceAccountRepository(),
                        new FinanceFundRepository(),
                        restrictionService,
                        new FinanceBudgetRepository())
                .readable(stationSession(stationMemberRepo.findById(member).orElseThrow()));
        assertEquals(accounts.size(), readable.size());
        assertTrue(readable.stream().allMatch(found -> found.access().books()));

        var budgets = new FinanceBudgetRepository().findByStation(destination);
        var frame = budgets.stream()
                .filter(found -> found.name().equals(FinanceTransferData.FRAME))
                .findFirst()
                .orElseThrow();
        var part = budgets.stream()
                .filter(found -> found.name().equals(FinanceTransferData.PART))
                .findFirst()
                .orElseThrow();
        assertEquals(frame.id(), part.parentId());
        assertEquals(
                part.id(),
                procurementRepo.findByStation(destination).stream()
                        .filter(order -> order.invoiceId() != null)
                        .findFirst()
                        .orElseThrow()
                        .budgetId(),
                "the boots are ordered against the arrived part");
        var eventBudgets = new FinanceEventBudgetRepository();
        var camp =
                new FinanceReimbursementRepository().findByStation(destination).getFirst();
        assertEquals(
                frame.id(),
                eventBudgets
                        .ofEvent(Objects.requireNonNull(camp.eventId()))
                        .orElseThrow()
                        .budgetId(),
                "the appointment spends the arrived budget");
        var course = new EventGroupRepository()
                .findByStation(destination).stream()
                        .filter(eventGroup -> eventGroup.details().name().equals(FinanceTransferData.COURSE_GROUP))
                        .findFirst()
                        .orElseThrow();
        assertEquals(
                part.id(),
                eventBudgets.ofGroup(course.id()).orElseThrow().budgetId(),
                "the event group spends the arrived part");
        assertEquals(giroId, part.accountId());
        assertEquals(giroId, frame.accountId());
        assertEquals(
                FinanceTransferData.BIG_BUDGET_CENTS,
                budgets.stream()
                        .filter(found -> found.name().equals(FinanceTransferData.BIG_BUDGET))
                        .findFirst()
                        .orElseThrow()
                        .spendingCents());
        assertEquals(
                List.of(member),
                restrictionService
                        .audienceOf(RestrictionType.FINANCE_BUDGET_OWNERS, frame.id())
                        .memberIds());

        var arrivedPlans = new FinanceDuesRepository().findPlans(destination, List.of(giroId));
        var plan = arrivedPlans.stream()
                .filter(found -> found.feeId() == null)
                .findFirst()
                .orElseThrow();
        assertEquals(List.of(FinanceDuesRate.group(group, FinanceTransferData.GROUP_RATE)), plan.rates());
        var fee = new FinanceDuesFeeRepository().findFees(destination).getFirst();
        assertEquals(FinanceTransferData.STANDING_FEE, fee.name());
        assertEquals(giroId, fee.accountId());
        assertEquals(DuesJoinRule.JOINING_YEAR, fee.joinRule());
        assertEquals(List.of(FinanceDuesRate.tag(tag, FinanceTransferData.TAG_RATE)), fee.rates());
        assertEquals(
                List.of(group),
                restrictionService
                        .audienceOf(RestrictionType.FINANCE_DUES_FEE_PAYERS, fee.id())
                        .groupIds());
        var period = arrivedPlans.stream()
                .filter(found -> found.feeId() != null)
                .findFirst()
                .orElseThrow();
        assertEquals(fee.id(), period.feeId(), "the period points at the fee as it arrived");
        assertEquals(FinanceTransferData.YEAR, period.year());

        var categories = new FinanceCategoryRepository().findByStation(destination);
        var fees = categories.stream()
                .filter(found -> found.name().equals("Beiträge"))
                .findFirst()
                .orElseThrow();
        assertTrue(categories.stream()
                .anyMatch(found -> found.name().equals(FinanceTransferData.SUB_CATEGORY)
                        && Integer.valueOf(fees.id()).equals(found.parentId())));
        var arrivedSettings = new FinanceCategoryRepository().settings(destination);
        assertEquals(FinanceTransferData.SETTINGS.yearStartMonth(), arrivedSettings.yearStartMonth());
        assertEquals(FinanceTransferData.SETTINGS.budgetVisibility(), arrivedSettings.budgetVisibility());
        assertEquals(7, new FinanceCategoryRepository().settings(destination).yearStartMonth());
        var partner = new FederationRepository()
                .findPartners(destination).stream()
                        .filter(found -> found.partnerStationId().equals(partnerUid))
                        .findFirst()
                        .orElseThrow();
        var shares = new FinanceShareRepository();
        var share = shares.sharesOf(giroId).getFirst();
        assertEquals(partner.id(), share.partnerId(), "the share names the partner as it arrived, found by its uid");
        assertEquals(FinanceShareLevel.MANAGER, share.level());
        assertEquals(List.of(partner.id()), shares.givenTo(frame.id()));
        var mirrors = new FinancePartnerRepository();
        var mirror = mirrors.accountsOf(destination).getFirst();
        assertEquals(FinanceTransferData.PARTNER_ACCOUNT, mirror.remoteUid());
        assertEquals(partner.id(), mirror.partnerId());
        assertEquals(
                List.of(member),
                restrictionService
                        .audienceOf(RestrictionType.FINANCE_PARTNER_ACCOUNT_BOOKKEEPERS, mirror.id())
                        .memberIds());
        assertEquals(
                List.of(group),
                restrictionService
                        .audienceOf(RestrictionType.FINANCE_PARTNER_ACCOUNT_VIEWERS, mirror.id())
                        .groupIds());
        var givenToUs = mirrors.budgetsOf(destination).getFirst();
        assertEquals(FinanceTransferData.PARTNER_BUDGET, givenToUs.remoteBudgetId());
        assertEquals(
                List.of(member),
                restrictionService
                        .audienceOf(RestrictionType.FINANCE_PARTNER_BUDGET_OWNERS, givenToUs.id())
                        .memberIds());
        var activity =
                new FinanceChangeRepository().ofAccount(giroId, List.of(), 10).getFirst();
        assertEquals(ChangeActorKind.PARTNER, activity.actorKind());
        assertEquals("Partnerwache", activity.partnerName());
        assertEquals(FinanceTransferData.PARTNER_ACTOR, activity.actorName());
    }

    /**
     * The arrived transfer shares its id with the one left at the source, since both stations live on this
     * instance. Changing it and then removing it at the destination leaves the source's two bookings as they were.
     */
    private static void assertTransferChangesStayAtTheDestination(
            int source, int destination, int member, UUID transferId) {
        var bookings = new FinanceBookingRepository();
        var before = bookings.findTransfer(source, transferId);
        assertEquals(2, before.size());
        var arrived = bookings.findTransfer(destination, transferId);
        assertEquals(2, arrived.size());
        var accounts = new FinanceAccountRepository();
        var access = new FinanceAccessService(
                accounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        var service = new FinanceBookingService(
                bookings,
                accounts,
                new FinanceCategoryRepository(),
                new FinanceInvoiceRepository(),
                new FinanceDuesRepository(),
                access,
                new PayeeNames(new FinanceAddressBookRepository(), stationMemberRepo, memberNameResolver),
                new FinanceFundRepository(),
                stationRepo);
        var session = stationSession(stationMemberRepo.findById(member).orElseThrow());
        var out = arrived.getFirst();
        var in = arrived.getLast();

        var changed = service.updateTransfer(
                session,
                out,
                new TransferDraft(
                        out.accountId(),
                        in.accountId(),
                        LocalDate.of(FinanceTransferData.YEAR, 8, 1),
                        7_000,
                        "Kasse neu"));
        assertTrue(changed.stream().allMatch(booking -> booking.stationId() == destination));
        assertEquals(before, bookings.findTransfer(source, transferId));

        service.delete(session, bookings.findTransfer(destination, transferId).getFirst());
        assertTrue(bookings.findTransfer(destination, transferId).isEmpty());
        assertEquals(before, bookings.findTransfer(source, transferId));
    }

    /**
     * A station full of finances is deleted whole: no row of a finance table that names the station is left, and
     * the deferred checks on the issued documents and the donations they confirm let the deletion through.
     */
    @Test
    void aStationFullOfFinancesIsDeletedWhole() {
        Station station = stationRepo.create("Deleted FINANCE");
        Account account = accountRepo.create("finance-delete@xfer.test", "Dora", "Donor", true);
        int memberId = stationMemberRepo.create(station.id(), account.id()).id();
        FinanceTransferData.seed(
                station,
                memberId,
                account.id(),
                documents,
                templates,
                restrictionService,
                memberGroupRepo,
                userTagRepo);
        var tables = query("""
                SELECT table_name
                FROM information_schema.columns
                WHERE table_schema = current_schema()
                  AND column_name = 'station_id'
                  AND table_name LIKE 'finance%'
                ORDER BY table_name;""").single().map(row -> row.getString("table_name")).all();
        assertTrue(tables.size() > 5, () -> "finance tables naming a station: " + tables);
        assertTrue(tables.stream().anyMatch(table -> rowsOf(table, station.id()) > 0));

        assertTrue(stationRepo.delete(station.id()));

        for (var table : tables) assertEquals(0, rowsOf(table, station.id()), table);
        assertTrue(new FinanceAccountRepository().findByStation(station.id()).isEmpty());
    }

    private static long rowsOf(String table, int stationId) {
        return query("SELECT count(*) AS rows FROM " + table + " WHERE station_id = :station_id;")
                .single(call().bind("station_id", stationId))
                .map(row -> row.getLong("rows"))
                .first()
                .orElseThrow();
    }

    /**
     * Wiki folders and files, fonts, board tickets and quiz questions get new ids on the destination, and the files named by those ids follow them there: each is read back through the
     * service that keeps it. A wiki file's picture arrives with the file rather than being drawn again,
     * and a folder's icon keeps its marker, now naming the folder's new id.
     */
    @Test
    void filesNamedByRowsKeepTheirFilesUnderTheirNewIds() throws Exception {
        Station source = stationRepo.create("Source ROW FILES");
        Account account = accountRepo.create("row-files@xfer.test", "Rhea", "Rows", true);
        var member = stationMemberRepo.create(source.id(), account.id());
        var owner = new Owner.Station(source.id());
        byte[] png = pngBytes(64, 48);
        byte[] report = "Einsatzbericht".getBytes(StandardCharsets.UTF_8);

        var folder = knowledgeBaseRepo.createFolder(source.id(), null, "Handbuch", "", member.id());
        folderIcons.store(source.id(), folder.id(), png, "image/png", 5 * 1024 * 1024);
        knowledgeBaseRepo.updateFolder(folder.id(), folder.name(), "", folderIcons.key(folder.id()), 0);
        var wikiFile = knowledgeBaseRepo.createFile(
                source.id(), folder.id(), "Lageplan", "", KbFileType.IMAGE, "image/png", png.length, null, member.id());
        wikiFiles.store(source.id(), wikiFile.id(), png, "image/png");
        wikiPictures.make(source.id(), wikiFile.id(), "image/png", png);

        fonts.upload(
                owner,
                TestUploads.of("schrift.ttf", "font/ttf", TestFonts.lisu()),
                "Wachschrift",
                FontStyle.REGULAR,
                true,
                account.id());

        var board = boardRepo.create(source.id(), "Einsatzboard", "", "EIN");
        var lane = boardRepo.createLane(board.id(), "Offen", null, 0);
        var creator = new MemberIdentity(source.uid(), member.uid());
        var ticket = boardTicketRepo.createTicket(
                board.id(), lane.id(), 1, "Bericht", null, null, TicketPriority.MEDIUM, null, 0, creator);
        String attachment = boardAttachments.newFilename("bericht.txt");
        boardTicketRepo.createAttachment(ticket.id(), attachment, "bericht.txt", "text/plain", report.length, creator);
        boardAttachments.store(source.id(), ticket.id(), attachment, report, "text/plain");

        var catalog = quizCatalogRepo.create(source.id(), "Grundlagen", "", false, CatalogMetadata.none(), null);
        var question = quizCatalogRepo.createQuestion(
                catalog.id(),
                null,
                QuizQuestionType.TRUE_FALSE,
                "Ist das ein Hydrant?",
                "",
                "uploaded",
                1.0,
                false,
                "{\"correctAnswer\":true}",
                0);
        quizPictures.store(source.id(), question.id(), png, 5 * 1024 * 1024);
        var extraPicture = quizExtraPictures.add(source.id(), question.id(), png, 5 * 1024 * 1024);
        byte[] extraPictureBytes = quizExtraPictures
                .read(source.id(), extraPicture.key(), 0)
                .orElseThrow()
                .data();

        byte[] icon =
                folderIcons.read(source.id(), folder.id(), 0).orElseThrow().data();
        byte[] picture = wikiPictures
                .read(source.id(), wikiFile.id(), "image/png", 0)
                .orElseThrow()
                .data();
        byte[] quizPicture =
                quizPictures.read(source.id(), question.id(), 0).orElseThrow().data();

        String token = rawToken(exportService.createTransferToken(source.id()));
        var importResult = importService.startRemoteImport(baseUrl, token);
        waitForImport(importResult.stationId());

        int destinationId = importResult.stationId();
        var destination = stationRepo.findById(destinationId).orElseThrow();
        var destinationOwner = new Owner.Station(destinationId);

        var arrivedFolder = knowledgeBaseRepo.findAllFolders(destinationId).getFirst();
        assertNotEquals(folder.id(), arrivedFolder.id(), "the folder got a new id on the destination");
        assertEquals(folderIcons.key(arrivedFolder.id()), arrivedFolder.iconUrl());
        assertArrayEquals(
                icon,
                folderIcons
                        .read(destinationId, arrivedFolder.id(), 0)
                        .orElseThrow()
                        .data());

        var arrivedFile = knowledgeBaseRepo.findAllFiles(destinationId).getFirst();
        assertNotEquals(wikiFile.id(), arrivedFile.id(), "the wiki file got a new id on the destination");
        assertArrayEquals(
                png,
                wikiFiles.read(destinationId, arrivedFile.id()).orElseThrow().data());
        assertTrue(
                images.exists(
                        ImageProfile.CONTENT,
                        new StorageScope.Station(destinationId, destination.uid()),
                        StorageCategory.IMAGE_KB_FILE_PICTURE,
                        KbFilePictureService.key(arrivedFile.id())),
                "the picture came along with the file");
        assertArrayEquals(
                picture,
                wikiPictures
                        .read(destinationId, arrivedFile.id(), "image/png", 0)
                        .orElseThrow()
                        .data());

        var arrivedFont = fontRepo.findOwned(destinationOwner).getFirst();
        assertArrayEquals(TestFonts.lisu(), fontLibrary.read(arrivedFont).orElseThrow());

        var arrivedBoard = boardRepo.findByStation(destinationId).getFirst();
        var arrivedTicket = boardTicketRepo.findByBoard(arrivedBoard.id()).getFirst();
        assertNotEquals(ticket.id(), arrivedTicket.id(), "the ticket got a new id on the destination");
        var arrivedAttachment =
                boardTicketRepo.findAttachments(arrivedTicket.id()).getFirst();
        try (var stream = boardAttachments
                .read(destinationId, arrivedTicket.id(), arrivedAttachment.filename())
                .orElseThrow()) {
            assertArrayEquals(report, stream.body().readAllBytes());
        }

        var arrivedCatalog = quizCatalogRepo.findByStation(destinationId).getFirst();
        var arrivedQuestion = quizCatalogRepo.findQuestions(arrivedCatalog.id()).getFirst();
        assertNotEquals(question.id(), arrivedQuestion.id(), "the question got a new id on the destination");
        assertArrayEquals(
                quizPicture,
                quizPictures
                        .read(destinationId, arrivedQuestion.id(), 0)
                        .orElseThrow()
                        .data());
        var arrivedExtraPicture =
                quizQuestionPictureRepo.findByQuestion(arrivedQuestion.id()).getFirst();
        assertEquals(extraPicture.key(), arrivedExtraPicture.key(), "the picture keeps the key its question names");
        assertArrayEquals(
                extraPictureBytes,
                quizExtraPictures
                        .read(destinationId, arrivedExtraPicture.key(), 0)
                        .orElseThrow()
                        .data(),
                "the picture's file arrived under its key");
    }

    /**
     * A letter template arrives with its tags and its text, and a PDF template with the PDF it fills,
     * which reads back through the template under its new id. Who wrote them stays behind with the
     * account ids that do not travel, and costs neither template.
     */
    @Test
    void documentTemplatesArriveWithTheirTagsAndTheirPdf() throws Exception {
        Station source = stationRepo.create("Source TEMPLATES");
        Account author = accountRepo.create("templates@xfer.test", "Tara", "Template", true);
        stationMemberRepo.create(source.id(), author.id());
        var owner = new Owner.Station(source.id());
        var letter = templates.create(
                owner,
                TemplateRequestBuilder.letter("Bescheinigung", "Hiermit wird bescheinigt", "{{member.fullName}}")
                        .tags(List.of("Ausbildung", "Nachweis"))
                        .build(),
                author.id());
        var pdf = templates.create(owner, TemplateRequestBuilder.pdf("Formular").build(), author.id());
        byte[] form = TestPdfs.withForm();
        pdfTemplates.upload(owner, pdf.id(), TestUploads.of("formular.pdf", "application/pdf", form), author.id());

        String token = rawToken(exportService.createTransferToken(source.id()));
        var importResult = importService.startRemoteImport(baseUrl, token);
        waitForImport(importResult.stationId());

        var destination = new Owner.Station(importResult.stationId());
        var arrived = templates.list(destination, false).stream()
                .collect(Collectors.toMap(
                        DocumentTemplateService.DocumentTemplateSummary::name,
                        DocumentTemplateService.DocumentTemplateSummary::id));
        assertEquals(Set.of("Bescheinigung", "Formular"), arrived.keySet());

        var arrivedLetter = templates.detail(destination, arrived.get("Bescheinigung"));
        assertNotEquals(letter.id(), arrivedLetter.id(), "the letter got a new id on the destination");
        assertEquals(List.of("Ausbildung", "Nachweis"), arrivedLetter.tags());
        assertEquals(letter.body(), arrivedLetter.body());

        var arrivedPdf = pdfTemplates
                .current(destination, arrived.get("Formular"))
                .orElseThrow(() -> new AssertionError("the PDF template arrived without its PDF"));
        assertEquals("formular.pdf", arrivedPdf.fileName());
        assertArrayEquals(form, arrivedPdf.data());
    }

    /**
     * What a station has set up around its members arrives pointing at the rows they got on the
     * destination: a saved report with its user types and groups, a group with its permissions, a
     * member's saved filter, and a change to a profile answer made by somebody known by their account
     * only.
     */
    @Test
    void settingsAndHistoryArriveWithTheirStation() throws Exception {
        Station source = stationRepo.create("Source SETTINGS");
        Account account = accountRepo.create("settings@xfer.test", "Sven", "Settings", true);
        Account manager = accountRepo.create("settings-manager@xfer.test", "Maren", "Manager", true);
        var member = stationMemberRepo.create(source.id(), account.id());
        int group = memberGroupRepo.create(source.id(), "Atemschutz").id();
        var permission = stationMemberRepo
                .findPermissionByName(StationPermission.ATTENDANCE_MANAGER)
                .orElseThrow();
        memberGroupRepo.addGroupPermission(group, permission.id());
        attendanceRepo.createPreset(
                source.id(),
                "Atemschutz im Monat",
                List.of(StationUserType.MEMBER, StationUserType.TEAM),
                List.of(group),
                "month",
                "exact",
                null);
        savedFilterRepo.create(account.id(), FilterTableType.MEMBERS, "Nur Atemschutz", "{\"groups\":[]}", 0);
        int field = profileFieldRepo
                .create(source.id(), "Führerschein", FieldType.TEXT, ProfileFieldConfig.empty(), false, false, null)
                .id();
        profileFieldChangeRepo.create(
                FieldOrigin.STATION, field, member.id(), "\"B\"", "\"C\"", ProfileAuthor.account(manager.id()), false);

        String token = rawToken(exportService.createTransferToken(source.id()));
        var importResult = importService.startRemoteImport(baseUrl, token);
        waitForImport(importResult.stationId());

        int destinationId = importResult.stationId();
        var arrivedGroup = memberGroupRepo.findByStation(destinationId).getFirst();
        assertNotEquals(group, arrivedGroup.id(), "the group got a new id on the destination");
        assertEquals(
                List.of(StationPermission.ATTENDANCE_MANAGER),
                memberGroupRepo.findGroupPermissions(arrivedGroup.id()).stream()
                        .map(Permission::permission)
                        .toList());

        var preset = attendanceRepo.findPresets(destinationId).getFirst();
        assertEquals(List.of(StationUserType.MEMBER, StationUserType.TEAM), preset.userTypes());
        assertEquals(List.of(arrivedGroup.id()), preset.groupIds(), "the preset names the group that arrived");

        assertEquals(
                List.of(),
                savedFilterRepo.findByAccountAndTable(account.id(), FilterTableType.MEMBERS).stream()
                        .map(SavedFilter::name)
                        .toList(),
                "the account was found here by its address, so nothing of the bundle reaches it");

        var changes = profileFieldChangeRepo.findByStation(destinationId, 10, 0);
        assertEquals(1, changes.size());
        assertEquals("\"C\"", changes.getFirst().newValue());
    }

    /**
     * Gear lent to a partner and gear borrowed from one move with the station and with their lending
     * requests. The partner is found again by its uid, here on the same database as the destination,
     * and the request lines name the gear as it arrived; the conversation moves whole, while the
     * partner's member and what names the partner's own gear stay with the partner.
     */
    @Test
    void lentAndBorrowedGearArriveWithTheirLendingRequests() throws Exception {
        Station source = stationRepo.create("Source LENDING");
        Station partner = stationRepo.create("Partner LENDING");
        var sourceMember = stationMemberRepo.create(
                source.id(),
                accountRepo.create("lender@xfer.test", "Lea", "Lender", true).id());
        var partnerMember = stationMemberRepo.create(
                partner.id(),
                accountRepo.create("borrower@xfer.test", "Bo", "Borrower", true).id());
        var lending = new LendingRepository();

        int radios = inventoryRepo
                .create(source.id(), "Funk", InventoryType.INTERNAL, false)
                .id();
        int lentItem = inventoryRepo
                .createItem(radios, "HRT-1", "Handfunkgerät 1", null, null)
                .id();
        var lentOut = lending.createRequest(
                partner.uid(),
                source.uid(),
                LocalDate.now(),
                LocalDate.now().plusDays(7),
                partnerMember.id(),
                null,
                null,
                "Übung");
        int lentLine = lending.addRequestItem(lentOut.id(), radios, lentItem, null, 1, null)
                .id();
        lending.assignItem(lentLine, lentItem);
        lending.updateRequestStatus(lentOut.id(), LendingStatus.LENT);
        lending.createMessage(lentOut.id(), source.uid(), sourceMember.id(), "Liegt bereit", false);
        lending.createMessage(lentOut.id(), partner.uid(), partnerMember.id(), "Danke", false);
        partnersOnTheDestination(partner, source);
        itemCustodyService.lendToPartner(lentItem, partner.id());
        borrowedGearService.handOver(
                inventoryRepo.findItemById(lentItem).orElseThrow(), source.id(), source.uid(), partner.id(), lentLine);

        int breathing = inventoryRepo
                .create(partner.id(), "Atemschutz", InventoryType.INTERNAL, false)
                .id();
        int partnerItem = inventoryRepo
                .createItem(breathing, "PA-7", "Pressluftatmer 7", null, null)
                .id();
        var borrowed = lending.createRequest(
                source.uid(),
                partner.uid(),
                LocalDate.now(),
                LocalDate.now().plusDays(3),
                sourceMember.id(),
                null,
                null,
                "Leistungsprüfung");
        int borrowedLine = lending.addRequestItem(borrowed.id(), breathing, partnerItem, null, 1, null)
                .id();
        lending.assignItem(borrowedLine, partnerItem);
        lending.updateRequestStatus(borrowed.id(), LendingStatus.LENT);
        itemCustodyService.lendToPartner(partnerItem, source.id());
        borrowedGearService.handOver(
                inventoryRepo.findItemById(partnerItem).orElseThrow(),
                partner.id(),
                partner.uid(),
                source.id(),
                borrowedLine);

        String token = rawToken(exportService.createTransferToken(source.id()));
        var importResult = importService.startRemoteImport(baseUrl, token);
        waitForImport(importResult.stationId());
        int destinationId = importResult.stationId();

        var arrivedLent = inventoryRepo.findItemsByStation(destinationId).stream()
                .filter(item -> "HRT-1".equals(item.internalId()))
                .findFirst()
                .orElseThrow();
        assertEquals(ItemCustody.WITH_PARTNER, arrivedLent.custody());
        assertEquals(partner.id(), arrivedLent.custodyPartnerStationId(), "the partner holding it, found by its uid");
        assertEquals(destinationId, arrivedLent.custodyStationId(), "the lender is the station that moved");

        var arrivedLentLine = lineNaming(arrivedLent.id());
        assertNotEquals(lentLine, arrivedLentLine.id());
        assertEquals(
                List.of(arrivedLent.id()),
                lending.findAssignedItems(arrivedLentLine.id()),
                "giving it back finds the piece that arrived");
        var arrivedLentOut =
                lending.findRequestById(arrivedLentLine.requestId()).orElseThrow();
        assertEquals(LendingStatus.LENT, arrivedLentOut.status());
        assertEquals(partner.uid(), arrivedLentOut.requestingStationUid());
        assertNull(arrivedLentOut.createdBy(), "the partner's member who asked stays with the partner");
        var arrivedMessages = lending.findMessagesByRequest(arrivedLentOut.id());
        assertEquals(
                List.of("Liegt bereit", "Danke"),
                arrivedMessages.stream().map(LendingMessage::message).toList(),
                "the whole conversation moves, the partner's messages included");
        var partnersMessage = arrivedMessages.getLast();
        assertEquals(partner.uid(), partnersMessage.senderStationUid());
        assertNull(partnersMessage.senderMemberId(), "the partner's member stays with the partner");

        var arrivedBorrowed = inventoryRepo.findBorrowedItems(destinationId).getFirst();
        assertEquals("PA-7", arrivedBorrowed.item().internalId());
        assertEquals(ItemOwner.PARTNER_STATION, arrivedBorrowed.item().ownerKind());
        assertEquals(partner.id(), arrivedBorrowed.ownerStationId(), "the owner, found by its uid");
        assertEquals(ItemCustody.AT_STATION, arrivedBorrowed.item().custody());
        assertEquals(destinationId, arrivedBorrowed.item().custodyStationId());

        var arrivedBorrowedLine =
                lending.findItemsByRequest(arrivedBorrowed.loanRequestId()).getFirst();
        assertEquals(arrivedBorrowed.item().loanRequestItemId(), arrivedBorrowedLine.id());
        assertNull(arrivedBorrowedLine.itemId(), "the partner's piece is not here to be named");
        assertNull(arrivedBorrowedLine.inventoryId());
        assertEquals(List.of(), lending.findAssignedItems(arrivedBorrowedLine.id()));
        var arrivedRequest =
                lending.findRequestById(arrivedBorrowed.loanRequestId()).orElseThrow();
        assertEquals(LendingStatus.LENT, arrivedRequest.status());
        assertEquals(partner.uid(), arrivedRequest.owningStationUid());
        assertNotNull(arrivedRequest.createdBy(), "the member who asked moved with the station");
    }

    /**
     * A loan to one of the station's members moves with the station: it names the member as they arrived,
     * keeps the name and the prices copied onto it, and brings the member's own messages along.
     */
    @Test
    void aLoanToAMemberArrivesWithItsMember() throws Exception {
        Station source = stationRepo.create("Source MEMBER LOAN");
        var borrower = stationMemberRepo.create(
                source.id(),
                accountRepo
                        .create("member-borrower@xfer.test", "Mia", "Member", true)
                        .id());
        var lending = new LendingRepository();
        int tents = inventoryRepo
                .create(source.id(), "Zelte", InventoryType.INTERNAL, false)
                .id();
        int tent = inventoryRepo.createItem(tents, "Z-1", "Zelt 1", null, null).id();
        var loan = lending.createBorrowerLoan(
                source.uid(),
                new LoanBorrower.Member(borrower.id(), "Mia Member"),
                LocalDate.now(),
                LocalDate.now().plusDays(2),
                borrower.id(),
                "Zeltlager",
                3000);
        lending.addRequestItem(
                loan.id(),
                tents,
                tent,
                null,
                1,
                null,
                new LendingRepository.OfferedIds(tents, null, tent),
                LinePrice.of(PriceUnit.PER_DAY, 1500, null));
        lending.createMessage(loan.id(), source.uid(), null, "Anfrage genehmigt", true);
        lending.createLoanMessage(loan.id(), SenderKind.MEMBER, null, borrower.id(), "Ich hole es ab", false);
        int tentLine = lending.findItemsByRequest(loan.id()).getFirst().id();
        lending.assignItem(tentLine, tent);
        lending.updateRequestStatus(loan.id(), LendingStatus.LENT);
        itemCustodyService.lendToBorrower(tent, loan.id());
        new RentalSettingsRepository()
                .save(new RentalSettings(
                        source.id(), false, "", null, 2, 14, 12, 10, List.of(borrower.id()), List.of(), null, null));

        String token = rawToken(exportService.createTransferToken(source.id()));
        var importResult = importService.startRemoteImport(baseUrl, token);
        waitForImport(importResult.stationId());
        int destinationId = importResult.stationId();
        UUID destinationUid = stationRepo.requireUid(destinationId);

        var arrived = lending.findRequestsByStation(destinationUid).stream()
                .filter(request -> request.borrowerKind() == BorrowerKind.MEMBER)
                .findFirst()
                .orElseThrow();
        assertNotEquals(loan.id(), arrived.id());
        assertNull(arrived.requestingStationUid());
        assertEquals("Mia Member", arrived.borrowerName());
        assertEquals(3000, arrived.estimateCents());
        Integer arrivedMember = arrived.borrowerMemberId();
        assertNotNull(arrivedMember);
        assertNotEquals(borrower.id(), arrivedMember);
        assertEquals(
                destinationId,
                stationMemberRepo.findById(arrivedMember).orElseThrow().stationId(),
                "the member is the one who arrived with the station");
        assertEquals(
                List.of(SenderKind.STATION, SenderKind.MEMBER),
                lending.findLoanMessages(arrived.id()).stream()
                        .map(LoanMessage::senderKind)
                        .toList(),
                "the member's own message comes along");
        assertEquals(
                arrivedMember, lending.findLoanMessages(arrived.id()).getLast().senderMemberId());
        var arrivedTent = inventoryRepo.findItemsByStation(destinationId).stream()
                .filter(item -> "Z-1".equals(item.internalId()))
                .findFirst()
                .orElseThrow();
        assertEquals(ItemCustody.ON_LOAN, arrivedTent.custody());
        assertEquals(
                arrived.id(),
                query("SELECT custody_loan_id FROM inventory_item WHERE id = :id;")
                        .single(call().bind("id", arrivedTent.id()))
                        .map(row -> row.getInt("custody_loan_id"))
                        .first()
                        .orElseThrow(),
                "the piece names the loan as it arrived");
        assertEquals(
                List.of(arrivedMember),
                new RentalSettingsRepository().find(destinationId).orElseThrow().notifyMemberIds(),
                "the member told of guest requests is the one who arrived");
    }

    /**
     * A station that lent to and borrowed from a partner of its installation moves away. The partner
     * stays, reaches the moved station at its new address with the key the station took along, and
     * keeps both loans as loans with another installation; deleting the copy the move left behind takes
     * none of it away.
     */
    @Test
    void aStationLeftBehindSwitchesOverToTheMovedStation() throws Exception {
        Station source = stationRepo.create("Source SWITCH");
        Station partner = stationRepo.create("Partner SWITCH");
        var federationRepo = new FederationRepository();
        var federation = TestFederationServices.of(federationRepo, stationRepo);
        federation.acceptInvite(
                partner.id(), source.id(), federation.encodePublicKey(federation.generateKeyPair()), null, null);
        var lending = new LendingRepository();
        int radios = inventoryRepo
                .create(source.id(), "Funk", InventoryType.INTERNAL, false)
                .id();
        var radio = inventoryRepo.createItem(radios, "HRT-S", "Handfunkgerät S", null, null);
        var lentOut = lend(lending, source, radio, partner);
        int pumps = inventoryRepo
                .create(partner.id(), "Pumpen", InventoryType.INTERNAL, false)
                .id();
        var pump = inventoryRepo.createItem(pumps, "TS-S", "Tragkraftspritze S", null, null);
        var borrowed = lend(lending, partner, pump, source);
        var keys = TestStationKeys.store();

        var page = exportService.exportTableForTransfer("page-check", source.id(), "station", 0, 1);
        assertEquals(
                List.of(new PartnersLeftBehind.LeftBehindPartner(
                        partner.uid(), "Partner SWITCH", keys.ensurePublicKey(partner.id()))),
                page.get(PartnersLeftBehind.FIELD),
                "the station takes along whom it leaves behind");

        String token = rawToken(exportService.createTransferToken(source.id()));
        var importResult = importService.startRemoteImport(baseUrl, token);
        waitForImport(importResult.stationId());

        var partnership = federationRepo
                .findPartnerByStationAndRemoteUid(partner.id(), source.uid())
                .orElseThrow();
        assertEquals(new Api().baseUrl(), partnership.remoteHost(), "the partner reaches it at its new address");
        assertEquals(keys.ensurePublicKey(source.id()), partnership.partnerPublicKey());
        assertTrue(stationRepo.findHereByUid(source.uid()).isEmpty(), "the copy left behind is not where it runs");

        var lentLine = lending.findItemsByRequest(lentOut.id()).getFirst();
        assertNull(lentLine.itemId(), "the moved station's gear is not here to be named");
        assertEquals("Handfunkgerät S", lentLine.label());
        assertEquals(List.of(), lending.findAssignedItems(lentLine.id()));
        var copy = borrowedFrom(partner, lentOut.id());
        assertNull(copy.ownerStationId());
        assertEquals(source.uid(), copy.ownerStationUid());
        assertNull(inventoryRepo.findItemById(pump.id()).orElseThrow().custodyPartnerStationId());

        stationRepo.delete(source.id());

        assertEquals(1, lending.findItemsByRequest(lentOut.id()).size(), "the partner's loan outlives the copy");
        assertEquals(
                copy.item().id(), borrowedFrom(partner, lentOut.id()).item().id());
        assertEquals(
                List.of(pump.id()),
                lending.findAssignedItems(
                        lending.findItemsByRequest(borrowed.id()).getFirst().id()));
    }

    /**
     * Gear borrowed from a partner on another installation arrives with the station, still owned by
     * that partner's uid, and is handed back from the destination like any other.
     */
    @Test
    void gearBorrowedFromAnotherInstallationArrivesAndGoesBackHome() throws Exception {
        Station source = stationRepo.create("Source REMOTE OWNER");
        UUID elsewhere = UUID.randomUUID();
        var federation = TestFederationServices.of(new FederationRepository(), stationRepo);
        String someKey = federation.encodePublicKey(federation.generateKeyPair());
        new FederationRepository()
                .createRemotePartner(
                        source.id(),
                        elsewhere,
                        someKey,
                        someKey,
                        "https://owner-elsewhere.example",
                        "Owner Elsewhere",
                        FederationContractVersions.current());
        var lending = new LendingRepository();
        var request = lending.createRequest(
                UUID.randomUUID(),
                source.uid(),
                elsewhere,
                LocalDate.now(),
                LocalDate.now().plusDays(3),
                null,
                null,
                null,
                "Übung");
        int line =
                lending.addRequestItem(request.id(), null, null, null, 1, null).id();
        lending.labelItems(request.id(), List.of("Schläuche"));
        lending.updateRequestStatus(request.id(), LendingStatus.LENT);
        borrowedGearService.handOver(
                List.of(BorrowedPiece.named("B-1", "Schlauch B 1")), elsewhere, null, source.id(), line);

        String token = rawToken(exportService.createTransferToken(source.id()));
        var importResult = importService.startRemoteImport(baseUrl, token);
        waitForImport(importResult.stationId());
        int destinationId = importResult.stationId();

        var arrived = inventoryRepo.findBorrowedItems(destinationId).getFirst();
        assertEquals("B-1", arrived.item().internalId());
        assertNull(arrived.ownerStationId(), "the owner runs on another installation");
        assertEquals(elsewhere, arrived.ownerStationUid());
        assertEquals("Owner Elsewhere", arrived.ownerStationName());
        assertEquals(
                "Schläuche",
                lending.findItemsByRequest(arrived.loanRequestId()).getFirst().label());

        var lendingServiceWired = newLendingWithCatalog(
                new DomainEventBus(Set.of()),
                new EquipmentAvailabilityService(
                        new EquipmentAvailabilityRepository(),
                        new EquipmentNeedRepository(),
                        eventRepo,
                        occurrenceCalendar));

        var lendingService = lendingServiceWired.lending();

        var lendingServiceFederated = lendingServiceWired.federated();
        var ownerRow = new FederationRepository()
                .findPartners(destinationId).stream()
                        .filter(partner -> elsewhere.equals(partner.partnerStationId()))
                        .findFirst()
                        .orElseThrow();
        lendingServiceFederated.serveStatus(
                new ServingPartner(ownerRow, elsewhere),
                lending.findRequestById(arrived.loanRequestId()).orElseThrow().uid(),
                new RemoteLendingStatus(LendingStatus.RETURNED, null));

        assertEquals(List.of(), inventoryRepo.findBorrowedItems(destinationId), "the borrowed copy went home");
    }

    /**
     * The partnership a partner on the destination keeps with the station moving there, under the uid
     * the station arrives with, as the partner's own row names it on a database of its own.
     */
    private static void partnersOnTheDestination(Station partner, Station moving) {
        var federation = new FederationRepository();
        var row = federation.createPartner(
                partner.id(), SeparateDatabaseExport.arrivingAs(moving.id()), null, null, null);
        federation.activatePartner(row.id(), "key");
    }

    /** Hands one piece over from one station of this installation to another, as a loan. */
    private static LendingRequest lend(
            LendingRepository lending, Station lender, InventoryItem piece, Station borrower) {
        var request = lending.createRequest(
                UUID.randomUUID(),
                borrower.uid(),
                lender.uid(),
                LocalDate.now(),
                LocalDate.now().plusDays(7),
                null,
                null,
                null,
                "Übung");
        int line = lending.addRequestItem(request.id(), piece.inventoryId(), piece.id(), null, 1, null)
                .id();
        lending.assignItem(line, piece.id());
        lending.updateRequestStatus(request.id(), LendingStatus.LENT);
        itemCustodyService.lendToPartner(piece.id(), borrower.id());
        borrowedGearService.handOver(piece, lender.id(), lender.uid(), borrower.id(), line);
        return request;
    }

    private static BorrowedItem borrowedFrom(Station borrower, int requestId) {
        return inventoryRepo.findBorrowedItems(borrower.id()).stream()
                .filter(item -> item.loanRequestId() == requestId)
                .findFirst()
                .orElseThrow();
    }

    private static LendingRequestItem lineNaming(int itemId) {
        int requestId = query("SELECT request_id FROM lending_request_item WHERE item_id = :item_id;")
                .single(call().bind("item_id", itemId))
                .map(row -> row.getInt("request_id"))
                .first()
                .orElseThrow();
        return new LendingRepository()
                .findItemsByRequest(requestId).stream()
                        .filter(line -> Integer.valueOf(itemId).equals(line.itemId()))
                        .findFirst()
                        .orElseThrow();
    }

    private static Document storeDocument(
            DocumentService documents,
            Station station,
            int memberId,
            String title,
            String mimeType,
            byte[] data,
            String tag) {
        return documents.store(
                station.id(),
                List.of(memberId),
                title,
                title.toLowerCase() + ".bin",
                mimeType,
                data,
                false,
                false,
                Uploader.member(memberId),
                List.of(tag));
    }

    /**
     * Files a sealed document with one version per file, the last one current, the way sealing
     * keeps them: the rows name each file by its SHA-256, under which the file is stored.
     */
    private static int sealedDocument(
            Station station, int memberId, String title, SealedVersionRepository versions, byte[]... files) {
        var scope = new StorageScope.Station(station.id(), station.uid());
        var document = memberDocumentRepo.create(
                station.id(),
                title,
                title.toLowerCase() + ".pdf",
                "application/pdf",
                files[files.length - 1].length,
                false,
                true,
                Uploader.member(memberId),
                List.of(memberId));
        memberDocumentRepo.seal(document.id());
        for (byte[] file : files) {
            String sha256 = Sha256.hex(file);
            versions.supersedeCurrent(document.id());
            versions.add(document.id(), sha256, file.length, SealLevel.BASELINE_B, null, null);
            storageService.store(
                    scope,
                    StorageCategory.MEMBER_DOCUMENTS,
                    "sealed/" + sha256,
                    new Variant("content"),
                    file,
                    "application/pdf");
        }
        return document.id();
    }

    private static List<String> tagNames(Document document) {
        return memberDocumentRepo.findTags(document.id()).stream()
                .map(DocumentTag::name)
                .toList();
    }

    private static byte[] onePagePdf() throws IOException {
        try (var pdf = new PDDocument()) {
            pdf.addPage(new PDPage());
            var out = new ByteArrayOutputStream();
            pdf.save(out);
            return out.toByteArray();
        }
    }

    private static String rawToken(String encoded) {
        return StationExportService.parseToken(encoded).orElseThrow().token();
    }

    private static Optional<MediaContent> libraryOriginal(int stationId, String contentHash) {
        var at = mediaStorageService.locate(stationId, contentHash);
        return images.read(ImageProfile.LIBRARY, at.scope(), at.category(), at.key(), 0);
    }

    private static byte[] pngBytes(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        try {
            g.setColor(new Color(220, 70, 30));
            g.fillRect(0, 0, width, height);
            g.setColor(new Color(50, 80, 200));
            g.fillRect(width / 4, height / 4, width / 2, height / 2);
        } finally {
            g.dispose();
        }
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    /**
     * The source's export as another instance would send it. Source and destination share one test
     * database here, so a row's public id, unique across the database, would collide with the source's
     * own row and the row would not arrive; each exported row gets a fresh one instead, as it would not
     * collide on a database of its own. A lending request's uid is unique the same way. A saved filter belongs to an account, which both sides share here
     * as well, so the source's copy is cleared once it is sent: the destination's own database would not
     * hold it, and what the account has afterwards is what arrived.
     *
     * <p>The station's own uid is unique the same way, and the copy the move leaves on the source keeps
     * it. Wherever it travels it is replaced by one uid per station that nothing here carries yet, which
     * the arriving station takes, as it takes the source's uid on a database of its own; so the source
     * switching over to the moved station never mistakes what arrived for what it left behind.
     */
    private static final class SeparateDatabaseExport extends StationExportService {
        private static final Map<Integer, UUID> ARRIVING_AS = new ConcurrentHashMap<>();

        SeparateDatabaseExport() {
            super(
                    stationRepo,
                    TestStationKeys.transfer(),
                    TestStationKeys.partnersLeftBehind(),
                    mock(GroupsOnTheMove.class),
                    TestStationKeys.aiKeyTransfer(),
                    new Api());
        }

        @Override
        @SuppressWarnings("unchecked")
        public Map<String, Object> exportTable(int stationId, String tableName, int offset, int limit) {
            var page = super.exportTable(stationId, tableName, offset, limit);
            String leaving = stationRepo.requireUid(stationId).toString();
            UUID arriving = arrivingAs(stationId);
            if (page.get(tableName) instanceof Map<?, ?> single) {
                renameStation((Map<String, Object>) single, leaving, arriving);
            }
            if (page.get(tableName) instanceof List<?> rows) {
                for (Object row : rows) {
                    if (row instanceof Map<?, ?> columns)
                        renameStation((Map<String, Object>) columns, leaving, arriving);
                    if (row instanceof Map<?, ?> columns && columns.containsKey("public_uid")) {
                        ((Map<String, Object>) columns).put("public_uid", UUID.randomUUID());
                    }
                    if ("lending_request".equals(tableName) && row instanceof Map<?, ?> columns) {
                        ((Map<String, Object>) columns).put("uid", UUID.randomUUID());
                    }
                    if ("saved_filter".equals(tableName) && row instanceof Map<?, ?> columns) {
                        clearSavedFilter(columns.get("id"));
                    }
                }
            }
            return page;
        }

        /**
         * @param stationId a station on the source
         * @return the uid it arrives under on the destination
         */
        static UUID arrivingAs(int stationId) {
            return ARRIVING_AS.computeIfAbsent(stationId, id -> UUID.randomUUID());
        }

        private static void renameStation(Map<String, Object> row, String leaving, UUID arriving) {
            row.replaceAll((column, value) -> value != null && leaving.equals(value.toString()) ? arriving : value);
        }

        private static void clearSavedFilter(Object id) {
            query("DELETE FROM saved_filter WHERE id = :id;")
                    .single(call().bind("id", ((Number) id).intValue()))
                    .update();
        }
    }

    @SuppressWarnings("BusyWait")
    private static void waitForImport(int stationId) throws InterruptedException {
        Duration timeout = Duration.ofSeconds(120);
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            ImportProgress progress = importService.getProgress(stationId);
            assertNotNull(progress, "import progress disappeared");
            if (progress.status() == ImportProgress.Status.COMPLETED) return;
            if (progress.status() == ImportProgress.Status.FAILED) {
                fail("import failed: " + progress.error());
            }
            Thread.sleep(50);
        }
        fail("import for station " + stationId + " did not finish within " + timeout);
    }

    private static void deleteRecursive(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (var walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                }
            });
        }
    }
}
