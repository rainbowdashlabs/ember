/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.service;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import de.chojo.sadu.queries.converter.StandardValueConverter;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.route.RemoteFederationRoutes;
import dev.chojo.ember.lifecycle.TaskScheduler;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * Rewrites {@code federation_partner.remote_host} after a cross-instance station transfer so
 * partnerships keep working without manual operator intervention.
 *
 * <p>Three cases the rewrite handles:
 * <ul>
 *   <li>The partner moved with this station (a multi-station transfer to the same destination)
 *       or already lived on the destination - the partnership becomes intra-instance, so
 *       {@code remote_host} is cleared.</li>
 *   <li>The partner stayed on the source instance - the partnership becomes cross-instance
 *       pointing back at the source, so {@code remote_host} is set to the source instance URL.</li>
 *   <li>The partner was already remote on the source (third instance) - the existing
 *       {@code remote_host} is left untouched and round-trips verbatim.</li>
 * </ul>
 *
 * <p>The mirror operation on the source side - flipping retained partner rows whose partner
 * UID equals the departed station - runs out of the {@code /complete} signal received from
 * the destination, in {@link #flipSourceSideRetainedPartners(UUID, String)}.
 */
@Singleton
public class FederationPartnerTransferFixupService {

    private static final Logger log = LoggerFactory.getLogger(FederationPartnerTransferFixupService.class);

    /** The waits before each further attempt to notify a remote partner where a moved station runs now. */
    static final List<Duration> ANNOUNCE_RETRIES =
            List.of(Duration.ofMinutes(1), Duration.ofMinutes(15), Duration.ofHours(2), Duration.ofHours(12));

    private final FederationRepository federationRepository;
    private final FederationHttpClient federationHttpClient;
    private final StationKeyStore stationKeys;
    private final TaskScheduler scheduler;

    @Inject
    public FederationPartnerTransferFixupService(
            FederationRepository federationRepository,
            FederationHttpClient federationHttpClient,
            StationKeyStore stationKeys,
            TaskScheduler scheduler) {
        this.federationRepository = federationRepository;
        this.federationHttpClient = federationHttpClient;
        this.stationKeys = stationKeys;
        this.scheduler = scheduler;
    }

    /**
     * Destination-side fixup. Runs once after the moved station's {@code federation_partner}
     * rows have been imported.
     *
     * <p>Pairs a cluster made are left alone throughout. A station that belongs to a cluster cannot be
     * transferred in the first place, so a cluster-managed row reaching here would be one that should not
     * exist, and rewriting it would make a wrong row look right. {@code sourceInstanceUrl} is the base URL the destination used
     * to pull the bundle.
     */
    public void rewriteAfterImport(int stationId, String sourceInstanceUrl) {
        query("""
                        UPDATE federation_partner fp
                        SET partner_station_name = s.name
                        FROM station s
                        WHERE fp.station_id = :station_id
                          AND s.uid = fp.partner_station_id
                          AND s.moved_away_at IS NULL
                          AND (fp.partner_station_name IS NULL OR fp.partner_station_name = '');
                        """).single(call().bind("station_id", stationId)).update();

        int cleared =
                query("""
                        UPDATE federation_partner
                        SET remote_host = NULL
                        WHERE station_id = :station_id
                          AND NOT cluster_managed
                          AND EXISTS (
                              SELECT 1 FROM station s
                              WHERE s.uid = federation_partner.partner_station_id
                                AND s.moved_away_at IS NULL
                          );
                        """).single(call().bind("station_id", stationId)).update().rows();
        int welcomed = welcomeHome(stationId);

        String url = sourceInstanceUrl == null ? null : sourceInstanceUrl.trim();
        int retargeted = 0;
        if (url != null && !url.isEmpty()) {
            retargeted = query("""
                            UPDATE federation_partner
                            SET remote_host = :url
                            WHERE station_id = :station_id
                              AND NOT cluster_managed
                              AND remote_host IS NULL
                              AND NOT EXISTS (
                                  SELECT 1 FROM station s
                                  WHERE s.uid = federation_partner.partner_station_id
                                    AND s.moved_away_at IS NULL
                              );
                            """)
                    .single(call().bind("station_id", stationId).bind("url", url))
                    .update()
                    .rows();
        }
        log.info(
                "destination-side partner fixup for station {}: cleared {} intra-instance partner(s), {} partner(s) here reach it here now, pointed {} cross-instance partner(s) back at {}",
                stationId,
                cleared,
                welcomed,
                retargeted,
                url == null || url.isEmpty() ? "<unknown>" : url);
    }

    /**
     * Turns the partnerships stations of this instance already had with the station that just
     * arrived into partnerships on this instance: they reached it at its old address until now.
     *
     * <p>The uid the station arrived under is only what its bundle claims, and whoever runs the source
     * writes the bundle. What proves it is the station those partnerships were made with is the key it
     * brought: a partnership is turned only where the public key it verifies the partner by belongs to
     * the key the station signs with here. A station that claims somebody else's uid has no such key,
     * and the partnerships stay where they reach the real one.
     *
     * @param stationId the station that arrived
     * @return how many partner rows now reach it here
     */
    private int welcomeHome(int stationId) {
        var publicKey = stationKeys.privateKey(stationId).map(StationKeyStore::publicKeyOf);
        if (publicKey.isEmpty()) return 0;
        var proven = query("""
                        SELECT fp.id, fp.partner_public_key
                        FROM federation_partner fp
                                 JOIN station arrived ON arrived.id = :station_id
                                 JOIN station holder ON holder.id = fp.station_id
                        WHERE fp.partner_station_id = arrived.uid
                          AND fp.station_id <> arrived.id
                          AND holder.moved_away_at IS NULL
                          AND fp.remote_host IS NOT NULL
                          AND NOT fp.cluster_managed;
                        """)
                .single(call().bind("station_id", stationId))
                .map(row -> new PartnerKey(row.getInt("id"), row.getString("partner_public_key")))
                .all()
                .stream()
                .filter(partner -> sameKey(partner.publicKey(), publicKey.get()))
                .map(PartnerKey::id)
                .toList();
        if (proven.isEmpty()) return 0;
        return query("UPDATE federation_partner SET remote_host = NULL WHERE id = ANY(:ids::INT[]);")
                .single(call().bind("ids", proven, PostgreSqlTypes.INTEGER))
                .update()
                .rows();
    }

    private static boolean sameKey(@Nullable String stored, String expected) {
        if (stored == null || stored.isBlank()) return false;
        try {
            var decoder = Base64.getMimeDecoder();
            return MessageDigest.isEqual(decoder.decode(stored), decoder.decode(expected));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Announces the moved station's new instance URL to every remote federation partner so the
     * partner can flip its own {@code federation_partner.remote_host} entry without waiting for
     * the next protocol ping. Runs immediately after {@link #rewriteAfterImport(int, String)}
     * has settled the local rows. Each call is a signed {@code POST /remote/announce} sent under
     * the moved station's identity; receivers verify the signature, look up the partnership by
     * the moved station's UID, and update their stored host.
     *
     * <p>A partner that could not be notified is asked again later, after each of
     * {@link #ANNOUNCE_RETRIES} in turn, as long as the partnership still stands. Until it hears, it
     * keeps calling the copy the station left at its old address, which refuses it with the new one.
     */
    public void announceNewHostToRemotePartners(int stationId, String newInstanceUrl) {
        String url = newInstanceUrl == null ? null : newInstanceUrl.trim();
        if (url == null || url.isEmpty()) {
            log.warn("skip new-host announce for station {}: destination instance URL not configured", stationId);
            return;
        }
        var remote = remotePartners(stationId);
        if (remote.isEmpty()) {
            log.info("no remote partner to announce new host {} to for station {}", url, stationId);
            return;
        }
        if (!federationHttpClient.canSign(stationId)) {
            log.warn(
                    "skip new-host announce for station {}: no federation private key on the imported station",
                    stationId);
            return;
        }
        announce(stationId, url, remote, 0);
    }

    private List<FederationPartner> remotePartners(int stationId) {
        return federationRepository.findPartners(stationId).stream()
                .filter(partner -> partner.status() == FederationPartner.FederationStatus.ACTIVE)
                .filter(partner -> {
                    String host = partner.remoteHost();
                    return host != null && !host.isBlank();
                })
                .toList();
    }

    private void announce(int stationId, String url, List<FederationPartner> partners, int retriesSpent) {
        var payload = new AnnounceBody(url);
        var unheard = partners.stream()
                .filter(partner -> !told(stationId, partner, payload))
                .map(FederationPartner::id)
                .collect(Collectors.toSet());
        log.info(
                "announced new host {} to {} of {} remote partner(s) for station {}",
                url,
                partners.size() - unheard.size(),
                partners.size(),
                stationId);
        if (unheard.isEmpty()) return;
        if (retriesSpent >= ANNOUNCE_RETRIES.size()) {
            log.warn(
                    "gave up announcing new host {} for station {} to partner(s) {}; they learn it from the copy at the old address",
                    url,
                    stationId,
                    unheard);
            return;
        }
        scheduler.later(
                "new-host announce for station " + stationId,
                ANNOUNCE_RETRIES.get(retriesSpent),
                () -> announceAgain(stationId, url, unheard, retriesSpent + 1));
    }

    private void announceAgain(int stationId, String url, Set<Integer> unheard, int retriesSpent) {
        var still = remotePartners(stationId).stream()
                .filter(partner -> unheard.contains(partner.id()))
                .toList();
        if (still.isEmpty() || !federationHttpClient.canSign(stationId)) return;
        announce(stationId, url, still, retriesSpent);
    }

    private boolean told(int stationId, FederationPartner partner, AnnounceBody payload) {
        try {
            boolean ok = federationHttpClient.post(
                    partner.requireRemoteHost(),
                    RemoteFederationRoutes.ANNOUNCE.at(),
                    payload,
                    partner.partnerStationId(),
                    stationId);
            if (!ok) log.warn("new-host announce to partner {} at {} failed", partner.id(), partner.remoteHost());
            return ok;
        } catch (RefusalResponse refused) {
            log.warn(
                    "new-host announce to partner {} at {} refused with {}, not retried",
                    partner.id(),
                    partner.remoteHost(),
                    refused.refusal().code());
            return true;
        } catch (Exception e) {
            log.warn(
                    "new-host announce to partner {} at {} threw: {}",
                    partner.id(),
                    partner.remoteHost(),
                    e.getMessage());
            return false;
        }
    }

    /**
     * Source-side mirror. Runs once when the destination signals {@code /complete}. Every
     * {@code federation_partner} row on this instance that points at the departed station's
     * UID and was previously intra-instance is flipped to point at the destination URL.
     * Already-remote rows are left untouched.
     */
    public void flipSourceSideRetainedPartners(UUID departedStationUid, @Nullable String destinationInstanceUrl) {
        String url = destinationInstanceUrl == null ? null : destinationInstanceUrl.trim();
        if (url == null || url.isEmpty()) {
            log.warn(
                    "source-side partner flip skipped for departed station {}: no destination URL recorded",
                    departedStationUid);
            return;
        }
        int flipped = query("""
                        UPDATE federation_partner
                        SET remote_host = :url
                        WHERE partner_station_id = :partner_uid::UUID
                          AND remote_host IS NULL;
                        """)
                .single(call().bind("partner_uid", departedStationUid, StandardValueConverter.UUID_STRING)
                        .bind("url", url))
                .update()
                .rows();
        log.info(
                "source-side partner flip for departed station {}: pointed {} retained partner row(s) at {}",
                departedStationUid,
                flipped,
                url);
    }

    private record AnnounceBody(String newHost) {}

    private record PartnerKey(int id, @Nullable String publicKey) {}
}
