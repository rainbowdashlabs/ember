/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.ContentType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationDisplayNames;
import dev.chojo.ember.feature.federation.service.FederationEntityResolver;
import dev.chojo.ember.feature.federation.service.FederationFanout;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federation.share.ReceivedGroups;
import dev.chojo.ember.feature.federation.share.ShareAudience;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.federation.transport.FederationEndpoints;
import dev.chojo.ember.feature.federation.transport.FederationServer;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.quiz.entity.CreateQuestionCommand;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.route.RemoteQuizRoutes;
import dev.chojo.ember.feature.quiz.route.RemoteQuizRoutes.RemoteCatalogDetail;
import dev.chojo.ember.feature.quiz.route.RemoteQuizRoutes.RemoteCatalogSummary;
import dev.chojo.ember.feature.quiz.service.QuizArchivePictures.Attached;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The catalogs federation partners share with a station, and the catalogs this station shares with
 * them, plus the copy that turns a partner catalog into an own one.
 *
 * <p>Both directions go through one set of serving functions: a partner on another instance reaches
 * them through the {@code /remote} routes, one on this instance through the local transport, so a
 * catalog is shown to a partner on exactly the same terms wherever it lives.
 */
@Singleton
public class QuizFederationService implements FederationServer {
    private static final Logger log = LoggerFactory.getLogger(QuizFederationService.class);

    private final QuizCatalogService catalogService;
    private final QuizQuestionService questionService;
    private final FederationService federationService;
    private final FederationRepository federationRepository;
    private final StationRepository stationRepository;
    private final FederationFanout fanout;
    private final FederationEntityResolver entityResolver;
    private final FederationTransport transport;
    private final QuizCatalogShareChecks shares;
    private final QuizQuestionPictureService pictureService;
    private final QuizPictureFederationService pictureFederation;
    private final QuizArchivePictures archivePictures;
    private final ShareGroupTargets groupTargets;

    @Inject
    public QuizFederationService(
            QuizCatalogService catalogService,
            QuizQuestionService questionService,
            FederationService federationService,
            FederationRepository federationRepository,
            StationRepository stationRepository,
            FederationFanout fanout,
            FederationEntityResolver entityResolver,
            FederationTransport transport,
            QuizCatalogShareChecks shares,
            QuizQuestionPictureService pictureService,
            QuizPictureFederationService pictureFederation,
            QuizArchivePictures archivePictures,
            ShareGroupTargets groupTargets) {
        this.groupTargets = groupTargets;
        this.catalogService = catalogService;
        this.questionService = questionService;
        this.federationService = federationService;
        this.federationRepository = federationRepository;
        this.stationRepository = stationRepository;
        this.fanout = fanout;
        this.entityResolver = entityResolver;
        this.transport = transport;
        this.shares = shares;
        this.pictureService = pictureService;
        this.pictureFederation = pictureFederation;
        this.archivePictures = archivePictures;
    }

    @Override
    public void serveOn(FederationEndpoints endpoints) {
        endpoints.serve(RemoteQuizRoutes.BROWSE_CATALOGS, (partner, params, body) -> serveCatalogs(partner));
        endpoints.serve(
                RemoteQuizRoutes.GET_CATALOG, (partner, params, body) -> serveCatalog(partner, params.integer("id")));
    }

    /**
     * The catalogs this station shares with a partner.
     *
     * @param partner the partnership the request arrived on
     * @return a summary per shared catalog of this station
     */
    public List<RemoteCatalogSummary> serveCatalogs(ServingPartner partner) {
        var reached = new LinkedHashMap<Integer, List<UUID>>();
        for (var share : federationRepository.findQuizSharesReaching(partner.servingStationId(), partner.partnerId())) {
            Integer catalogId = share.share().catalogId();
            if (catalogId != null) reached.merge(catalogId, share.viaGroups(), QuizFederationService::union);
        }
        return reached.keySet().stream()
                .flatMap(catalogId -> catalogService.findCatalog(catalogId).stream())
                .filter(catalog -> catalog.stationId() == partner.servingStationId())
                .map(catalog -> new RemoteCatalogSummary(
                        catalog.id(),
                        catalog.name(),
                        catalog.description(),
                        catalog.updatedAt().toString(),
                        reached.get(catalog.id())))
                .toList();
    }

    private static List<UUID> union(List<UUID> first, List<UUID> second) {
        return Stream.concat(first.stream(), second.stream())
                .distinct()
                .sorted()
                .toList();
    }

    /**
     * One catalog this station shares with a partner, with its categories and questions.
     *
     * <p>Being paired with the station that owns a catalog implies nothing about being allowed to read
     * it, and catalog ids are sequential, so a catalog that is missing, belongs to another station or
     * is not shared is refused alike: a partner could otherwise count its way through the whole
     * question bank.
     *
     * @param partner   the partnership the request arrived on
     * @param catalogId the catalog asked for
     * @return the catalog
     */
    public RemoteCatalogDetail serveCatalog(ServingPartner partner, int catalogId) {
        if (!shares.isSharedWith(partner, catalogId)) throw QuizRefusal.REMOTE_QUIZ_CATALOG_NOT_SHARED.raise();
        var catalog = catalogService.findCatalog(catalogId).orElseThrow();
        var categories = catalogService.findCategories(catalog.stationId());
        var questions = questionService.findQuestions(catalog.id());
        var pictures = pictureService.listByCatalog(catalog.id()).values().stream()
                .flatMap(List::stream)
                .toList();
        return new RemoteCatalogDetail(catalog, categories, questions, pictures);
    }

    public List<SharedQuizItem> browseSharedQuiz(int stationId) {
        var partners = federationService.findPartners(stationId).stream()
                .filter(p -> p.status() == FederationPartner.FederationStatus.ACTIVE)
                .filter(p -> federationService.hasCapability(p, CapabilityType.QUIZ_SHARE, Direction.IMPORT))
                .toList();
        return fanout.fanOut(partners, this::browsePartner).items();
    }

    /**
     * Lists the catalogs federated partners share with this station, each resolved to the
     * display name of the station that owns it.
     */
    public List<SharedQuizCatalog> browseSharedCatalogs(int stationId) {
        return browseSharedQuiz(stationId).stream()
                .map(item -> {
                    var partner = federationRepository
                            .findPartnerById(item.partnerId())
                            .orElse(null);
                    return new SharedQuizCatalog(
                            item.id(),
                            item.name(),
                            item.description(),
                            FederationDisplayNames.partnerName(stationRepository, partner, "Unknown"),
                            partner != null ? partner.partnerStationId().toString() : null,
                            item.viaGroups());
                })
                .toList();
    }

    public RemoteCatalogDetail getFederatedQuizCatalog(int localStationId, UUID partnerStationUid, int catalogId) {
        var partner = entityResolver.requireActivePartner(localStationId, partnerStationUid);
        return transport.get(partner, RemoteQuizRoutes.GET_CATALOG.at(catalogId), RemoteCatalogDetail.class);
    }

    /**
     * The catalogs of a station its partners may see.
     *
     * @param stationId the station
     * @return the ids of its shared catalogs, each once
     */
    public List<Integer> findSharedCatalogIds(int stationId) {
        return federationRepository.findQuizShares(stationId).stream()
                .flatMap(share -> Stream.ofNullable(share.catalogId()))
                .distinct()
                .toList();
    }

    /**
     * Who each shared catalog of a station reaches.
     *
     * @param stationId the station
     * @return one audience per share, by catalog
     */
    public List<ShareAudience> findSharingAudiences(int stationId) {
        return federationRepository.findQuizShares(stationId).stream()
                .filter(share -> share.catalogId() != null)
                .map(share -> new ShareAudience(
                        Objects.requireNonNull(share.catalogId()),
                        share.shareScope(),
                        federationRepository.findQuizShareTargets(share.id()),
                        federationRepository.findQuizShareGroupUids(share.id())))
                .toList();
    }

    /**
     * Shares a catalog with every partner of its station, or stops sharing it. Asking for the state it is
     * already in changes nothing, so a catalog is never shared twice, and one already shared keeps whom it
     * reaches.
     *
     * @param stationId the station, already checked to own the catalog
     * @param catalogId the catalog
     * @param shared    whether partners may see it
     */
    public void setShared(int stationId, int catalogId, boolean shared) {
        setShared(stationId, catalogId, shared, null, null, null);
    }

    /**
     * Shares a catalog with every partner of its station or with the partners and federation groups given,
     * or stops sharing it. A catalog already shared keeps its share and takes the new audience, so it is
     * never shared twice. Without a scope, a catalog already shared keeps whom it reaches and a new share
     * reaches every partner. Partners that are not the station's are left out rather than stored.
     *
     * @param stationId  the station, already checked to own the catalog
     * @param catalogId the catalog
     * @param shared     whether partners may see it
     * @param scope      every partner, or the ones given; {@code null} to keep the audience
     * @param partnerIds the partners given, read only with a specific scope
     * @param groupUids  the federation groups given, read only with a specific scope
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the station is no member of a group given
     */
    public void setShared(
            int stationId,
            int catalogId,
            boolean shared,
            @Nullable ShareScope scope,
            @Nullable List<Integer> partnerIds,
            @Nullable Collection<UUID> groupUids) {
        Transactions.run(() -> {
            var existing = federationRepository.findQuizShares(stationId).stream()
                    .filter(share -> Objects.equals(share.catalogId(), catalogId))
                    .toList();
            if (!shared) {
                existing.forEach(share -> federationService.deleteQuizShare(share.id(), stationId));
                return;
            }
            if (scope == null) {
                if (existing.isEmpty())
                    federationService.createQuizShare(stationId, catalogId, ShareScope.ALL_PARTNERS);
                return;
            }
            var stored = existing.stream()
                    .flatMap(share -> federationRepository.findQuizShareGroupUids(share.id()).stream())
                    .toList();
            List<Integer> groupIds =
                    scope == ShareScope.SPECIFIC ? groupTargets.resolve(stationId, groupUids, stored) : List.of();
            var ownPartners = ownPartners(stationId, partnerIds);
            var kept = existing.isEmpty()
                    ? List.of(federationService.createQuizShare(stationId, catalogId, scope))
                    : existing;
            kept.forEach(share -> federationRepository.setQuizShareAudience(share.id(), scope, ownPartners, groupIds));
        });
    }

    private List<Integer> ownPartners(int stationId, @Nullable List<Integer> partnerIds) {
        if (partnerIds == null || partnerIds.isEmpty()) return List.of();
        var ours = federationRepository.findPartners(stationId).stream()
                .map(FederationPartner::id)
                .collect(Collectors.toSet());
        return partnerIds.stream().distinct().filter(ours::contains).toList();
    }

    /**
     * Copies a catalog a partner shares into this station.
     *
     * <p>The catalog is read from the partner over federation, the same way it is shown, so only what
     * the partner actually shares can be copied, and a partner on another instance works the same as
     * one on this instance.
     *
     * @param localStationId    the station copying
     * @param partnerStationUid the partner station that shares the catalog
     * @param catalogId         the catalog's number at the partner
     * @return the new catalog of this station
     */
    public QuizCatalog copyFederatedCatalog(int localStationId, UUID partnerStationUid, int catalogId) {
        var partner = entityResolver.requireActivePartner(localStationId, partnerStationUid);
        var source = transport.get(partner, RemoteQuizRoutes.GET_CATALOG.at(catalogId), RemoteCatalogDetail.class);
        var pictures = fetchPictures(partner, catalogId, source);
        return Transactions.call(() -> copyInto(source, pictures, localStationId));
    }

    /**
     * Every picture of a partner's catalog, fetched before anything is written so a slow partner never
     * holds a transaction open. A picture the partner does not hand out is left behind and the copied
     * question goes without it.
     */
    private CopiedPictures fetchPictures(FederationPartner partner, int catalogId, RemoteCatalogDetail source) {
        var mainPictures = new HashMap<Integer, byte[]>();
        for (var question : source.questions()) {
            if (question.imageUrl() == null) continue;
            fetchQuietly(() -> pictureFederation.fetchQuestionImage(partner, catalogId, question.id()))
                    .ifPresent(data -> mainPictures.put(question.id(), data));
        }
        var furtherPictures = new HashMap<UUID, byte[]>();
        var ofQuestion = new HashMap<Integer, List<UUID>>();
        for (var picture : source.picturesOrNone()) {
            fetchQuietly(() -> pictureFederation.fetchPicture(partner, catalogId, picture.key()))
                    .ifPresent(data -> furtherPictures.put(picture.key(), data));
            ofQuestion
                    .computeIfAbsent(picture.questionId(), id -> new ArrayList<>())
                    .add(picture.key());
        }
        return new CopiedPictures(mainPictures, furtherPictures, ofQuestion);
    }

    private static Optional<byte[]> fetchQuietly(Supplier<byte[]> fetch) {
        try {
            return Optional.of(fetch.get());
        } catch (RuntimeException e) {
            log.warn("A picture of a partner's quiz catalog could not be fetched and is left behind", e);
            return Optional.empty();
        }
    }

    /**
     * Copies a catalog with its categories and questions into a station.
     *
     * <p>Categories belong to a station, not to a catalog, so they come from the source station and
     * are recreated in the target one. Only the categories the copied questions actually reference are
     * brought across, to avoid importing the source station's whole vocabulary. Every copied picture
     * gets a new key, and the copied question's config names the new keys.
     */
    private QuizCatalog copyInto(RemoteCatalogDetail detail, CopiedPictures pictures, int targetStationId) {
        var source = detail.catalog();
        var newCatalog = catalogService.createCatalog(
                targetStationId,
                source.name(),
                source.description(),
                source.trainingEnabled(),
                source.metadata(),
                source.aiDifficulty());

        var questions = detail.questions();
        var referenced = questions.stream()
                .map(QuizQuestion::categoryId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        var categoryMap = new HashMap<Integer, Integer>();
        for (var category : detail.categories()) {
            if (!referenced.contains(category.id())) continue;
            var copy = catalogService.createCategory(
                    targetStationId, category.name(), category.description(), category.position());
            categoryMap.put(category.id(), copy.id());
        }

        for (var question : questions) {
            copyQuestion(question, newCatalog.id(), categoryMap, pictures, targetStationId);
        }
        log.info(
                "Copied partner quiz catalog {} to new catalog {} for station {} ({} questions)",
                source.id(),
                newCatalog.id(),
                targetStationId,
                questions.size());
        return newCatalog;
    }

    private void copyQuestion(
            QuizQuestion question,
            int catalogId,
            Map<Integer, Integer> categoryMap,
            CopiedPictures pictures,
            int targetStationId) {
        Integer newCategoryId = question.categoryId() != null ? categoryMap.get(question.categoryId()) : null;
        var renamed = new HashMap<UUID, UUID>();
        for (UUID key : pictures.ofQuestion().getOrDefault(question.id(), List.of())) {
            if (pictures.further().containsKey(key)) renamed.put(key, UUID.randomUUID());
        }
        byte[] mainPicture = pictures.main().get(question.id());
        var copy = questionService.createQuestion(
                CreateQuestionCommand.builder(catalogId, question.quizQuestionType(), question.title())
                        .category(newCategoryId)
                        .description(question.description())
                        .imageUrl(mainPicture != null ? question.imageUrl() : null)
                        .points(question.points())
                        .autoPoints(question.autoPoints())
                        .config(QuizPictureKeys.rename(question.quizQuestionType(), question.config(), renamed))
                        .position(question.position())
                        .source(question.source())
                        .difficulty(question.difficulty())
                        .explanation(question.explanation())
                        .build());
        var further = new HashMap<UUID, byte[]>();
        renamed.forEach(
                (oldKey, newKey) -> further.put(newKey, pictures.further().get(oldKey)));
        archivePictures.store(targetStationId, copy.id(), new Attached(copy.config(), mainPicture, further));
    }

    /**
     * The pictures of a partner's catalog as they arrived.
     *
     * @param main       the main picture of each question, by the question's number at the partner
     * @param further    the further pictures that arrived, by their key at the partner
     * @param ofQuestion the keys of the further pictures of each question, by its number at the partner
     */
    private record CopiedPictures(
            Map<Integer, byte[]> main, Map<UUID, byte[]> further, Map<Integer, List<UUID>> ofQuestion) {}

    private List<SharedQuizItem> browsePartner(FederationPartner partner) {
        int sourceStationId = resolvePartnerStationId(partner);
        var accepted = ReceivedGroups.of(partner.id());
        return transport.getList(partner, RemoteQuizRoutes.BROWSE_CATALOGS.at(), RemoteCatalogSummary.class).stream()
                .map(catalog -> {
                    federationRepository.upsertMetadataCache(
                            partner.id(), ContentType.QUIZ, catalog.id(), catalog.name(), catalog.description());
                    return new SharedQuizItem(
                            catalog.id(),
                            catalog.name(),
                            catalog.description(),
                            sourceStationId,
                            partner.id(),
                            accepted.keep(catalog.viaGroups()));
                })
                .toList();
    }

    private int resolvePartnerStationId(FederationPartner partner) {
        return stationRepository
                .findHereByUid(partner.partnerStationId())
                .map(Station::id)
                .orElse(0);
    }

    /**
     * A catalog a partner shares, as gathered from it.
     *
     * @param viaGroups the uids of the federation groups the partner's share is aimed at that hold the pair with
     *                  this station
     */
    public record SharedQuizItem(
            int id, String name, String description, int sourceStationId, int partnerId, List<UUID> viaGroups) {}

    /**
     * A catalog shared by a partner, including the owning station's display name. The station UUID
     * addresses the serving station on the federated read routes and is null when the partnership
     * behind it can no longer be resolved.
     *
     * @param viaGroups the uids of the federation groups the partner's share is aimed at that hold the pair with
     *                  this station, empty where it reached this station otherwise
     */
    public record SharedQuizCatalog(
            int id,
            String name,
            String description,
            String stationName,
            @Nullable String stationUid,
            List<UUID> viaGroups) {}
}
