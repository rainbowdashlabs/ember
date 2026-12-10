/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.feature.events.entity.AppointmentOwner;
import dev.chojo.ember.feature.events.entity.EventFederationShare;
import dev.chojo.ember.feature.events.repository.EventFederationRepository;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Which partner stations an appointment made from a template is shared with.
 *
 * <p>A template's share is only a starting point: it is handed to the appointment editor, and the
 * appointment's own share is what is written and checked when the appointment is saved. So nothing
 * here asks whether sharing would be allowed for the appointment; it only keeps the template from
 * naming a partner that is not the station's.
 */
@Singleton
public class EventTemplateShareService {
    private static final Logger log = LoggerFactory.getLogger(EventTemplateShareService.class);

    private final EventFederationRepository shares;
    private final FederationRepository partners;
    private final ShareGroupTargets groupTargets;

    @Inject
    public EventTemplateShareService(
            EventFederationRepository shares, FederationRepository partners, ShareGroupTargets groupTargets) {
        this.shares = shares;
        this.partners = partners;
        this.groupTargets = groupTargets;
    }

    /**
     * How a template shares the appointments made from it, with the partners it names.
     *
     * @param templateId the template
     * @return the share and its partners, or empty where the template shares nothing
     */
    public Optional<TemplateShare> find(int templateId) {
        return shares.findShare(AppointmentOwner.TEMPLATE, templateId)
                .map(share -> new TemplateShare(
                        share,
                        shares.findShareTargets(AppointmentOwner.TEMPLATE, share.id()),
                        shares.findShareGroups(AppointmentOwner.TEMPLATE, share.id())));
    }

    /**
     * Sets how a template shares the appointments made from it. Partners that are not the station's
     * are left out rather than stored.
     *
     * @param stationId  the station the template belongs to
     * @param templateId the template
     * @param scope      every partner, or the ones named
     * @param partnerIds the partners named, read only where the scope is specific
     * @return the share and the partners kept
     */
    public TemplateShare set(int stationId, int templateId, ShareScope scope, List<Integer> partnerIds) {
        return set(stationId, templateId, scope, partnerIds, List.of());
    }

    /**
     * Sets how a template shares the appointments made from it, with partners and federation groups.
     * Partners that are not the station's are left out rather than stored; a group the station is no
     * member of is refused, since nothing at the template marks it as left out.
     *
     * @param stationId  the station the template belongs to
     * @param templateId the template
     * @param scope      every partner, or the ones named
     * @param partnerIds the partners named, read only where the scope is specific
     * @param groupUids  the federation groups named, read only where the scope is specific
     * @return the share with the partners kept and the groups named
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the station is no member of a group named
     */
    public TemplateShare set(
            int stationId,
            int templateId,
            ShareScope scope,
            List<Integer> partnerIds,
            @Nullable Collection<UUID> groupUids) {
        List<UUID> stored = shares.findShare(AppointmentOwner.TEMPLATE, templateId)
                .map(share -> shares.findShareGroups(AppointmentOwner.TEMPLATE, share.id()))
                .orElse(List.of());
        List<Integer> groups =
                scope == ShareScope.SPECIFIC ? groupTargets.resolve(stationId, groupUids, stored) : List.of();
        Set<Integer> ours = partners.findPartners(stationId).stream()
                .map(FederationPartner::id)
                .collect(Collectors.toSet());
        List<Integer> kept = scope == ShareScope.SPECIFIC
                ? partnerIds.stream().distinct().filter(ours::contains).toList()
                : List.of();
        var share = Transactions.call(() -> {
            var written = shares.setShare(AppointmentOwner.TEMPLATE, templateId, scope);
            shares.setShareTargets(AppointmentOwner.TEMPLATE, written.id(), kept);
            shares.setShareGroups(AppointmentOwner.TEMPLATE, written.id(), groups);
            return written;
        });
        log.info(
                "Set federation share for template {} (scope {}, {} partner(s), {} group(s))",
                templateId,
                scope,
                kept.size(),
                groups.size());
        return new TemplateShare(share, kept, shares.findShareGroups(AppointmentOwner.TEMPLATE, share.id()));
    }

    /**
     * Stops a template from sharing the appointments made from it.
     *
     * @param templateId the template
     */
    public void remove(int templateId) {
        shares.removeShare(AppointmentOwner.TEMPLATE, templateId);
        log.info("Removed federation share for template {}", templateId);
    }

    /**
     * A template's share with the partners and federation groups it targets.
     *
     * @param share      the share
     * @param partnerIds the partners named, empty where it shares with every partner
     * @param groupUids  the federation groups named, empty where it shares with every partner
     */
    public record TemplateShare(EventFederationShare share, List<Integer> partnerIds, List<UUID> groupUids) {}
}
