/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Objects;

/**
 * Whether a partner may read a quiz catalog of this station: it has to be this station's own and shared.
 *
 * <p>Being paired with the station that owns a catalog implies nothing about being allowed to read it,
 * and catalog ids are sequential, so a catalog that is missing, belongs to another station or is not
 * shared all answer no.
 */
@Singleton
public class QuizCatalogShareChecks {
    private final QuizCatalogService catalogService;
    private final FederationRepository federationRepository;

    @Inject
    public QuizCatalogShareChecks(QuizCatalogService catalogService, FederationRepository federationRepository) {
        this.catalogService = catalogService;
        this.federationRepository = federationRepository;
    }

    /**
     * Whether the serving station owns the catalog and shares it with this partner: with every partner, by
     * name, or through a federation group that holds the pair.
     *
     * @param partner   the partnership the request arrived on
     * @param catalogId the catalog asked for
     * @return true when the partner may read it
     */
    public boolean isSharedWith(ServingPartner partner, int catalogId) {
        boolean owned = catalogService
                .findCatalog(catalogId)
                .filter(found -> found.stationId() == partner.servingStationId())
                .isPresent();
        return owned
                && federationRepository.findQuizSharesReaching(partner.servingStationId(), partner.partnerId()).stream()
                        .anyMatch(reached -> Objects.equals(reached.share().catalogId(), catalogId));
    }
}
